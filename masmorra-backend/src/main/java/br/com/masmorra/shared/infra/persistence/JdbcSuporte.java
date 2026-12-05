package br.com.masmorra.shared.infra.persistence;

import br.com.masmorra.shared.domain.ConflitoDeVersaoException;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Base dos adapters de persistência (SQL direto, sem ORM, como no Sereno). Toda consulta deve ser escopada por
 * bar_id e ignorar linhas com deleted_at. Parâmetros que podem ser nulos entram na SQL com cast explícito
 * (ex.: {@code cast(:x as uuid)}).
 */
public abstract class JdbcSuporte {

    protected final JdbcClient jdbc;
    private final UsuarioAutenticado usuario;

    protected JdbcSuporte(JdbcClient jdbc, UsuarioAutenticado usuario) {
        this.jdbc = jdbc;
        this.usuario = usuario;
    }

    /** Quem está gravando (created_by/updated_by); nulo quando a origem não é um usuário. */
    protected UUID usuarioId() {
        return usuario.usuarioId().orElse(null);
    }

    /** Mapa de parâmetros que aceita {@code null}. */
    protected static Parametros p(String nome, Object valor) {
        return new Parametros().e(nome, valor);
    }

    public static final class Parametros extends LinkedHashMap<String, Object> {
        public Parametros e(String nome, Object valor) {
            put(nome, valor instanceof Instant i ? OffsetDateTime.ofInstant(i, ZoneOffset.UTC) : valor);
            return this;
        }
    }

    protected int executar(String sql, Map<String, Object> parametros) {
        return jdbc.sql(sql).params(parametros).update();
    }

    /** UPDATE com bloqueio otimista: nenhuma linha alterada = alguém mudou antes (409). */
    protected void executarComVersao(String sql, Map<String, Object> parametros) {
        if (executar(sql, parametros) == 0) throw new ConflitoDeVersaoException("versão desatualizada");
    }

    protected <R> List<R> lista(String sql, Map<String, Object> parametros, RowMapper<R> mapper) {
        return jdbc.sql(sql).params(parametros).query(mapper).list();
    }

    protected <R> Optional<R> um(String sql, Map<String, Object> parametros, RowMapper<R> mapper) {
        return jdbc.sql(sql).params(parametros).query(mapper).optional();
    }

    protected boolean existe(String sql, Map<String, Object> parametros) {
        Long n = jdbc.sql(sql).params(parametros).query(Long.class).single();
        return n != null && n > 0;
    }

    protected long contar(String sql, Map<String, Object> parametros) {
        Long n = jdbc.sql(sql).params(parametros).query(Long.class).single();
        return n == null ? 0 : n;
    }

    /** Padrão LIKE para a busca livre (minúsculas; escapa % e _). */
    protected static String like(String busca) {
        String limpo = busca.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + limpo + "%";
    }

    protected static UUID uuid(ResultSet rs, String coluna) throws SQLException {
        return rs.getObject(coluna, UUID.class);
    }

    protected static Instant instante(ResultSet rs, String coluna) throws SQLException {
        Timestamp t = rs.getTimestamp(coluna);
        return t == null ? null : t.toInstant();
    }

    protected static BigDecimal decimal(ResultSet rs, String coluna) throws SQLException {
        return rs.getBigDecimal(coluna);
    }

    protected static Integer inteiro(ResultSet rs, String coluna) throws SQLException {
        int v = rs.getInt(coluna);
        return rs.wasNull() ? null : v;
    }
}
