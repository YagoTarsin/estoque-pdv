package br.com.masmorra.shared.infra.estoque;

import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.estoque.BaixaEstoque;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

/** SQL da baixa de estoque (schemas catalogo e estoque). Roda dentro da transação de quem chama. */
@Component
class BaixaEstoqueJdbc extends JdbcSuporte implements BaixaEstoque {

    private record Produto(UUID id, String tipo, BigDecimal custo) {
    }

    private record Insumo(UUID insumoId, BigDecimal quantidade) {
    }

    private record Combo(UUID produtoBaseId, int quantidadeBase) {
    }

    private record Barril(UUID id, BigDecimal volume, BigDecimal vendido) {
        BigDecimal disponivel() {
            return volume.subtract(vendido).max(BigDecimal.ZERO);
        }
    }

    BaixaEstoqueJdbc(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public BigDecimal custoUnitario(UUID barId, Item item) {
        if (COMBO.equals(item.tipo())) {
            Combo c = combo(barId, item.comboId());
            return custoProduto(barId, c.produtoBaseId()).multiply(BigDecimal.valueOf(c.quantidadeBase()));
        }
        return custoProduto(barId, item.produtoId());
    }

    @Override
    public BigDecimal baixar(UUID barId, Item item, Origem origem) {
        BigDecimal custo = custoUnitario(barId, item);
        if (COMBO.equals(item.tipo())) {
            Combo c = combo(barId, item.comboId());
            consumirProduto(barId, c.produtoBaseId(), BigDecimal.valueOf((long) item.quantidade() * c.quantidadeBase()), origem, true);
        } else {
            consumirProduto(barId, item.produtoId(), BigDecimal.valueOf(item.quantidade()), origem, true);
        }
        return custo.setScale(6, RoundingMode.HALF_UP);
    }

    @Override
    public void devolver(UUID barId, Item item, Origem origem) {
        if (COMBO.equals(item.tipo())) {
            Combo c = combo(barId, item.comboId());
            consumirProduto(barId, c.produtoBaseId(), BigDecimal.valueOf((long) item.quantidade() * c.quantidadeBase()), origem, false);
        } else {
            consumirProduto(barId, item.produtoId(), BigDecimal.valueOf(item.quantidade()), origem, false);
        }
    }

    // ------------------------------------------------------------------ consumo
    /** {@code baixa} = true consome; false devolve (mesmo caminho com o sinal trocado). */
    private void consumirProduto(UUID barId, UUID produtoId, BigDecimal quantidade, Origem origem, boolean baixa) {
        Produto p = produto(barId, produtoId);
        if ("COMPOSTO".equals(p.tipo())) {
            for (Insumo f : ficha(produtoId)) {
                consumirProduto(barId, f.insumoId(), f.quantidade().multiply(quantidade), origem, baixa);
            }
            return;
        }
        if ("CHOPP".equals(p.tipo())) {
            if (baixa) tirarDosBarris(barId, produtoId, quantidade);
            else devolverAoBarril(produtoId, quantidade);
        }
        BigDecimal delta = baixa ? quantidade.negate() : quantidade;
        BigDecimal saldo = jdbc.sql("""
                        update catalogo.produto set quantidade = quantidade + :delta, updated_at = now()
                         where id = :id and bar_id = :bar returning quantidade
                        """).params(p("id", produtoId).e("bar", barId).e("delta", delta)).query(BigDecimal.class).single();
        executar("""
                insert into estoque.movimento (id, bar_id, produto_id, tipo, quantidade, custo_unitario, saldo_apos,
                                               referencia_id, usuario_nome, created_by)
                values (:id, :bar, :produto, :tipo, :qtd, :custo, :saldo, :ref, :usuario, :quem)
                """, p("id", Ids.novo()).e("bar", barId).e("produto", produtoId).e("tipo", origem.tipoMovimento())
                .e("qtd", delta).e("custo", p.custo()).e("saldo", saldo).e("ref", origem.referenciaId())
                .e("usuario", origem.usuarioNome()).e("quem", usuarioId()));
    }

    /**
     * Tira o volume do barril na torneira; quando ele acaba, encerra (ESGOTADO) e coloca o próximo cheio na torneira,
     * que recebe o resto. Sem barril nenhum, só o saldo do produto baixa (o antigo fazia igual).
     */
    private void tirarDosBarris(UUID barId, UUID choppId, BigDecimal volume) {
        BigDecimal resto = volume;
        for (int guarda = 0; resto.signum() > 0 && guarda < 50; guarda++) {
            Barril b = torneira(choppId);
            if (b == null) b = abrirProximo(choppId);
            if (b == null) return;
            BigDecimal tirar = resto.min(b.disponivel());
            boolean ultimoGole = b.disponivel().compareTo(resto) <= 0;
            // o último barril da fila absorve o excedente (arredondamento das doses); o encerramento acerta a diferença
            if (ultimoGole && !existeCheio(choppId)) tirar = resto;
            executar("update estoque.barril set vendido_ml = vendido_ml + :v, updated_at = now(), version = version + 1 where id = :id",
                    p("id", b.id()).e("v", tirar));
            resto = resto.subtract(tirar);
            if (ultimoGole && existeCheio(choppId)) {
                executar("""
                        update estoque.barril set situacao = 'ESGOTADO', esgotado_em = now(), updated_at = now(), version = version + 1
                         where id = :id
                        """, p("id", b.id()));
                abrirProximo(choppId);
            }
        }
    }

    private void devolverAoBarril(UUID choppId, BigDecimal volume) {
        executar("""
                update estoque.barril set vendido_ml = greatest(0, vendido_ml - :v), updated_at = now(), version = version + 1
                 where produto_id = :p and situacao = 'NA_TORNEIRA'
                """, p("p", choppId).e("v", volume));
    }

    private Barril torneira(UUID choppId) {
        return um("select id, volume_ml, vendido_ml from estoque.barril where produto_id = :p and situacao = 'NA_TORNEIRA'",
                p("p", choppId), (rs, i) -> new Barril(uuid(rs, "id"), rs.getBigDecimal("volume_ml"), rs.getBigDecimal("vendido_ml")))
                .orElse(null);
    }

    private boolean existeCheio(UUID choppId) {
        return existe("select count(*) from estoque.barril where produto_id = :p and situacao = 'CHEIO'", p("p", choppId));
    }

    private Barril abrirProximo(UUID choppId) {
        return um("""
                update estoque.barril set situacao = 'NA_TORNEIRA', aberto_em = now(), updated_at = now(), version = version + 1
                 where id = (select id from estoque.barril where produto_id = :p and situacao = 'CHEIO' order by numero, created_at limit 1)
                returning id, volume_ml, vendido_ml
                """, p("p", choppId), (rs, i) -> new Barril(uuid(rs, "id"), rs.getBigDecimal("volume_ml"), rs.getBigDecimal("vendido_ml")))
                .orElse(null);
    }

    // ------------------------------------------------------------------ leituras
    private Produto produto(UUID barId, UUID id) {
        return um("select id, tipo, preco_custo from catalogo.produto where id = :id and bar_id = :bar",
                p("id", id).e("bar", barId), (rs, i) -> new Produto(uuid(rs, "id"), rs.getString("tipo"), rs.getBigDecimal("preco_custo")))
                .orElseThrow(() -> new NaoEncontradoException("Produto não encontrado"));
    }

    private List<Insumo> ficha(UUID produtoId) {
        return lista("select insumo_id, quantidade from catalogo.ficha_item where produto_id = :p order by ordem, created_at",
                p("p", produtoId), (rs, i) -> new Insumo(uuid(rs, "insumo_id"), rs.getBigDecimal("quantidade")));
    }

    private Combo combo(UUID barId, UUID id) {
        return um("select produto_base_id, quantidade_base from catalogo.combo where id = :id and bar_id = :bar",
                p("id", id).e("bar", barId), (rs, i) -> new Combo(uuid(rs, "produto_base_id"), rs.getInt("quantidade_base")))
                .orElseThrow(() -> new NaoEncontradoException("Combo não encontrado"));
    }

    private BigDecimal custoProduto(UUID barId, UUID produtoId) {
        Produto p = produto(barId, produtoId);
        if (!"COMPOSTO".equals(p.tipo())) return p.custo();
        BigDecimal total = BigDecimal.ZERO;
        for (Insumo f : ficha(produtoId)) total = total.add(custoProduto(barId, f.insumoId()).multiply(f.quantidade()));
        return total;
    }
}
