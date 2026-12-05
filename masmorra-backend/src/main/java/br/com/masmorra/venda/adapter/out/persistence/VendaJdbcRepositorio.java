package br.com.masmorra.venda.adapter.out.persistence;

import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import br.com.masmorra.venda.application.port.out.VendaRepositorio;
import br.com.masmorra.venda.domain.model.Venda.Catalogo;
import br.com.masmorra.venda.domain.model.Venda.CategoriaPdv;
import br.com.masmorra.venda.domain.model.Venda.Detalhe;
import br.com.masmorra.venda.domain.model.Venda.AdicionalPdv;
import br.com.masmorra.venda.domain.model.Venda.ItemCatalogo;
import br.com.masmorra.venda.domain.model.Venda.ItemVendido;
import br.com.masmorra.venda.domain.model.Venda.PagamentoVenda;
import br.com.masmorra.venda.domain.model.Venda.Precificado;
import br.com.masmorra.venda.domain.model.Venda.Resumo;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class VendaJdbcRepositorio extends JdbcSuporte implements VendaRepositorio {

    VendaJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    /**
     * Disponibilidade: produto sem saldo = ESGOTADO; composto com algum ingrediente abaixo do consumo BRUTO de 1 unidade
     * (líquido x fator de correção) = SEM CHOPP (se for chopp) ou SEM INSUMO; combo sem N unidades do base = ESGOTADO.
     * {@code restam}: quantas unidades ainda saem com o estoque (composto: o ingrediente que acaba primeiro).
     */
    private static final String ITENS = """
            select 'PRODUTO' as tipo, p.id, p.nome, p.categoria_id, p.preco_venda, p.foto_key, p.centro_custo,
                   case when p.tipo = 'PRODUTO' then case when p.quantidade <= 0 then 'ESGOTADO' end
                        else (select case when bool_or(i.tipo = 'CHOPP' and i.quantidade < f.quantidade * f.fator_correcao) then 'SEM CHOPP'
                                          when bool_or(i.quantidade < f.quantidade * f.fator_correcao) then 'SEM INSUMO' end
                                from catalogo.ficha_item f join catalogo.produto i on i.id = f.insumo_id
                               where f.produto_id = p.id) end as motivo,
                   case when p.tipo = 'PRODUTO' then greatest(floor(p.quantidade), 0)
                        else (select greatest(floor(min(i.quantidade / (f.quantidade * f.fator_correcao))), 0)
                                from catalogo.ficha_item f join catalogo.produto i on i.id = f.insumo_id
                               where f.produto_id = p.id and f.quantidade > 0) end as restam,
                   coalesce(c.ordem, 999) as ordem
              from catalogo.produto p left join catalogo.categoria c on c.id = p.categoria_id and c.deleted_at is null
             where p.bar_id = :bar and p.deleted_at is null and p.tipo in ('PRODUTO', 'COMPOSTO') and not coalesce(c.ocultar_pdv, false)
            union all
            select 'COMBO', k.id, k.nome, k.categoria_id, k.preco_venda, coalesce(k.foto_key, b.foto_key), b.centro_custo,
                   case when b.quantidade < k.quantidade_base then 'ESGOTADO' end,
                   greatest(floor(b.quantidade / k.quantidade_base), 0), coalesce(c.ordem, 999)
              from catalogo.combo k join catalogo.produto b on b.id = k.produto_base_id
              left join catalogo.categoria c on c.id = k.categoria_id and c.deleted_at is null
             where k.bar_id = :bar and k.deleted_at is null and not coalesce(c.ocultar_pdv, false)
             order by 10, 3
            """;

    @Override
    public Catalogo catalogo(UUID bar) {
        List<CategoriaPdv> categorias = lista("""
                select id, nome from catalogo.categoria where bar_id = :bar and deleted_at is null and not ocultar_pdv
                 order by ordem, lower(nome)
                """, p("bar", bar), (rs, i) -> new CategoriaPdv(uuid(rs, "id"), rs.getString("nome")));
        java.util.Map<UUID, List<AdicionalPdv>> adicionais = new java.util.HashMap<>();
        lista("""
                select ap.produto_id, a.id, a.nome, a.preco_venda
                  from catalogo.adicional a join catalogo.adicional_produto ap on ap.adicional_id = a.id
                 where a.bar_id = :bar and a.deleted_at is null
                 order by a.ordem, lower(a.nome)
                """, p("bar", bar), (rs, i) -> {
            adicionais.computeIfAbsent(uuid(rs, "produto_id"), k -> new java.util.ArrayList<>())
                    .add(new AdicionalPdv(uuid(rs, "id"), rs.getString("nome"), rs.getBigDecimal("preco_venda")));
            return 0;
        });
        List<ItemCatalogo> itens = lista(ITENS, p("bar", bar), (rs, i) -> {
            String motivo = rs.getString("motivo");
            UUID id = uuid(rs, "id");
            String tipo = rs.getString("tipo");
            return new ItemCatalogo(tipo, id, rs.getString("nome"), uuid(rs, "categoria_id"),
                    rs.getBigDecimal("preco_venda"), rs.getString("foto_key"), rs.getString("centro_custo"), motivo == null, motivo,
                    inteiro(rs, "restam"), "PRODUTO".equals(tipo) ? adicionais.getOrDefault(id, List.of()) : List.of());
        });
        return new Catalogo(categorias, itens);
    }

    @Override
    public Optional<Precificado> precoProduto(UUID bar, UUID produtoId) {
        return um("""
                select id, nome, preco_venda, centro_custo from catalogo.produto
                 where id = :id and bar_id = :bar and deleted_at is null and tipo in ('PRODUTO', 'COMPOSTO')
                """, p("id", produtoId).e("bar", bar), (rs, i) -> new Precificado("PRODUTO", uuid(rs, "id"), null,
                rs.getString("nome"), rs.getBigDecimal("preco_venda"), rs.getString("centro_custo")));
    }

    @Override
    public Optional<Precificado> precoCombo(UUID bar, UUID comboId) {
        return um("""
                select k.id, k.nome, k.preco_venda, b.centro_custo from catalogo.combo k join catalogo.produto b on b.id = k.produto_base_id
                 where k.id = :id and k.bar_id = :bar and k.deleted_at is null
                """, p("id", comboId).e("bar", bar), (rs, i) -> new Precificado("COMBO", null, uuid(rs, "id"),
                rs.getString("nome"), rs.getBigDecimal("preco_venda"), rs.getString("centro_custo")));
    }

    @Override
    public Optional<Detalhe> detalhe(UUID bar, UUID id) {
        return um("""
                select id, numero, origem, realizada_em, subtotal, desconto, total, situacao, usuario_nome, terminal, motivo_cancelamento
                  from venda.venda where id = :id and bar_id = :bar
                """, p("id", id).e("bar", bar), (rs, i) -> new Detalhe(uuid(rs, "id"), rs.getLong("numero"), rs.getString("origem"),
                instante(rs, "realizada_em"), rs.getBigDecimal("subtotal"), rs.getBigDecimal("desconto"), rs.getBigDecimal("total"),
                rs.getString("situacao"), rs.getString("usuario_nome"), rs.getString("terminal"), rs.getString("motivo_cancelamento"),
                itens(id), pagamentos(id)));
    }

    private List<ItemVendido> itens(UUID vendaId) {
        return lista("""
                select tipo, produto_id, combo_id, nome, quantidade, preco_unitario, subtotal, centro_custo, adicionais
                  from venda.venda_item where venda_id = :v order by nome
                """, p("v", vendaId), (rs, i) -> new ItemVendido(rs.getString("tipo"), uuid(rs, "produto_id"), uuid(rs, "combo_id"),
                rs.getString("nome"), rs.getInt("quantidade"), rs.getBigDecimal("preco_unitario"), rs.getBigDecimal("subtotal"),
                rs.getString("centro_custo"), rs.getString("adicionais")));
    }

    private List<PagamentoVenda> pagamentos(UUID vendaId) {
        return lista("select metodo, tipo_cartao, valor, valor_recebido, troco from venda.pagamento where venda_id = :v",
                p("v", vendaId), (rs, i) -> new PagamentoVenda(rs.getString("metodo"), rs.getString("tipo_cartao"),
                        rs.getBigDecimal("valor"), rs.getBigDecimal("valor_recebido"), rs.getBigDecimal("troco")));
    }

    private static final String RESUMO = """
            select v.id, v.numero, v.realizada_em, v.origem, v.total, v.desconto, v.situacao, v.usuario_nome,
                   (select string_agg(distinct pg.metodo, ' + ') from venda.pagamento pg where pg.venda_id = v.id) as metodos,
                   (select string_agg(i.quantidade || 'x ' || i.nome, ', ' order by i.nome) from venda.venda_item i where i.venda_id = v.id) as itens
              from venda.venda v
             where v.bar_id = :bar
            """;

    private static final RowMapper<Resumo> MAP_RESUMO = (rs, i) -> new Resumo(uuid(rs, "id"), rs.getLong("numero"),
            instante(rs, "realizada_em"), rs.getString("origem"), rs.getBigDecimal("total"), rs.getBigDecimal("desconto"),
            rs.getString("metodos"), rs.getString("itens"), rs.getString("situacao"), rs.getString("usuario_nome"));

    @Override
    public List<Resumo> ultimas(UUID bar, int limite) {
        return lista(RESUMO + " order by v.realizada_em desc limit :lim", p("bar", bar).e("lim", limite), MAP_RESUMO);
    }

    @Override
    public List<Resumo> doTurno(UUID bar, UUID turnoId) {
        return lista(RESUMO + " and v.turno_id = :t order by v.realizada_em desc", p("bar", bar).e("t", turnoId), MAP_RESUMO);
    }

    @Override
    public boolean cancelar(UUID bar, UUID id, String usuario, String motivo) {
        return executar("""
                update venda.venda set situacao = 'CANCELADA', cancelada_em = now(), cancelada_por = :u, motivo_cancelamento = :m,
                       updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and situacao = 'CONCLUIDA'
                """, p("id", id).e("bar", bar).e("u", usuario).e("m", motivo).e("quem", usuarioId())) == 1;
    }
}
