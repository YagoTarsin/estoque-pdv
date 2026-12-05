package br.com.masmorra.venda.application.service;

import br.com.masmorra.shared.domain.AcessoNegadoException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import br.com.masmorra.shared.domain.estoque.BaixaEstoque;
import br.com.masmorra.shared.domain.impressao.FilaImpressao;
import br.com.masmorra.shared.domain.venda.Pagamentos;
import br.com.masmorra.shared.domain.venda.RegistroVenda;
import br.com.masmorra.venda.application.port.out.VendaRepositorio;
import br.com.masmorra.venda.domain.model.Venda.CancelamentoForm;
import br.com.masmorra.venda.domain.model.Venda.Catalogo;
import br.com.masmorra.venda.domain.model.Venda.Detalhe;
import br.com.masmorra.venda.domain.model.Venda.ItemPedido;
import br.com.masmorra.venda.domain.model.Venda.ItemVendido;
import br.com.masmorra.venda.domain.model.Venda.NovaVendaForm;
import br.com.masmorra.venda.domain.model.Venda.Precificado;
import br.com.masmorra.venda.domain.model.Venda.Resumo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Venda de balcão. Atômica: grava a venda, os itens (com o custo do momento) e os pagamentos, baixa o estoque e pede
 * a impressão, tudo na mesma transação. O preço de cada item vem do cadastro.
 */
@Service
public class VendaServico {

    public record Contexto(UUID barId, String usuario, String terminal, boolean podeDesconto) {
    }

    private final VendaRepositorio repo;
    private final BaixaEstoque estoque;
    private final RegistroVenda registro;
    private final FilaImpressao impressao;

    public VendaServico(VendaRepositorio repo, BaixaEstoque estoque, RegistroVenda registro, FilaImpressao impressao) {
        this.repo = repo;
        this.estoque = estoque;
        this.registro = registro;
        this.impressao = impressao;
    }

    @Transactional(readOnly = true)
    public Catalogo catalogo(UUID bar) {
        return repo.catalogo(bar);
    }

    @Transactional
    public Detalhe registrar(Contexto ctx, NovaVendaForm f) {
        if (f.itens() == null || f.itens().isEmpty()) throw ValidacaoException.campo("itens", "O carrinho está vazio.");
        BigDecimal desconto = f.desconto() == null ? BigDecimal.ZERO : f.desconto();
        if (desconto.signum() > 0 && !ctx.podeDesconto()) throw new AcessoNegadoException("Sem permissão para dar desconto");

        // junta itens repetidos e busca o preço de cada um no cadastro
        Map<String, Integer> quantidades = new LinkedHashMap<>();
        Map<String, ItemPedido> pedidos = new LinkedHashMap<>();
        for (ItemPedido i : f.itens()) {
            if (i.quantidade() == null || i.quantidade() <= 0) throw ValidacaoException.campo("itens", "Quantidade inválida.");
            String chave = i.tipo() + ":" + ("COMBO".equals(i.tipo()) ? i.comboId() : i.produtoId()) + ":" + BaixaEstoque.texto(adicionaisDo(i));
            quantidades.merge(chave, i.quantidade(), Integer::sum);
            pedidos.putIfAbsent(chave, i);
        }
        List<Precificado> precos = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (Map.Entry<String, ItemPedido> e : pedidos.entrySet()) {
            Precificado pr = precificar(ctx.barId(), e.getValue());
            precos.add(pr);
            subtotal = subtotal.add(pr.preco().multiply(BigDecimal.valueOf(quantidades.get(e.getKey()))));
        }
        BigDecimal total = Pagamentos.total(subtotal, desconto);
        List<Pagamentos.Linha> pagamentos = Pagamentos.validar(f.pagamentos(), total);

        UUID vendaId = Ids.novo();
        List<RegistroVenda.ItemGravar> itens = new ArrayList<>();
        List<FilaImpressao.LinhaProducao> producao = new ArrayList<>();
        int idx = 0;
        for (Map.Entry<String, ItemPedido> e : pedidos.entrySet()) {
            Precificado pr = precos.get(idx++);
            int qtd = quantidades.get(e.getKey());
            List<UUID> adicionais = adicionaisDo(e.getValue());
            BigDecimal custo = estoque.baixar(ctx.barId(), new BaixaEstoque.Item(pr.tipo(), pr.produtoId(), pr.comboId(), qtd, adicionais),
                    new BaixaEstoque.Origem("VENDA", vendaId, ctx.usuario()));
            itens.add(new RegistroVenda.ItemGravar(pr.tipo(), pr.produtoId(), pr.comboId(), pr.nome(), qtd, pr.preco(), custo, pr.centroCusto(),
                    BaixaEstoque.texto(adicionais)));
            producao.add(new FilaImpressao.LinhaProducao(qtd, pr.nome(), pr.centroCusto()));
        }
        long numero = registro.gravar(new RegistroVenda.NovaVenda(vendaId, ctx.barId(), "BALCAO",
                registro.turnoAberto(ctx.barId()).orElse(null), null, subtotal, desconto, total, ctx.usuario(), ctx.terminal(),
                itens, pagamentos));
        impressao.comandaProducao(ctx.barId(), "Venda " + numero + " - Balcao", ctx.usuario(), producao);
        impressao.comprovante(ctx.barId(), vendaId);
        return detalhe(ctx.barId(), vendaId);
    }

    @Transactional(readOnly = true)
    public Detalhe detalhe(UUID bar, UUID id) {
        return repo.detalhe(bar, id).orElseThrow(() -> new NaoEncontradoException("Venda não encontrada"));
    }

    @Transactional(readOnly = true)
    public List<Resumo> ultimas(UUID bar, int limite) {
        return repo.ultimas(bar, Math.min(Math.max(limite, 1), 100));
    }

    @Transactional(readOnly = true)
    public List<Resumo> doTurno(UUID bar, UUID turnoId) {
        return repo.doTurno(bar, turnoId);
    }

    /** Cancela e devolve o estoque (insumos da ficha; chopp volta ao barril na torneira), uma vez só mesmo com dois pedidos juntos. */
    @Transactional
    public Detalhe cancelar(UUID bar, UUID id, CancelamentoForm f, String usuario) {
        Detalhe v = detalhe(bar, id);
        if ("CANCELADA".equals(v.situacao())) throw new NegocioException("Esta venda já foi cancelada.");
        new Validador().texto("motivo", f == null ? null : f.motivo(), 200, null).lancar();
        // marca primeiro (update condicional): dois cancelamentos ao mesmo tempo não devolvem o estoque duas vezes
        if (!repo.cancelar(bar, id, usuario, f == null ? null : Validador.limpo(f.motivo()))) {
            throw new NegocioException("Esta venda já foi cancelada.");
        }
        for (ItemVendido i : v.itens()) {
            estoque.devolver(bar, new BaixaEstoque.Item(i.tipo(), i.produtoId(), i.comboId(), i.quantidade(), BaixaEstoque.ids(i.adicionais())),
                    new BaixaEstoque.Origem("CANCELAMENTO", id, usuario));
        }
        return detalhe(bar, id);
    }

    private Precificado precificar(UUID bar, ItemPedido i) {
        if ("COMBO".equals(i.tipo())) {
            if (i.comboId() == null) throw ValidacaoException.campo("itens", "Combo sem identificação.");
            return repo.precoCombo(bar, i.comboId()).orElseThrow(() -> ValidacaoException.campo("itens", "Combo não encontrado."));
        }
        if (!"PRODUTO".equals(i.tipo()) || i.produtoId() == null) throw ValidacaoException.campo("itens", "Item inválido.");
        Precificado base = repo.precoProduto(bar, i.produtoId()).orElseThrow(() -> ValidacaoException.campo("itens", "Produto não encontrado ou não vendável."));
        List<BaixaEstoque.Adicional> adicionais = estoque.adicionais(bar, i.produtoId(), adicionaisDo(i));
        if (adicionais.isEmpty()) return base;
        return new Precificado(base.tipo(), base.produtoId(), base.comboId(), BaixaEstoque.nomeCom(base.nome(), adicionais),
                BaixaEstoque.precoCom(base.preco(), adicionais), base.centroCusto());
    }

    /** Adicionais só valem para produto (combo não tem). */
    private static List<UUID> adicionaisDo(ItemPedido i) {
        return "PRODUTO".equals(i.tipo()) && i.adicionais() != null ? i.adicionais().stream().distinct().sorted().toList() : List.of();
    }
}
