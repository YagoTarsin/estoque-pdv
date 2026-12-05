package br.com.masmorra.acesso.application.port.out;

import br.com.masmorra.acesso.domain.model.Acesso.Perfil;
import br.com.masmorra.acesso.domain.model.Acesso.Permissao;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface PerfilRepositorio {

    /** Permissões efetivas do usuário: todas do catálogo se o perfil for fixo; senão as do perfil. */
    List<String> permissoesEfetivas(UUID usuarioId);

    List<Permissao> catalogo();

    Set<String> codigosDoCatalogo();

    List<Perfil> listar(UUID barId);

    Optional<Perfil> buscar(UUID barId, UUID id);

    boolean nomeEmUso(UUID barId, String nome, UUID ignorarId);

    void inserir(UUID barId, UUID id, String nome, String descricao, List<String> permissoes);

    void atualizar(UUID barId, UUID id, String nome, String descricao, List<String> permissoes, long version);

    void excluir(UUID barId, UUID id);
}
