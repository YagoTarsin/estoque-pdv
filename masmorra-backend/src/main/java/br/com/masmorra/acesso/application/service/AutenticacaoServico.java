package br.com.masmorra.acesso.application.service;

import br.com.masmorra.acesso.application.port.out.PerfilRepositorio;
import br.com.masmorra.acesso.application.port.out.SessaoRepositorio;
import br.com.masmorra.acesso.application.port.out.UsuarioRepositorio;
import br.com.masmorra.acesso.domain.model.Acesso;
import br.com.masmorra.acesso.domain.model.Acesso.Cliente;
import br.com.masmorra.acesso.domain.model.Acesso.Credenciais;
import br.com.masmorra.acesso.domain.model.Acesso.PoliticaAcesso;
import br.com.masmorra.acesso.domain.model.Acesso.RefreshRegistro;
import br.com.masmorra.acesso.domain.model.Acesso.Tokens;
import br.com.masmorra.acesso.domain.model.RegrasUsuario;
import br.com.masmorra.acesso.domain.model.Segredos;
import br.com.masmorra.acesso.domain.model.SenhaLegada;
import br.com.masmorra.shared.domain.FalhaDeAutenticacaoException;
import br.com.masmorra.shared.domain.FalhaDeAutenticacaoException.Tipo;
import br.com.masmorra.shared.domain.Ids;
import br.com.masmorra.shared.infra.security.JwtProperties;
import br.com.masmorra.shared.infra.security.TokenService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.UUID;

/**
 * Login por login + senha, renovação da sessão (refresh token rotativo, reuso derruba a família) e saída.
 * 5 senhas erradas seguidas bloqueiam o usuário por 15 minutos. Senha do sistema antigo (SHA-256) é aceita uma vez
 * e trocada por BCrypt no mesmo login.
 * <p>
 * {@code noRollbackFor}: o contador de tentativas, o bloqueio e a revogação precisam ser gravados mesmo quando a
 * resposta é um erro.
 */
@Service
public class AutenticacaoServico {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("America/Sao_Paulo"));

    private final UsuarioRepositorio usuarios;
    private final PerfilRepositorio perfis;
    private final SessaoRepositorio sessoes;
    private final PasswordEncoder encoder;
    private final TokenService tokens;
    private final JwtProperties jwt;
    private final PoliticaAcesso politica;
    /** Hash de uma senha que ninguém tem: mantém o tempo de resposta igual quando o login não existe. */
    private final String hashFalso;

    public AutenticacaoServico(UsuarioRepositorio usuarios, PerfilRepositorio perfis, SessaoRepositorio sessoes,
                               PasswordEncoder encoder, TokenService tokens, JwtProperties jwt, PoliticaAcesso politica) {
        this.usuarios = usuarios;
        this.perfis = perfis;
        this.sessoes = sessoes;
        this.encoder = encoder;
        this.tokens = tokens;
        this.jwt = jwt;
        this.politica = politica;
        this.hashFalso = encoder.encode(UUID.randomUUID().toString());
    }

    @Transactional(noRollbackFor = FalhaDeAutenticacaoException.class)
    public Tokens login(String loginInformado, String senha, Cliente cliente) {
        String login = RegrasUsuario.normalizarLogin(loginInformado);
        Credenciais c = login == null ? null : usuarios.credenciaisPorLogin(login).orElse(null);
        if (c == null || senha == null || senha.isEmpty()) {
            encoder.matches(String.valueOf(senha), hashFalso);
            throw credenciaisInvalidas();
        }
        Instant agora = Instant.now();
        if (c.bloqueadoAte() != null && c.bloqueadoAte().isAfter(agora)) throw bloqueioTemporario(c.bloqueadoAte());

        if (!senhaConfere(senha, c)) {
            Instant bloquearAte = agora.plus(Duration.ofMinutes(politica.bloqueioMinutos()));
            int tentativas = usuarios.registrarFalha(c.id(), politica.limiteTentativas(), bloquearAte);
            if (tentativas >= politica.limiteTentativas()) throw bloqueioTemporario(bloquearAte);
            throw credenciaisInvalidas();
        }
        if (!Acesso.ATIVO.equals(c.situacao())) {
            throw new FalhaDeAutenticacaoException(Tipo.ACESSO_SUSPENSO, "Seu acesso está inativo. Fale com o administrador.");
        }
        if (SenhaLegada.ehLegada(c.senhaHash())) usuarios.trocarHash(c.id(), encoder.encode(senha.trim()));
        return abrirSessao(c, cliente);
    }

    private boolean senhaConfere(String senha, Credenciais c) {
        if (SenhaLegada.ehLegada(c.senhaHash())) {
            encoder.matches(senha, hashFalso); // mesmo custo de tempo do BCrypt
            return SenhaLegada.confere(senha, c.senhaHash());
        }
        return encoder.matches(senha, c.senhaHash());
    }

    private Tokens abrirSessao(Credenciais c, Cliente cliente) {
        UUID familia = Ids.novo();
        String refresh = Segredos.novoToken();
        sessoes.criar(Ids.novo(), c.id(), familia, Segredos.hash(refresh), Instant.now().plus(jwt.refreshTtl()), cliente);
        usuarios.registrarLogin(c.id());
        return new Tokens(accessToken(c, familia), refresh);
    }

    /** O JWT leva as permissões do perfil, relidas do banco a cada emissão (mudança de perfil vale em até 15 min). */
    private String accessToken(Credenciais c, UUID familiaId) {
        Map<String, String> extras = new java.util.HashMap<>();
        extras.put(TokenService.CLAIM_NOME, c.nome());
        extras.put(TokenService.CLAIM_PERFIL, c.perfilNome());
        extras.put(TokenService.CLAIM_NOME_BAR, c.barNome());
        extras.put(TokenService.CLAIM_SESSAO, familiaId.toString());
        return tokens.emitirAccessToken(c.id(), c.barId(), perfis.permissoesEfetivas(c.id()), extras);
    }

    @Transactional(noRollbackFor = FalhaDeAutenticacaoException.class)
    public Tokens renovar(String refreshToken, Cliente cliente) {
        if (refreshToken == null || refreshToken.isBlank()) throw sessaoInvalida();
        RefreshRegistro reg = sessoes.buscarPorHash(Segredos.hash(refreshToken)).orElseThrow(AutenticacaoServico::sessaoInvalida);
        if (reg.revogadoEm() != null) {
            // token já trocado reapresentado: alguém o copiou. Derruba a família inteira.
            if (reg.substituidoPor() != null) sessoes.revogarFamilia(reg.familiaId());
            throw sessaoInvalida();
        }
        Credenciais c = usuarios.credenciaisPorId(reg.usuarioId()).orElse(null);
        Instant agora = Instant.now();
        if (reg.expiraEm().isBefore(agora) || c == null || !Acesso.ATIVO.equals(c.situacao())) {
            sessoes.revogarFamilia(reg.familiaId());
            throw sessaoInvalida();
        }
        String novo = Segredos.novoToken();
        UUID novoId = Ids.novo();
        sessoes.criar(novoId, c.id(), reg.familiaId(), Segredos.hash(novo), agora.plus(jwt.refreshTtl()), cliente);
        sessoes.rotacionar(reg.id(), novoId);
        return new Tokens(accessToken(c, reg.familiaId()), novo);
    }

    @Transactional
    public void sair(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) return;
        sessoes.buscarPorHash(Segredos.hash(refreshToken)).ifPresent(reg -> sessoes.revogarFamilia(reg.familiaId()));
    }

    private static FalhaDeAutenticacaoException credenciaisInvalidas() {
        return new FalhaDeAutenticacaoException(Tipo.CREDENCIAIS_INVALIDAS, "Login ou senha incorretos.");
    }

    private static FalhaDeAutenticacaoException sessaoInvalida() {
        return new FalhaDeAutenticacaoException(Tipo.SESSAO_INVALIDA, "Sua sessão terminou. Entre de novo.");
    }

    private static FalhaDeAutenticacaoException bloqueioTemporario(Instant ate) {
        return new FalhaDeAutenticacaoException(Tipo.BLOQUEIO_TEMPORARIO,
                "Muitas tentativas erradas. Tente de novo às " + HORA.format(ate) + ".",
                Map.of("bloqueadoAte", ate.toString()));
    }
}
