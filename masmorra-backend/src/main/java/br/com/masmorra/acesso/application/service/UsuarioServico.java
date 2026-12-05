package br.com.masmorra.acesso.application.service;

import br.com.masmorra.acesso.application.port.out.PerfilRepositorio;
import br.com.masmorra.acesso.application.port.out.SessaoRepositorio;
import br.com.masmorra.acesso.application.port.out.UsuarioRepositorio;
import br.com.masmorra.acesso.domain.model.Acesso;
import br.com.masmorra.acesso.domain.model.Acesso.Perfil;
import br.com.masmorra.acesso.domain.model.Acesso.Usuario;
import br.com.masmorra.acesso.domain.model.Acesso.UsuarioForm;
import br.com.masmorra.acesso.domain.model.RegrasUsuario;
import br.com.masmorra.shared.domain.ConflitoNegocioException;
import br.com.masmorra.shared.domain.DuplicidadeException;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.domain.NaoEncontradoException;
import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Cadastro de usuários. Regras: login único; ninguém exclui, inativa ou tira o perfil de Administrador de si mesmo;
 * o último Administrador ativo não pode ser removido; trocar senha ou inativar encerra as sessões abertas.
 */
@Service
public class UsuarioServico {

    private final UsuarioRepositorio usuarios;
    private final PerfilRepositorio perfis;
    private final SessaoRepositorio sessoes;
    private final PasswordEncoder encoder;

    public UsuarioServico(UsuarioRepositorio usuarios, PerfilRepositorio perfis, SessaoRepositorio sessoes, PasswordEncoder encoder) {
        this.usuarios = usuarios;
        this.perfis = perfis;
        this.sessoes = sessoes;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar(UUID barId) {
        return usuarios.listar(barId);
    }

    @Transactional(readOnly = true)
    public Usuario buscar(UUID barId, UUID id) {
        return usuarios.buscar(barId, id).orElseThrow(UsuarioServico::naoEncontrado);
    }

    @Transactional
    public Usuario criar(UUID barId, UsuarioForm f) {
        RegrasUsuario.validar(f, true);
        String login = RegrasUsuario.normalizarLogin(f.login());
        perfil(barId, f.perfilId());
        if (usuarios.loginEmUso(login, null)) throw new DuplicidadeException("login", "Este login já está em uso.");
        UUID id = Ids.novo();
        usuarios.inserir(barId, id, Validador.limpo(f.nome()), login, encoder.encode(f.senha().trim()), f.perfilId());
        return buscar(barId, id);
    }

    @Transactional
    public Usuario atualizar(UUID barId, UUID id, UUID quemEdita, UsuarioForm f) {
        RegrasUsuario.validar(f, false);
        if (f.version() == null) throw ValidacaoException.campo("version", "Versão obrigatória.");
        Usuario atual = buscar(barId, id);
        Perfil novoPerfil = perfil(barId, f.perfilId());
        String login = RegrasUsuario.normalizarLogin(f.login());
        if (usuarios.loginEmUso(login, id)) throw new DuplicidadeException("login", "Este login já está em uso.");

        boolean deixaDeSerAdmin = atual.perfilFixo() && (!novoPerfil.permissoesFixas() || Acesso.INATIVO.equals(f.situacao()));
        if (id.equals(quemEdita) && deixaDeSerAdmin) {
            throw new ConflitoNegocioException("Você não pode tirar o seu próprio acesso de Administrador nem se inativar.");
        }
        if (id.equals(quemEdita) && Acesso.INATIVO.equals(f.situacao())) {
            throw new ConflitoNegocioException("Você não pode inativar o seu próprio usuário.");
        }
        if (deixaDeSerAdmin && usuarios.administradoresAtivos(barId, id) == 0) {
            throw new ConflitoNegocioException("É preciso manter pelo menos um Administrador ativo.");
        }
        usuarios.atualizar(barId, id, Validador.limpo(f.nome()), login, f.perfilId(), f.situacao(), f.version());
        if (f.senha() != null && !f.senha().isBlank()) {
            usuarios.trocarHash(id, encoder.encode(f.senha().trim()));
            if (!id.equals(quemEdita)) sessoes.revogarTodas(id);
        }
        if (Acesso.INATIVO.equals(f.situacao())) sessoes.revogarTodas(id);
        return buscar(barId, id);
    }

    @Transactional
    public void excluir(UUID barId, UUID id, UUID quemExclui) {
        Usuario atual = buscar(barId, id);
        if (id.equals(quemExclui)) throw new ConflitoNegocioException("Você não pode excluir o seu próprio usuário.");
        if (atual.perfilFixo() && Acesso.ATIVO.equals(atual.situacao()) && usuarios.administradoresAtivos(barId, id) == 0) {
            throw new ConflitoNegocioException("É preciso manter pelo menos um Administrador ativo.");
        }
        sessoes.revogarTodas(id);
        usuarios.excluir(barId, id);
    }

    private Perfil perfil(UUID barId, UUID perfilId) {
        return perfis.buscar(barId, perfilId).orElseThrow(() -> ValidacaoException.campo("perfilId", "Perfil não encontrado."));
    }

    private static NaoEncontradoException naoEncontrado() {
        return new NaoEncontradoException("Usuário não encontrado");
    }
}
