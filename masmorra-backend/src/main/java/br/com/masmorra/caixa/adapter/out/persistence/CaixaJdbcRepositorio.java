package br.com.masmorra.caixa.adapter.out.persistence;

import br.com.masmorra.caixa.application.port.out.CaixaRepositorio;
import br.com.masmorra.caixa.domain.model.Caixa.Movimento;
import br.com.masmorra.caixa.domain.model.Caixa.Totais;
import br.com.masmorra.caixa.domain.model.Caixa.Turno;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
class CaixaJdbcRepositorio extends JdbcSuporte implements CaixaRepositorio {

    private static final String TURNO = """
            select id, situacao, aberto_em, troco_inicial, operador, aberto_por, fechado_em, fechado_por, declarado_dinheiro,
                   declarado_cartao, declarado_pix, observacao, version
              from caixa.turno where bar_id = :bar
            """;

    private static final RowMapper<Turno> MAP = (rs, i) -> new Turno(uuid(rs, "id"), rs.getString("situacao"),
            instante(rs, "aberto_em"), rs.getBigDecimal("troco_inicial"), rs.getString("operador"), rs.getString("aberto_por"),
            instante(rs, "fechado_em"), rs.getString("fechado_por"), rs.getBigDecimal("declarado_dinheiro"),
            rs.getBigDecimal("declarado_cartao"), rs.getBigDecimal("declarado_pix"), rs.getString("observacao"), rs.getLong("version"));

    CaixaJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public Optional<Turno> aberto(UUID bar) {
        return um(TURNO + " and situacao = 'ABERTO'", p("bar", bar), MAP);
    }

    @Override
    public Optional<Turno> turno(UUID bar, UUID id) {
        return um(TURNO + " and id = :id", p("bar", bar).e("id", id), MAP);
    }

    @Override
    public List<Turno> desde(UUID bar, Instant inicio) {
        return lista(TURNO + " and aberto_em >= :inicio order by aberto_em desc", p("bar", bar).e("inicio", inicio), MAP);
    }

    @Override
    public void abrir(UUID bar, UUID id, BigDecimal troco, String operador, String abertoPor) {
        executar("""
                insert into caixa.turno (id, bar_id, troco_inicial, operador, aberto_por, created_by, updated_by)
                values (:id, :bar, :troco, :operador, :por, :quem, :quem)
                """, p("id", id).e("bar", bar).e("troco", troco).e("operador", operador).e("por", abertoPor).e("quem", usuarioId()));
    }

    @Override
    public void registrarMovimento(UUID turnoId, UUID id, String tipo, BigDecimal valor, String motivo, String usuario) {
        executar("""
                insert into caixa.movimento (id, turno_id, tipo, valor, motivo, usuario_nome, created_by)
                values (:id, :turno, :tipo, :valor, :motivo, :usuario, :quem)
                """, p("id", id).e("turno", turnoId).e("tipo", tipo).e("valor", valor).e("motivo", motivo).e("usuario", usuario)
                .e("quem", usuarioId()));
    }

    @Override
    public List<Movimento> movimentos(UUID turnoId) {
        return lista("select id, tipo, valor, motivo, registrado_em, usuario_nome from caixa.movimento where turno_id = :t order by registrado_em",
                p("t", turnoId), (rs, i) -> new Movimento(uuid(rs, "id"), rs.getString("tipo"), rs.getBigDecimal("valor"),
                        rs.getString("motivo"), instante(rs, "registrado_em"), rs.getString("usuario_nome")));
    }

    @Override
    public Totais totais(UUID turnoId) {
        return jdbc.sql("""
                select coalesce(sum(pg.valor) filter (where pg.metodo = 'DINHEIRO'), 0) as dinheiro,
                       coalesce(sum(pg.valor) filter (where pg.metodo = 'CARTAO'), 0) as cartao,
                       coalesce(sum(pg.valor) filter (where pg.tipo_cartao = 'CREDITO'), 0) as credito,
                       coalesce(sum(pg.valor) filter (where pg.tipo_cartao = 'DEBITO'), 0) as debito,
                       coalesce(sum(pg.valor) filter (where pg.metodo = 'PIX'), 0) as pix,
                       (select coalesce(sum(valor), 0) from caixa.movimento where turno_id = :t and tipo = 'SANGRIA') as sangrias,
                       (select coalesce(sum(valor), 0) from caixa.movimento where turno_id = :t and tipo = 'REFORCO') as reforcos,
                       (select count(*) from venda.venda where turno_id = :t and situacao = 'CONCLUIDA') as vendas,
                       (select coalesce(sum(desconto), 0) from venda.venda where turno_id = :t and situacao = 'CONCLUIDA') as descontos
                  from venda.venda v join venda.pagamento pg on pg.venda_id = v.id
                 where v.turno_id = :t and v.situacao = 'CONCLUIDA'
                """).params(p("t", turnoId)).query((rs, i) -> new Totais(rs.getBigDecimal("dinheiro"), rs.getBigDecimal("cartao"),
                rs.getBigDecimal("credito"), rs.getBigDecimal("debito"), rs.getBigDecimal("pix"), rs.getBigDecimal("sangrias"),
                rs.getBigDecimal("reforcos"), rs.getLong("vendas"), rs.getBigDecimal("descontos"))).single();
    }

    @Override
    public void fechar(UUID bar, UUID id, BigDecimal dinheiro, BigDecimal cartao, BigDecimal pix, String observacao,
                       String fechadoPor, long version) {
        executarComVersao("""
                update caixa.turno set situacao = 'FECHADO', fechado_em = now(), fechado_por = :por, declarado_dinheiro = :d,
                       declarado_cartao = :c, declarado_pix = :x, observacao = :obs, updated_at = now(), updated_by = :quem,
                       version = version + 1
                 where id = :id and bar_id = :bar and situacao = 'ABERTO' and version = :version
                """, p("id", id).e("bar", bar).e("por", fechadoPor).e("d", dinheiro).e("c", cartao).e("x", pix).e("obs", observacao)
                .e("quem", usuarioId()).e("version", version));
    }
}
