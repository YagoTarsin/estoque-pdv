package br.com.masmorra.acesso.application.port.out;

import br.com.masmorra.acesso.domain.model.Acesso.Cliente;
import br.com.masmorra.acesso.domain.model.Acesso.RefreshRegistro;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Refresh tokens rotativos (só o hash fica no banco). */
public interface SessaoRepositorio {

    void criar(UUID id, UUID usuarioId, UUID familiaId, String tokenHash, Instant expiraEm, Cliente cliente);

    Optional<RefreshRegistro> buscarPorHash(String tokenHash);

    void rotacionar(UUID id, UUID substitutoId);

    void revogarFamilia(UUID familiaId);

    void revogarTodas(UUID usuarioId);
}
