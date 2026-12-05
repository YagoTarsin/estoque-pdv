package br.com.masmorra.acesso.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Modelo do controle de acesso: usuários do sistema, perfis (conjuntos de permissões) e sessões. */
public final class Acesso {

    private Acesso() {
    }

    public static final String ATIVO = "ATIVO";
    public static final String INATIVO = "INATIVO";

    /** Dados que o login precisa conferir. */
    public record Credenciais(UUID id, UUID barId, String nome, String login, String senhaHash, String situacao,
                              Instant bloqueadoAte, String perfilNome, String barNome) {
    }

    public record Tokens(String accessToken, String refreshToken) {
    }

    /** De onde veio a requisição de login/refresh (só auditoria). */
    public record Cliente(String terminal, String userAgent) {
    }

    public record RefreshRegistro(UUID id, UUID usuarioId, UUID familiaId, Instant expiraEm, Instant revogadoEm,
                                  UUID substituidoPor) {
    }

    public record PoliticaAcesso(int limiteTentativas, int bloqueioMinutos) {
    }

    public record Usuario(UUID id, String nome, String login, UUID perfilId, String perfilNome, boolean perfilFixo,
                          String situacao, Instant ultimoLoginEm, long version) {
    }

    /** Cadastro/edição de usuário; {@code senha} vazia na edição = mantém a atual. */
    public record UsuarioForm(String nome, String login, String senha, UUID perfilId, String situacao, Long version) {
    }

    public record Permissao(String codigo, String modulo, String acao, String descricao) {
    }

    public record Perfil(UUID id, String nome, String descricao, boolean permissoesFixas, List<String> permissoes,
                         long usuarios, long version) {
    }

    public record PerfilForm(String nome, String descricao, List<String> permissoes, Long version) {
    }
}
