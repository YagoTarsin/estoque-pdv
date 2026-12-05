package br.com.masmorra.estoque.application.service;

import br.com.masmorra.estoque.application.port.out.EstoqueRepositorio;
import br.com.masmorra.estoque.domain.model.Estoque;
import br.com.masmorra.estoque.domain.model.Estoque.EntradaForm;
import br.com.masmorra.estoque.domain.model.Estoque.ItemContagem;
import br.com.masmorra.estoque.domain.model.Estoque.ItemFichaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Movimento;
import br.com.masmorra.estoque.domain.model.Estoque.PerdaForm;
import br.com.masmorra.estoque.domain.model.Estoque.Produto;
import br.com.masmorra.estoque.domain.model.Estoque.ProdutoDetalhe;
import br.com.masmorra.estoque.domain.model.Estoque.ProdutoForm;
import br.com.masmorra.estoque.domain.model.Estoque.ResultadoContagem;
import br.com.masmorra.estoque.domain.model.Estoque.TipoPerda;
import br.com.masmorra.estoque.domain.model.RegrasEstoque;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.NegocioException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Produtos do inventário e as operações que mexem no saldo fora da venda: entrada de mercadoria (custo por preço médio
 * ponderado), perda e contagem (falta vira perda de inventário; sobra só ajusta o saldo).
 */
@Service
public class ProdutoServico {

    private final EstoqueRepositorio repo;

    public ProdutoServico(EstoqueRepositorio repo) {
        this.repo = repo;
    }

    @Transactional(readOnly = true)
    public List<Produto> listar(UUID bar, String busca, UUID categoriaId, Collection<String> tipos) {
        return repo.produtos(bar, Validador.limpo(busca), categoriaId, tipos);
    }

    @Transactional(readOnly = true)
    public ProdutoDetalhe detalhe(UUID bar, UUID id) {
        Produto p = buscar(bar, id);
        return new ProdutoDetalhe(p, "COMPOSTO".equals(p.tipo()) ? repo.ficha(id) : List.of());
    }

    @Transactional(readOnly = true)
    public List<Movimento> movimentos(UUID bar, UUID id) {
        buscar(bar, id);
        return repo.movimentos(bar, id, 100);
    }

    @Transactional
    public ProdutoDetalhe criar(UUID bar, ProdutoForm f, String usuario) {
        RegrasEstoque.validarProduto(f, true);
        String nome = Validador.limpo(f.nome());
        conferir(bar, f, nome, null);
        UUID id = Ids.novo();
        boolean composto = "COMPOSTO".equals(f.tipo());
        BigDecimal inicial = composto || f.quantidadeInicial() == null ? BigDecimal.ZERO : f.quantidadeInicial();
        repo.inserirProduto(bar, id, f.tipo(), nome, f.categoriaId(), composto ? "UN" : f.unidade(), nz(f.precoVenda()),
                composto ? BigDecimal.ZERO : f.precoCusto(), BigDecimal.ZERO, composto ? BigDecimal.ZERO : nz(f.estoqueMinimo()),
                centro(f), Validador.limpo(f.fornecedor()), Validador.limpo(f.fotoKey()));
        if (composto) repo.gravarFicha(id, f.ficha());
        if (inicial.signum() > 0) repo.movimentar(bar, id, "ENTRADA", inicial, null, null, "Estoque inicial", usuario);
        return detalhe(bar, id);
    }

    @Transactional
    public ProdutoDetalhe atualizar(UUID bar, UUID id, ProdutoForm f) {
        Produto atual = buscar(bar, id);
        if ("CHOPP".equals(atual.tipo())) throw new NegocioException("Chopp é editado em Estoque → Chopp.");
        if ("PREPARO".equals(atual.tipo())) throw new NegocioException("Pré-preparo é editado em Estoque → Receitas.");
        if (!atual.tipo().equals(f.tipo())) throw ValidacaoException.campo("tipo", "O tipo de um produto não pode ser trocado.");
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        RegrasEstoque.validarProduto(f, false);
        String nome = Validador.limpo(f.nome());
        conferir(bar, f, nome, id);
        boolean composto = "COMPOSTO".equals(f.tipo());
        repo.atualizarProduto(bar, id, nome, f.categoriaId(), composto ? "UN" : f.unidade(), nz(f.precoVenda()),
                composto ? BigDecimal.ZERO : f.precoCusto(), composto ? BigDecimal.ZERO : nz(f.estoqueMinimo()), centro(f),
                Validador.limpo(f.fornecedor()), Validador.limpo(f.fotoKey()), f.version());
        if (composto) repo.gravarFicha(id, f.ficha());
        return detalhe(bar, id);
    }

    /** Gerenciar cozinha: marca/desmarca "É item de cozinha" (centro de custo COZINHA ou BAR). */
    @Transactional
    public Produto centroCusto(UUID bar, UUID id, String centroCusto) {
        buscar(bar, id);
        String c = centroCusto == null ? null : centroCusto.trim().toUpperCase();
        if (c == null || !Estoque.CENTROS.contains(c)) throw ValidacaoException.campo("centroCusto", "Centro de custo inválido.");
        repo.atualizarCentroCusto(bar, id, c);
        return buscar(bar, id);
    }

    @Transactional
    public void excluir(UUID bar, UUID id) {
        Produto p = buscar(bar, id);
        if ("CHOPP".equals(p.tipo())) throw new NegocioException("Chopp é excluído em Estoque → Chopp.");
        List<String> usos = repo.usos(bar, id);
        if (!usos.isEmpty()) throw new ConflitoNegocioException("O produto é usado em: " + String.join(", ", usos) + ".");
        repo.excluirProduto(bar, id);
    }

    /** Entrada de mercadoria: soma ao saldo e recalcula o custo por preço médio ponderado (se o custo vier). */
    @Transactional
    public Produto entrada(UUID bar, UUID id, EntradaForm f, String usuario) {
        Produto p = buscar(bar, id);
        if ("COMPOSTO".equals(p.tipo())) throw new NegocioException("Produto com ficha técnica não tem estoque próprio: dê entrada nos insumos.");
        if ("CHOPP".equals(p.tipo())) throw new NegocioException("Chopp entra por barril: Estoque → Chopp.");
        if ("PREPARO".equals(p.tipo())) throw new NegocioException("Pré-preparo entra pela produção: Estoque → Receitas → Produzir.");
        new Validador().positivo("quantidade", f.quantidade(), "Informe a quantidade.").lancar();
        if (f.custoUnitario() != null && f.custoUnitario().signum() < 0) throw ValidacaoException.campo("custoUnitario", "Não pode ser negativo.");
        BigDecimal novoCusto = f.custoUnitario() == null ? null
                : RegrasEstoque.precoMedio(p.quantidade(), p.custoUnitario(), f.quantidade(), f.custoUnitario());
        repo.movimentar(bar, id, "ENTRADA", f.quantidade(), novoCusto, null,
                Validador.limpo(f.observacao()) == null ? "Entrada de mercadoria" : Validador.limpo(f.observacao()), usuario);
        return buscar(bar, id);
    }

    /** Perda manual (quebra, validade, consumo próprio...): baixa o saldo e registra custo e receita potencial. */
    @Transactional
    public Produto perda(UUID bar, UUID id, PerdaForm f, String usuario) {
        Produto p = buscar(bar, id);
        if ("COMPOSTO".equals(p.tipo())) throw new NegocioException("Produto com ficha técnica não tem estoque próprio: registre a perda dos insumos.");
        new Validador().positivo("quantidade", f.quantidade(), "Informe a quantidade.")
                .obrigatorio("tipoPerdaId", f.tipoPerdaId(), "Escolha o tipo de perda.").lancar();
        TipoPerda tipo = repo.tipoPerda(bar, f.tipoPerdaId()).orElseThrow(() -> ValidacaoException.campo("tipoPerdaId", "Tipo de perda não encontrado."));
        UUID perdaId = Ids.novo();
        String desc = Validador.limpo(f.descricao()) == null ? tipo.nome() : Validador.limpo(f.descricao());
        repo.inserirPerda(bar, perdaId, tipo.id(), id, desc, f.quantidade(), p.unidade(),
                reais(f.quantidade().multiply(p.custoUnitario())), reais(f.quantidade().multiply(p.precoVenda())), "MANUAL", null, usuario);
        repo.movimentar(bar, id, "PERDA", f.quantidade().negate(), null, perdaId, tipo.nome(), usuario);
        return buscar(bar, id);
    }

    /** Contagem: cada diferença ajusta o saldo; faltas viram perda "Quebra de inventário" (custo e receita potencial). */
    @Transactional
    public ResultadoContagem contagem(UUID bar, List<ItemContagem> itens, String usuario) {
        if (itens == null || itens.isEmpty()) throw new NegocioException("Nenhum item contado.");
        TipoPerda inventario = repo.tipoPerdaDoSistema(bar, "INVENTARIO")
                .orElseThrow(() -> new NegocioException("Tipo de perda 'Quebra de inventário' não cadastrado."));
        UUID contagemId = Ids.novo();
        int alterados = 0, faltas = 0, sobras = 0;
        BigDecimal custoFaltas = BigDecimal.ZERO;
        record Linha(Produto produto, BigDecimal contado) {
        }
        List<Linha> linhas = itens.stream().filter(i -> i.produtoId() != null && i.contado() != null).map(i -> {
            if (i.contado().signum() < 0) throw ValidacaoException.campo("itens", "Quantidade contada não pode ser negativa.");
            return new Linha(buscar(bar, i.produtoId()), i.contado());
        }).toList();
        if (linhas.isEmpty()) throw new NegocioException("Nenhum item contado.");
        repo.inserirContagem(bar, contagemId, 0, 0, 0, BigDecimal.ZERO, usuario);
        for (Linha l : linhas) {
            Produto p = l.produto();
            if ("COMPOSTO".equals(p.tipo())) continue;
            BigDecimal diferenca = l.contado().subtract(p.quantidade());
            repo.inserirItemContagem(contagemId, p.id(), p.quantidade(), l.contado());
            if (diferenca.signum() == 0) continue;
            alterados++;
            if (diferenca.signum() < 0) {
                faltas++;
                BigDecimal falta = diferenca.negate();
                BigDecimal custo = reais(falta.multiply(p.custoUnitario()));
                custoFaltas = custoFaltas.add(custo);
                repo.inserirPerda(bar, Ids.novo(), inventario.id(), p.id(), "Quebra de inventário (contagem)", falta, p.unidade(), custo,
                        reais(falta.multiply(p.precoVenda())), "CONTAGEM", contagemId, usuario);
            } else {
                sobras++;
            }
            repo.movimentar(bar, p.id(), "CONTAGEM", diferenca, null, contagemId, "Contagem de estoque", usuario);
        }
        // a contagem é inserida antes (os itens apontam para ela) e recebe o resumo no fim
        repo.resumirContagem(contagemId, alterados, faltas, sobras, custoFaltas);
        return new ResultadoContagem(contagemId, alterados, faltas, sobras, custoFaltas);
    }

    private Produto buscar(UUID bar, UUID id) {
        return repo.produto(bar, id).orElseThrow(() -> new NaoEncontradoException("Produto não encontrado"));
    }

    private void conferir(UUID bar, ProdutoForm f, String nome, UUID ignorar) {
        if (repo.produtoComNome(bar, nome, ignorar)) throw new DuplicidadeException("nome", "Já existe um produto com este nome.");
        if (f.categoriaId() != null && repo.categoria(bar, f.categoriaId()).isEmpty())
            throw ValidacaoException.campo("categoriaId", "Categoria não encontrada.");
        if ("COMPOSTO".equals(f.tipo())) {
            for (ItemFichaForm i : f.ficha()) {
                if (i.insumoId().equals(ignorar)) throw ValidacaoException.campo("ficha", "Um produto não pode ser insumo dele mesmo.");
                Produto ins = repo.produto(bar, i.insumoId()).orElseThrow(() -> ValidacaoException.campo("ficha", "Insumo não encontrado."));
                if ("COMPOSTO".equals(ins.tipo())) throw ValidacaoException.campo("ficha", ins.nome() + " também tem ficha técnica; use os insumos dele.");
            }
        }
    }

    private static String centro(ProdutoForm f) {
        return f.centroCusto() == null ? "BAR" : f.centroCusto();
    }

    private static BigDecimal nz(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static BigDecimal reais(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
