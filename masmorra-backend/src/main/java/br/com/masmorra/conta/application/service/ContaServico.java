package br.com.masmorra.conta.application.service;

import br.com.masmorra.conta.application.port.out.ContaRepositorio;
import br.com.masmorra.conta.domain.model.Conta.ContaForm;
import br.com.masmorra.conta.domain.model.Conta.Detalhe;
import br.com.masmorra.conta.domain.model.Conta.Fechamento;
import br.com.masmorra.conta.domain.model.Conta.FechamentoForm;
import br.com.masmorra.conta.domain.model.Conta.Item;
import br.com.masmorra.conta.domain.model.Conta.ItemLancamento;
import br.com.masmorra.conta.domain.model.Conta.LancamentoForm;
import br.com.masmorra.conta.domain.model.Conta.PerdaForm;
import br.com.masmorra.conta.domain.model.Conta.Precificado;
import br.com.masmorra.conta.domain.model.Conta.Resumo;
import br.com.masmorra.shared.domain.AcessoNegadoException;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import br.com.masmorra.shared.domain.estoque.BaixaEstoque;
import br.com.masmorra.shared.domain.impressao.FilaImpressao;
import br.com.masmorra.shared.domain.venda.Pagamentos;
import br.com.masmorra.shared.domain.venda.RegistroVenda;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Contas (comandas). O estoque baixa no LANÇAMENTO (o drink sai do bar na hora); fechar a conta só gera a venda.
 * Fechar como perda manda os itens para as perdas (custo e receita potencial), sem mexer de novo no estoque.
 */
@Service
public class ContaServico {

    public record Operador(UUID barId, String nome, String terminal, boolean podeDesconto) {
    }

    private final ContaRepositorio repo;
    private final BaixaEstoque estoque;
    private final RegistroVenda registro;
    private final FilaImpressao impressao;

    public ContaServico(ContaRepositorio repo, BaixaEstoque estoque, RegistroVenda registro, FilaImpressao impressao) {
        this.repo = repo;
        this.estoque = estoque;
        this.registro = registro;
        this.impressao = impressao;
    }

    @Transactional(readOnly = true)
    public List<Resumo> abertas(UUID bar) {
        return repo.abertas(bar);
    }

    @Transactional(readOnly = true)
    public Detalhe detalhe(UUID bar, UUID id) {
        return repo.detalhe(bar, id).orElseThrow(() -> new NaoEncontradoException("Conta não encontrada"));
    }

    @Transactional
    public Detalhe abrir(Operador op, ContaForm f) {
        Dados d = validar(f);
        UUID id = Ids.novo();
        repo.inserir(op.barId(), id, d.nome, d.telefone, d.cpf, op.nome());
        return detalhe(op.barId(), id);
    }

    @Transactional
    public Detalhe atualizar(UUID bar, UUID id, ContaForm f) {
        aberta(bar, id);
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        Dados d = validar(f);
        repo.atualizar(bar, id, d.nome, d.telefone, d.cpf, f.version());
        return detalhe(bar, id);
    }

    @Transactional
    public void excluir(UUID bar, UUID id) {
        Detalhe c = aberta(bar, id);
        if (!c.itens().isEmpty()) throw new ConflitoNegocioException("Só dá para excluir conta vazia. Feche a conta ou remova os itens.");
        repo.excluir(bar, id);
    }

    /** Lança itens (pendentes confirmados de uma vez), baixa o estoque e manda a comanda de produção para a impressão. */
    @Transactional
    public Detalhe lancar(Operador op, UUID id, LancamentoForm f) {
        Detalhe c = aberta(op.barId(), id);
        if (f.itens() == null || f.itens().isEmpty()) throw ValidacaoException.campo("itens", "Nenhum item para lançar.");
        List<FilaImpressao.LinhaProducao> producao = new ArrayList<>();
        for (ItemLancamento i : f.itens()) {
            if (i.quantidade() == null || i.quantidade() <= 0) throw ValidacaoException.campo("itens", "Quantidade inválida.");
            Precificado pr = precificar(op.barId(), i);
            List<UUID> adicionais = adicionaisDo(i);
            String texto = BaixaEstoque.texto(adicionais);
            UUID linha = repo.linhaIgual(id, pr.tipo(), pr.produtoId(), pr.comboId(), pr.preco(), texto).orElse(null);
            if (linha != null) repo.somarItem(linha, i.quantidade());
            else repo.inserirItem(id, linha = Ids.novo(), pr, i.quantidade(), op.nome(), texto);
            estoque.baixar(op.barId(), new BaixaEstoque.Item(pr.tipo(), pr.produtoId(), pr.comboId(), i.quantidade(), adicionais),
                    new BaixaEstoque.Origem("CONTA", id, op.nome()));
            producao.add(new FilaImpressao.LinhaProducao(i.quantidade(), pr.nome(), pr.centroCusto()));
        }
        impressao.comandaProducao(op.barId(), "Conta " + c.numero() + " - " + c.clienteNome(), op.nome(), producao);
        return detalhe(op.barId(), id);
    }

    /** +1/-1 num item; chegando a zero, a linha sai. A diferença baixa ou volta ao estoque. */
    @Transactional
    public Detalhe alterarQuantidade(Operador op, UUID id, UUID itemId, Integer delta) {
        aberta(op.barId(), id);
        if (delta == null || delta == 0) throw ValidacaoException.campo("delta", "Informe quanto aumentar ou diminuir.");
        Item item = repo.item(id, itemId).orElseThrow(() -> new NaoEncontradoException("Item não encontrado"));
        int nova = item.quantidade() + delta;
        if (nova <= 0) return remover(op, id, itemId);
        repo.somarItem(itemId, delta);
        BaixaEstoque.Item baixa = new BaixaEstoque.Item(item.tipo(), item.produtoId(), item.comboId(), Math.abs(delta),
                BaixaEstoque.ids(item.adicionais()));
        if (delta > 0) {
            estoque.baixar(op.barId(), baixa, new BaixaEstoque.Origem("CONTA", id, op.nome()));
            Precificado pr = new Precificado(item.tipo(), item.produtoId(), item.comboId(), item.nome(), item.precoUnitario(), null);
            impressao.comandaProducao(op.barId(), "Conta - acrescimo", op.nome(),
                    List.of(new FilaImpressao.LinhaProducao(delta, pr.nome(), centro(op.barId(), item))));
        } else {
            estoque.devolver(op.barId(), baixa, new BaixaEstoque.Origem("DEVOLUCAO", id, op.nome()));
        }
        return detalhe(op.barId(), id);
    }

    @Transactional
    public Detalhe remover(Operador op, UUID id, UUID itemId) {
        aberta(op.barId(), id);
        Item item = repo.item(id, itemId).orElseThrow(() -> new NaoEncontradoException("Item não encontrado"));
        repo.removerItem(itemId);
        estoque.devolver(op.barId(), new BaixaEstoque.Item(item.tipo(), item.produtoId(), item.comboId(), item.quantidade(),
                        BaixaEstoque.ids(item.adicionais())),
                new BaixaEstoque.Origem("DEVOLUCAO", id, op.nome()));
        return detalhe(op.barId(), id);
    }

    /** Recebe e fecha: vira UMA venda (origem CONTA) com os itens e os pagamentos. Uma conta não fecha duas vezes. */
    @Transactional
    public Fechamento fechar(Operador op, UUID id, FechamentoForm f) {
        Detalhe c = aberta(op.barId(), id);
        if (c.itens().isEmpty()) throw new NegocioException("A conta está vazia.");
        BigDecimal desconto = f.desconto() == null ? BigDecimal.ZERO : f.desconto();
        if (desconto.signum() > 0 && !op.podeDesconto()) throw new AcessoNegadoException("Sem permissão para dar desconto");
        BigDecimal total = Pagamentos.total(c.total(), desconto);
        List<Pagamentos.Linha> pagamentos = Pagamentos.validar(f.pagamentos(), total);
        List<RegistroVenda.ItemGravar> itens = new ArrayList<>();
        for (Item i : c.itens()) {
            BaixaEstoque.Item ref = new BaixaEstoque.Item(i.tipo(), i.produtoId(), i.comboId(), i.quantidade(), BaixaEstoque.ids(i.adicionais()));
            itens.add(new RegistroVenda.ItemGravar(i.tipo(), i.produtoId(), i.comboId(), i.nome(), i.quantidade(), i.precoUnitario(),
                    estoque.custoUnitario(op.barId(), ref).setScale(6, RoundingMode.HALF_UP), centro(op.barId(), i), i.adicionais()));
        }
        UUID vendaId = Ids.novo();
        if (!repo.encerrar(op.barId(), id, "ABERTA".equals(c.situacao()) ? "FECHADA" : c.situacao(), null, op.nome())) {
            throw new ConflitoNegocioException("Esta conta acabou de ser fechada em outro terminal.");
        }
        long numero = registro.gravar(new RegistroVenda.NovaVenda(vendaId, op.barId(), "CONTA",
                registro.turnoAberto(op.barId()).orElse(null), id, c.total(), desconto, total, op.nome(), op.terminal(), itens, pagamentos));
        vincularVenda(op, id, vendaId);
        impressao.comprovante(op.barId(), vendaId);
        BigDecimal troco = pagamentos.stream().map(Pagamentos.Linha::troco).filter(t -> t != null).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Fechamento(vendaId, numero, total, troco);
    }

    /** Fecha como perda: cada item vira perda (custo atual e receita potencial = valor da conta). */
    @Transactional
    public Detalhe fecharComoPerda(Operador op, UUID id, PerdaForm f) {
        Detalhe c = aberta(op.barId(), id);
        if (f.tipoPerdaId() == null || !repo.tipoPerdaExiste(op.barId(), f.tipoPerdaId()))
            throw ValidacaoException.campo("tipoPerdaId", "Escolha o tipo de perda.");
        for (Item i : c.itens()) {
            BigDecimal custo = estoque.custoUnitario(op.barId(), new BaixaEstoque.Item(i.tipo(), i.produtoId(), i.comboId(), i.quantidade(),
                            BaixaEstoque.ids(i.adicionais())))
                    .multiply(BigDecimal.valueOf(i.quantidade())).setScale(2, RoundingMode.HALF_UP);
            repo.inserirPerda(op.barId(), f.tipoPerdaId(), i, custo, id, op.nome());
        }
        if (!repo.encerrar(op.barId(), id, "PERDA", null, op.nome())) throw new ConflitoNegocioException("Esta conta já foi encerrada.");
        return detalhe(op.barId(), id);
    }

    // ------------------------------------------------------------------ apoio
    private record Dados(String nome, String telefone, String cpf) {
    }

    private Dados validar(ContaForm f) {
        Validador v = new Validador().texto("clienteNome", f.clienteNome(), 80, "Informe o nome do cliente.")
                .texto("telefone", f.telefone(), 20, null);
        String cpf = Validador.digitos(f.cpf());
        if (cpf != null && cpf.length() != 11) v.erro("cpf", "CPF precisa ter 11 dígitos.");
        v.lancar();
        return new Dados(Validador.limpo(f.clienteNome()), Validador.limpo(f.telefone()), cpf);
    }

    /**
     * Toda alteração passa por aqui: trava a conta primeiro. Dois terminais mexendo na mesma conta (lançar enquanto outro
     * fecha, remover o mesmo item duas vezes, dois "−1" juntos) esperam um pelo outro e leem a conta já atualizada.
     */
    private Detalhe aberta(UUID bar, UUID id) {
        repo.bloquear(bar, id);
        Detalhe c = detalhe(bar, id);
        if (!"ABERTA".equals(c.situacao())) throw new NegocioException("Esta conta já foi encerrada.");
        return c;
    }

    private Precificado precificar(UUID bar, ItemLancamento i) {
        if ("COMBO".equals(i.tipo())) {
            return repo.precoCombo(bar, i.comboId()).orElseThrow(() -> ValidacaoException.campo("itens", "Combo não encontrado."));
        }
        if (!"PRODUTO".equals(i.tipo()) || i.produtoId() == null) throw ValidacaoException.campo("itens", "Item inválido.");
        Precificado base = repo.precoProduto(bar, i.produtoId()).orElseThrow(() -> ValidacaoException.campo("itens", "Produto não encontrado ou não vendável."));
        List<BaixaEstoque.Adicional> adicionais = estoque.adicionais(bar, i.produtoId(), adicionaisDo(i));
        if (adicionais.isEmpty()) return base;
        return new Precificado(base.tipo(), base.produtoId(), base.comboId(), BaixaEstoque.nomeCom(base.nome(), adicionais),
                BaixaEstoque.precoCom(base.preco(), adicionais), base.centroCusto());
    }

    private static List<UUID> adicionaisDo(ItemLancamento i) {
        return "PRODUTO".equals(i.tipo()) && i.adicionais() != null ? i.adicionais().stream().distinct().sorted().toList() : List.of();
    }

    private String centro(UUID bar, Item i) {
        Precificado pr = "COMBO".equals(i.tipo()) ? repo.precoCombo(bar, i.comboId()).orElse(null) : repo.precoProduto(bar, i.produtoId()).orElse(null);
        return pr == null ? "BAR" : pr.centroCusto();
    }

    private void vincularVenda(Operador op, UUID contaId, UUID vendaId) {
        repo.vincularVenda(op.barId(), contaId, vendaId);
    }
}
