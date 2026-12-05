package br.com.masmorra.acesso.application.service;

import br.com.masmorra.acesso.application.port.out.PerfilRepositorio;
import br.com.masmorra.acesso.domain.model.Acesso.Perfil;
import br.com.masmorra.acesso.domain.model.Acesso.PerfilForm;
import br.com.masmorra.acesso.domain.model.Acesso.Permissao;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Perfis de acesso. O perfil com permissões fixas (Administrador) não pode ser editado nem excluído. */
@Service
public class PerfilServico {

    private final PerfilRepositorio perfis;

    public PerfilServico(PerfilRepositorio perfis) {
        this.perfis = perfis;
    }

    @Transactional(readOnly = true)
    public List<Permissao> catalogo() {
        return perfis.catalogo();
    }

    @Transactional(readOnly = true)
    public List<Perfil> listar(UUID barId) {
        return perfis.listar(barId);
    }

    @Transactional
    public Perfil criar(UUID barId, PerfilForm f) {
        List<String> permissoes = validar(barId, f, null);
        UUID id = Ids.novo();
        perfis.inserir(barId, id, Validador.limpo(f.nome()), Validador.limpo(f.descricao()), permissoes);
        return buscar(barId, id);
    }

    @Transactional
    public Perfil atualizar(UUID barId, UUID id, PerfilForm f) {
        Perfil atual = buscar(barId, id);
        if (atual.permissoesFixas()) throw new ConflitoNegocioException("O perfil Administrador não pode ser alterado.");
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        List<String> permissoes = validar(barId, f, id);
        perfis.atualizar(barId, id, Validador.limpo(f.nome()), Validador.limpo(f.descricao()), permissoes, f.version());
        return buscar(barId, id);
    }

    @Transactional
    public void excluir(UUID barId, UUID id) {
        Perfil atual = buscar(barId, id);
        if (atual.permissoesFixas()) throw new ConflitoNegocioException("O perfil Administrador não pode ser excluído.");
        if (atual.usuarios() > 0) throw new ConflitoNegocioException("Há usuários com este perfil. Troque o perfil deles antes de excluir.");
        perfis.excluir(barId, id);
    }

    private Perfil buscar(UUID barId, UUID id) {
        return perfis.buscar(barId, id).orElseThrow(() -> new NaoEncontradoException("Perfil não encontrado"));
    }

    private List<String> validar(UUID barId, PerfilForm f, UUID ignorarId) {
        new Validador().texto("nome", f.nome(), 60, "Informe o nome do perfil.").texto("descricao", f.descricao(), 300, null).lancar();
        if (perfis.nomeEmUso(barId, Validador.limpo(f.nome()), ignorarId)) throw new DuplicidadeException("nome", "Já existe um perfil com este nome.");
        List<String> permissoes = f.permissoes() == null ? List.of() : f.permissoes().stream().distinct().toList();
        Set<String> validas = perfis.codigosDoCatalogo();
        if (!validas.containsAll(permissoes)) throw ValidacaoException.campo("permissoes", "Permissão desconhecida.");
        return permissoes;
    }
}
