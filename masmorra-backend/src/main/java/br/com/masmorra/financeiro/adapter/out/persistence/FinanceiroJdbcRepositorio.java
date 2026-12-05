package br.com.masmorra.financeiro.adapter.out.persistence;

import br.com.masmorra.financeiro.application.port.out.FinanceiroRepositorio;
import br.com.masmorra.financeiro.domain.model.Financeiro;
import br.com.masmorra.financeiro.domain.model.Financeiro.Calor;
import br.com.masmorra.financeiro.domain.model.Financeiro.Despesa;
import br.com.masmorra.financeiro.domain.model.Financeiro.Dia;
import br.com.masmorra.financeiro.domain.model.Financeiro.Perda;
import br.com.masmorra.financeiro.domain.model.Financeiro.Periodo;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorCategoria;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorMetodo;
import br.com.masmorra.financeiro.domain.model.Financeiro.PorProduto;
import br.com.masmorra.financeiro.domain.model.Financeiro.SemMovimento;
import br.com.masmorra.financeiro.domain.model.Financeiro.Totais;
import br.com.masmorra.financeiro.domain.model.Financeiro.TurnoCaixa;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class FinanceiroJdbcRepositorio extends JdbcSuporte implements FinanceiroRepositorio {

    FinanceiroJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    private Parametros periodo(UUID bar, Periodo p) {
        return p("bar", bar).e("de", p.de()).e("ate", p.ate());
    }

    // ------------------------------------------------------------------ despesas / contas a pagar
    /** Colunas da despesa + situação calculada com o "hoje" no fuso do bar. */
    private static final String COLUNAS_DESPESA = """
            d.id, d.descricao, d.categoria, d.valor, d.ocorrida_em, d.usuario_nome, d.vencimento, d.pago_em, d.recorrente,
            d.observacao, d.version,
            case when d.pago_em is not null then 'PAGA'
                 when d.vencimento < (now() at time zone b.fuso_horario)::date then 'VENCIDA'
                 else 'PENDENTE' end as situacao
            from financeiro.despesa d join estabelecimento.bar b on b.id = d.bar_id
            """;

    private static final RowMapper<Despesa> MAP_DESPESA = (rs, i) -> new Despesa(uuid(rs, "id"), rs.getString("descricao"),
            rs.getString("categoria"), rs.getBigDecimal("valor"), instante(rs, "ocorrida_em"), rs.getString("usuario_nome"),
            rs.getObject("vencimento", LocalDate.class), instante(rs, "pago_em"), rs.getBoolean("recorrente"),
            rs.getString("observacao"), rs.getString("situacao"), rs.getLong("version"));

    @Override
    public List<Despesa> despesas(UUID bar, Periodo p) {
        return lista("select " + COLUNAS_DESPESA + """
                 where d.bar_id = :bar and d.deleted_at is null and d.pago_em >= :de and d.pago_em < :ate
                 order by d.pago_em desc
                """, periodo(bar, p), MAP_DESPESA);
    }

    @Override
    public List<Despesa> pendentes(UUID bar) {
        return lista("select " + COLUNAS_DESPESA + """
                 where d.bar_id = :bar and d.deleted_at is null and d.pago_em is null
                 order by d.vencimento, lower(d.descricao)
                """, p("bar", bar), MAP_DESPESA);
    }

    @Override
    public Optional<Despesa> despesa(UUID bar, UUID id) {
        return um("select " + COLUNAS_DESPESA + " where d.bar_id = :bar and d.id = :id and d.deleted_at is null",
                p("bar", bar).e("id", id), MAP_DESPESA);
    }

    @Override
    public void inserirDespesa(UUID bar, UUID id, String descricao, String categoria, BigDecimal valor, Instant quando, LocalDate vencimento,
                               Instant pagoEm, boolean recorrente, UUID recorrenciaId, String observacao, String usuario) {
        executar("""
                insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, pago_em, recorrente,
                                                recorrencia_id, observacao, usuario_nome, created_by, updated_by)
                values (:id, :bar, :desc, :cat, :valor, :quando, :venc, :pago, :rec, :recId, :obs, :usuario, :quem, :quem)
                """, p("id", id).e("bar", bar).e("desc", descricao).e("cat", categoria).e("valor", valor).e("quando", quando)
                .e("venc", vencimento).e("pago", pagoEm).e("rec", recorrente).e("recId", recorrenciaId).e("obs", observacao)
                .e("usuario", usuario).e("quem", usuarioId()));
    }

    @Override
    public void atualizarDespesa(UUID bar, UUID id, String descricao, String categoria, BigDecimal valor, LocalDate vencimento,
                                 boolean recorrente, String observacao, long version) {
        executarComVersao("""
                update financeiro.despesa
                   set descricao = :desc, categoria = :cat, valor = :valor, vencimento = :venc, recorrente = :rec,
                       recorrencia_id = case when :rec then coalesce(recorrencia_id, id) else recorrencia_id end,
                       observacao = :obs, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and version = :version and deleted_at is null
                """, p("id", id).e("bar", bar).e("desc", descricao).e("cat", categoria).e("valor", valor).e("venc", vencimento)
                .e("rec", recorrente).e("obs", observacao).e("quem", usuarioId()).e("version", version));
    }

    @Override
    public void pagar(UUID bar, UUID id, Instant pagoEm) {
        executar("""
                update financeiro.despesa set pago_em = :pago, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", id).e("bar", bar).e("pago", pagoEm).e("quem", usuarioId()));
    }

    @Override
    public void desfazerPagamento(UUID bar, UUID id) {
        executar("""
                update financeiro.despesa set pago_em = null, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :id and bar_id = :bar and deleted_at is null
                """, p("id", id).e("bar", bar).e("quem", usuarioId()));
    }

    @Override
    public UUID recorrencia(UUID bar, UUID id) {
        return um("select recorrencia_id from financeiro.despesa where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar), (rs, i) -> uuid(rs, "recorrencia_id")).orElse(null);
    }

    @Override
    public boolean existeParcela(UUID bar, UUID recorrenciaId, LocalDate vencimento) {
        return existe("""
                select count(*) from financeiro.despesa
                 where bar_id = :bar and recorrencia_id = :rec and vencimento = :venc and deleted_at is null
                """, p("bar", bar).e("rec", recorrenciaId).e("venc", vencimento));
    }

    @Override
    public void excluirDespesa(UUID bar, UUID id) {
        executar("update financeiro.despesa set deleted_at = now(), updated_by = :quem, version = version + 1 where id = :id and bar_id = :bar",
                p("id", id).e("bar", bar).e("quem", usuarioId()));
    }

    @Override
    public BigDecimal custosFixos(UUID bar, LocalDate ini, LocalDate fim) {
        return jdbc.sql("""
                select coalesce(sum(valor), 0) from financeiro.despesa
                 where bar_id = :bar and deleted_at is null and categoria in ('FIXO', 'SALARIO') and vencimento >= :ini and vencimento < :fim
                """).params(p("bar", bar).e("ini", ini).e("fim", fim)).query(BigDecimal.class).single();
    }

    // ------------------------------------------------------------------ meta
    @Override
    public Optional<BigDecimal> meta(UUID bar, LocalDate mes) {
        return um("select valor from financeiro.meta where bar_id = :bar and mes = :mes", p("bar", bar).e("mes", mes),
                (rs, i) -> rs.getBigDecimal("valor"));
    }

    @Override
    public void salvarMeta(UUID bar, LocalDate mes, BigDecimal valor) {
        executar("""
                insert into financeiro.meta (id, bar_id, mes, valor, created_by, updated_by) values (:id, :bar, :mes, :valor, :quem, :quem)
                on conflict (bar_id, mes) do update set valor = excluded.valor, updated_at = now(), updated_by = excluded.updated_by
                """, p("id", Ids.novo()).e("bar", bar).e("mes", mes).e("valor", valor).e("quem", usuarioId()));
    }

    @Override
    public void excluirMeta(UUID bar, LocalDate mes) {
        executar("delete from financeiro.meta where bar_id = :bar and mes = :mes", p("bar", bar).e("mes", mes));
    }

    @Override
    public LocalDate hoje(UUID bar) {
        return um("select (now() at time zone fuso_horario)::date as hoje from estabelecimento.bar where id = :bar", p("bar", bar),
                (rs, i) -> rs.getObject("hoje", LocalDate.class)).orElseGet(LocalDate::now);
    }

    @Override
    public List<Calor> mapaCalor(UUID bar, Periodo p, String fuso) {
        return lista("""
                select extract(isodow from v.realizada_em at time zone :fuso)::int as dia,
                       extract(hour from v.realizada_em at time zone :fuso)::int as hora,
                       count(*) as vendas, sum(v.total) as receita
                  from venda.venda v
                 where v.bar_id = :bar and v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate
                 group by 1, 2 order by 1, 2
                """, periodo(bar, p).e("fuso", fuso), (rs, i) -> new Calor(rs.getInt("dia"), rs.getInt("hora"), rs.getLong("vendas"),
                rs.getBigDecimal("receita")));
    }

    // ------------------------------------------------------------------ relatórios
    private static final String VENDAS_DO_PERIODO = """
            venda.venda v where v.bar_id = :bar and v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate
            """;

    @Override
    public Totais totais(UUID bar, Periodo p) {
        return jdbc.sql("""
                select (select coalesce(sum(v.subtotal), 0) from %1$s) as bruta,
                       (select coalesce(sum(v.desconto), 0) from %1$s) as descontos,
                       (select coalesce(sum(v.total), 0) from %1$s) as liquida,
                       (select count(*) from %1$s) as vendas,
                       (select coalesce(sum(i.quantidade * i.custo_unitario), 0) from venda.venda_item i
                          join venda.venda v on v.id = i.venda_id
                         where v.bar_id = :bar and v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate) as cmv,
                       (select coalesce(sum(pe.custo_total) filter (where not t.consumo_proprio), 0) from estoque.perda pe
                          join estoque.tipo_perda t on t.id = pe.tipo_perda_id
                         where pe.bar_id = :bar and pe.ocorrida_em >= :de and pe.ocorrida_em < :ate) as perdas,
                       (select coalesce(sum(pe.custo_total) filter (where t.consumo_proprio), 0) from estoque.perda pe
                          join estoque.tipo_perda t on t.id = pe.tipo_perda_id
                         where pe.bar_id = :bar and pe.ocorrida_em >= :de and pe.ocorrida_em < :ate) as consumo,
                       (select coalesce(sum(valor), 0) from financeiro.despesa
                         where bar_id = :bar and deleted_at is null and pago_em >= :de and pago_em < :ate) as despesas
                """.formatted(VENDAS_DO_PERIODO.strip())).params(periodo(bar, p))
                .query((rs, i) -> new Totais(rs.getBigDecimal("bruta"), rs.getBigDecimal("descontos"), rs.getBigDecimal("liquida"),
                        rs.getBigDecimal("cmv"), rs.getLong("vendas"), rs.getBigDecimal("perdas"), rs.getBigDecimal("consumo"),
                        rs.getBigDecimal("despesas"))).single();
    }

    @Override
    public List<PorMetodo> porMetodo(UUID bar, Periodo p) {
        return lista("""
                select pg.metodo, count(distinct v.id) as vendas, sum(pg.valor) as valor
                  from venda.venda v join venda.pagamento pg on pg.venda_id = v.id
                 where v.bar_id = :bar and v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate
                 group by pg.metodo order by valor desc
                """, periodo(bar, p), (rs, i) -> new PorMetodo(rs.getString("metodo"), rs.getLong("vendas"), rs.getBigDecimal("valor")));
    }

    @Override
    public List<PorProduto> porProduto(UUID bar, Periodo p, UUID categoriaId) {
        return lista("""
                with itens as (
                    select i.nome, coalesce(cp.nome, ck.nome, 'Sem categoria') as categoria, i.quantidade, i.subtotal,
                           i.quantidade * i.custo_unitario as custo, coalesce(pr.categoria_id, k.categoria_id) as categoria_id
                      from venda.venda_item i join venda.venda v on v.id = i.venda_id
                      left join catalogo.produto pr on pr.id = i.produto_id
                      left join catalogo.combo k on k.id = i.combo_id
                      left join catalogo.categoria cp on cp.id = pr.categoria_id
                      left join catalogo.categoria ck on ck.id = k.categoria_id
                     where v.bar_id = :bar and v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate
                )
                select nome, min(categoria) as categoria, sum(quantidade) as qtd, sum(subtotal) as receita, sum(custo) as custo,
                       sum(sum(subtotal)) over () as total
                  from itens where cast(:cat as uuid) is null or categoria_id = :cat
                 group by nome order by receita desc
                """, periodo(bar, p).e("cat", categoriaId), (rs, i) -> {
            BigDecimal receita = rs.getBigDecimal("receita");
            BigDecimal custo = rs.getBigDecimal("custo");
            return new PorProduto(rs.getString("nome"), rs.getString("categoria"), rs.getLong("qtd"), receita,
                    custo.setScale(2, java.math.RoundingMode.HALF_UP), Financeiro.percentual(receita.subtract(custo), receita),
                    Financeiro.percentual(receita, rs.getBigDecimal("total")));
        });
    }

    @Override
    public List<PorCategoria> porCategoria(UUID bar, Periodo p) {
        return lista("""
                select coalesce(cp.nome, ck.nome, 'Sem categoria') as categoria, sum(i.quantidade) as qtd, sum(i.subtotal) as receita,
                       sum(sum(i.subtotal)) over () as total
                  from venda.venda_item i join venda.venda v on v.id = i.venda_id
                  left join catalogo.produto pr on pr.id = i.produto_id
                  left join catalogo.combo k on k.id = i.combo_id
                  left join catalogo.categoria cp on cp.id = pr.categoria_id
                  left join catalogo.categoria ck on ck.id = k.categoria_id
                 where v.bar_id = :bar and v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate
                 group by 1 order by receita desc
                """, periodo(bar, p), (rs, i) -> new PorCategoria(rs.getString("categoria"), rs.getLong("qtd"), rs.getBigDecimal("receita"),
                Financeiro.percentual(rs.getBigDecimal("receita"), rs.getBigDecimal("total"))));
    }

    @Override
    public List<Dia> porDia(UUID bar, Periodo p, String fuso) {
        return lista("""
                with base as (
                    select (v.realizada_em at time zone :fuso)::date as dia, v.total as receita,
                           (select coalesce(sum(i.quantidade * i.custo_unitario), 0) from venda.venda_item i where i.venda_id = v.id) as custo
                      from venda.venda v
                     where v.bar_id = :bar and v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate
                    union all
                    select (pe.ocorrida_em at time zone :fuso)::date, 0, pe.custo_total from estoque.perda pe
                     where pe.bar_id = :bar and pe.ocorrida_em >= :de and pe.ocorrida_em < :ate
                )
                select dia, sum(receita) as receita, sum(custo) as custos from base group by dia order by dia
                """, periodo(bar, p).e("fuso", fuso), (rs, i) -> {
            BigDecimal receita = rs.getBigDecimal("receita");
            BigDecimal custos = rs.getBigDecimal("custos").setScale(2, java.math.RoundingMode.HALF_UP);
            return new Dia(rs.getDate("dia").toLocalDate(), receita, custos, receita.subtract(custos));
        });
    }

    @Override
    public List<Perda> perdas(UUID bar, Periodo p) {
        return lista("""
                select pe.id, pe.ocorrida_em, t.nome as tipo, t.consumo_proprio, pr.nome as produto, pe.descricao, pe.quantidade,
                       pe.unidade, pe.custo_total, pe.receita_potencial, pe.usuario_nome
                  from estoque.perda pe join estoque.tipo_perda t on t.id = pe.tipo_perda_id
                  left join catalogo.produto pr on pr.id = pe.produto_id
                 where pe.bar_id = :bar and pe.ocorrida_em >= :de and pe.ocorrida_em < :ate order by pe.ocorrida_em desc
                """, periodo(bar, p), (rs, i) -> new Perda(uuid(rs, "id"), instante(rs, "ocorrida_em"), rs.getString("tipo"),
                rs.getBoolean("consumo_proprio"), rs.getString("produto"), rs.getString("descricao"), rs.getBigDecimal("quantidade"),
                rs.getString("unidade"), rs.getBigDecimal("custo_total"), rs.getBigDecimal("receita_potencial"), rs.getString("usuario_nome")));
    }

    @Override
    public List<SemMovimento> semMovimento(UUID bar, Periodo p) {
        return lista("""
                select pr.nome, coalesce(c.nome, 'Sem categoria') as categoria, pr.quantidade, pr.unidade
                  from catalogo.produto pr left join catalogo.categoria c on c.id = pr.categoria_id
                 where pr.bar_id = :bar and pr.deleted_at is null and pr.tipo = 'PRODUTO' and pr.quantidade > 0
                   and not exists (select 1 from venda.venda_item i join venda.venda v on v.id = i.venda_id
                                    where v.situacao = 'CONCLUIDA' and v.realizada_em >= :de and v.realizada_em < :ate
                                      and (i.produto_id = pr.id
                                           or i.combo_id in (select k.id from catalogo.combo k where k.produto_base_id = pr.id)))
                 order by 2, lower(pr.nome)
                """, periodo(bar, p), (rs, i) -> new SemMovimento(rs.getString("nome"), rs.getString("categoria"),
                rs.getBigDecimal("quantidade"), rs.getString("unidade")));
    }

    @Override
    public List<TurnoCaixa> caixas(UUID bar, Periodo p) {
        return lista("""
                with t as (
                    select t.id, t.situacao, t.aberto_em, t.fechado_em, t.operador, t.troco_inicial, t.observacao,
                           t.declarado_dinheiro, t.declarado_cartao, t.declarado_pix,
                           (select count(*) from venda.venda v where v.turno_id = t.id and v.situacao = 'CONCLUIDA') as vendas,
                           (select coalesce(sum(v.total), 0) from venda.venda v where v.turno_id = t.id and v.situacao = 'CONCLUIDA') as total,
                           (select coalesce(sum(pg.valor) filter (where pg.metodo = 'DINHEIRO'), 0) from venda.pagamento pg
                              join venda.venda v on v.id = pg.venda_id where v.turno_id = t.id and v.situacao = 'CONCLUIDA') as dinheiro,
                           (select coalesce(sum(pg.valor) filter (where pg.metodo = 'CARTAO'), 0) from venda.pagamento pg
                              join venda.venda v on v.id = pg.venda_id where v.turno_id = t.id and v.situacao = 'CONCLUIDA') as cartao,
                           (select coalesce(sum(pg.valor) filter (where pg.metodo = 'PIX'), 0) from venda.pagamento pg
                              join venda.venda v on v.id = pg.venda_id where v.turno_id = t.id and v.situacao = 'CONCLUIDA') as pix,
                           (select coalesce(sum(m.valor) filter (where m.tipo = 'SANGRIA'), 0) from caixa.movimento m where m.turno_id = t.id) as sangrias,
                           (select coalesce(sum(m.valor) filter (where m.tipo = 'REFORCO'), 0) from caixa.movimento m where m.turno_id = t.id) as reforcos
                      from caixa.turno t
                     where t.bar_id = :bar and t.aberto_em >= :de and t.aberto_em < :ate
                )
                select t.*, t.troco_inicial + t.dinheiro - t.sangrias + t.reforcos as esperado,
                       case when t.declarado_dinheiro is null then null
                            else (t.declarado_dinheiro - (t.troco_inicial + t.dinheiro - t.sangrias + t.reforcos))
                                 + (coalesce(t.declarado_cartao, t.cartao) - t.cartao) + (coalesce(t.declarado_pix, t.pix) - t.pix) end as diferenca
                  from t order by t.aberto_em desc
                """, periodo(bar, p), (rs, i) -> new TurnoCaixa(uuid(rs, "id"), rs.getString("situacao"), instante(rs, "aberto_em"),
                instante(rs, "fechado_em"), rs.getString("operador"), rs.getLong("vendas"), rs.getBigDecimal("total"),
                rs.getBigDecimal("dinheiro"), rs.getBigDecimal("cartao"), rs.getBigDecimal("pix"), rs.getBigDecimal("sangrias"),
                rs.getBigDecimal("reforcos"), rs.getBigDecimal("esperado"), rs.getBigDecimal("declarado_dinheiro"),
                rs.getBigDecimal("diferenca"), rs.getString("observacao")));
    }

    @Override
    public String fuso(UUID bar) {
        return um("select fuso_horario from estabelecimento.bar where id = :bar", p("bar", bar), (rs, i) -> rs.getString(1))
                .orElse("America/Sao_Paulo");
    }
}
