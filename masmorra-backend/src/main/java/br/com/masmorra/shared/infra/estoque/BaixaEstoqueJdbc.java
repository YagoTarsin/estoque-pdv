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
     * Soma o volume vendido no barril da torneira. Ele NÃO sai da torneira sozinho: na vida real o barril seca antes da
     * soma dos copos chegar ao volume (espuma, limpeza), então quem troca registra a troca e o sistema fecha as contas.
     * Sem barril na torneira, abre o próximo da fila; sem nenhum, só o saldo do produto baixa.
     */
    private void tirarDosBarris(UUID barId, UUID choppId, BigDecimal volume) {
        for (int tentativa = 0; tentativa < 3; tentativa++) {
            Barril b = torneira(choppId);
            if (b == null) b = abrirProximo(choppId);
            if (b == null) return;
            // a troca pode ter fechado o barril entre a leitura e o update: aí tenta de novo com o novo da torneira
            int n = executar("""
                    update estoque.barril set vendido_ml = vendido_ml + :v, updated_at = now(), version = version + 1
                     where id = :id and situacao = 'NA_TORNEIRA'
                    """, p("id", b.id()).e("v", volume));
            if (n == 1) return;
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

    private Barril abrirProximo(UUID choppId) {
        return um("""
                update estoque.barril
                   set situacao = 'NA_TORNEIRA', aberto_em = coalesce(aberto_em, now()), motivo_fim = null, trocado_em = null,
                       encerrado_por = null, troca_proximo_id = null, troca_proximo_era = null, troca_proximo_vendido_ml = null,
                       troca_movido_ml = null, updated_at = now(), version = version + 1
                 where id = (select id from estoque.barril where produto_id = :p and situacao in ('RESERVA', 'CHEIO')
                              order by case situacao when 'RESERVA' then 0 else 1 end, numero, created_at limit 1)
                   and not exists (select 1 from estoque.barril where produto_id = :p and situacao = 'NA_TORNEIRA')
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
