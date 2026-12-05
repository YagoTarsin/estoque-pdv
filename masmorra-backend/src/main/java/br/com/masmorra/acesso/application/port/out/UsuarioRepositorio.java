package br.com.masmorra.acesso.application.port.out;

import br.com.masmorra.acesso.domain.model.Acesso.Credenciais;
import br.com.masmorra.acesso.domain.model.Acesso.Usuario;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepositorio {

    Optional<Credenciais> credenciaisPorLogin(String login);

    Optional<Credenciais> credenciaisPorId(UUID id);

    /** Soma uma falha e, ao atingir o limite, grava o bloqueio. Devolve o total de falhas seguidas. */
    int registrarFalha(UUID id, int limite, Instant bloquearAte);

    void registrarLogin(UUID id);

    void trocarHash(UUID id, String novoHash);

    List<Usuario> listar(UUID barId);

    Optional<Usuario> buscar(UUID barId, UUID id);

    boolean loginEmUso(String login, UUID ignorarId);

    void inserir(UUID barId, UUID id, String nome, String login, String senhaHash, UUID perfilId);

    void atualizar(UUID barId, UUID id, String nome, String login, UUID perfilId, String situacao, long version);

    void excluir(UUID barId, UUID id);

    /** Usuários ativos com o perfil de permissões fixas (Administrador), sem contar {@code ignorarId}. */
    long administradoresAtivos(UUID barId, UUID ignorarId);
}
