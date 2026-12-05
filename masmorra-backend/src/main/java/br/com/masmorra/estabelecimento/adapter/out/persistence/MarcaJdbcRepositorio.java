package br.com.masmorra.estabelecimento.adapter.out.persistence;

import br.com.masmorra.estabelecimento.application.port.out.MarcaRepositorio;
import br.com.masmorra.estabelecimento.domain.model.Marca;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
class MarcaJdbcRepositorio extends JdbcSuporte implements MarcaRepositorio {

    private static final String SQL = "select nome, nome_sistema, logo_key from estabelecimento.bar where deleted_at is null";
    private static final RowMapper<Marca> MAP = (rs, i) -> new Marca(rs.getString("nome"), rs.getString("nome_sistema"), rs.getString("logo_key"));

    MarcaJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public Optional<Marca> marca(UUID bar) {
        return um(SQL + " and id = :bar", p("bar", bar), MAP);
    }

    @Override
    public Optional<Marca> marcaPadrao() {
        return um(SQL + " order by created_at, id limit 1", java.util.Map.of(), MAP);
    }

    @Override
    public void gravarLogo(UUID bar, String chave) {
        executar("""
                update estabelecimento.bar set logo_key = :k, updated_at = now(), updated_by = :quem, version = version + 1
                 where id = :bar and deleted_at is null
                """, p("bar", bar).e("k", chave).e("quem", usuarioId()));
    }
}
