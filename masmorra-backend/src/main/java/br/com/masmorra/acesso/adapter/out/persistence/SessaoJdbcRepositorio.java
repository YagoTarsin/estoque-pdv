package br.com.masmorra.acesso.adapter.out.persistence;

import br.com.masmorra.acesso.application.port.out.SessaoRepositorio;
import br.com.masmorra.acesso.domain.model.Acesso.Cliente;
import br.com.masmorra.acesso.domain.model.Acesso.RefreshRegistro;
import br.com.masmorra.shared.infra.persistence.JdbcSuporte;
import br.com.masmorra.shared.infra.security.UsuarioAutenticado;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
class SessaoJdbcRepositorio extends JdbcSuporte implements SessaoRepositorio {

    SessaoJdbcRepositorio(JdbcClient jdbc, UsuarioAutenticado usuario) {
        super(jdbc, usuario);
    }

    @Override
    public void criar(UUID id, UUID usuarioId, UUID familiaId, String tokenHash, Instant expiraEm, Cliente cliente) {
        executar("""
                insert into acesso.refresh_token (id, usuario_id, familia_id, token_hash, expira_em, terminal, user_agent)
                values (:id, :usuario, :familia, :hash, :expira, :terminal, :agente)
                """, p("id", id).e("usuario", usuarioId).e("familia", familiaId).e("hash", tokenHash).e("expira", expiraEm)
                .e("terminal", cliente.terminal()).e("agente", cliente.userAgent()));
    }

    @Override
    public Optional<RefreshRegistro> buscarPorHash(String tokenHash) {
        return um("""
                select id, usuario_id, familia_id, expira_em, revogado_em, substituido_por
                  from acesso.refresh_token where token_hash = :hash
                """, p("hash", tokenHash), (rs, i) -> new RefreshRegistro(uuid(rs, "id"), uuid(rs, "usuario_id"),
                uuid(rs, "familia_id"), instante(rs, "expira_em"), instante(rs, "revogado_em"), uuid(rs, "substituido_por")));
    }

    @Override
    public void rotacionar(UUID id, UUID substitutoId) {
        executar("update acesso.refresh_token set revogado_em = now(), substituido_por = :novo where id = :id",
                p("id", id).e("novo", substitutoId));
    }

    @Override
    public void revogarFamilia(UUID familiaId) {
        executar("update acesso.refresh_token set revogado_em = now() where familia_id = :f and revogado_em is null", p("f", familiaId));
    }

    @Override
    public void revogarTodas(UUID usuarioId) {
        executar("update acesso.refresh_token set revogado_em = now() where usuario_id = :u and revogado_em is null", p("u", usuarioId));
    }
}
