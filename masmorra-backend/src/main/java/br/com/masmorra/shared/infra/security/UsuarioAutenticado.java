package br.com.masmorra.shared.infra.security;

import br.com.masmorra.shared.domain.AcessoNegadoException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;
import java.util.UUID;

/**
 * Usuário, bar (tenant) e terminal da requisição atual. O bar vem SEMPRE do token, nunca do cliente.
 * O terminal ("01", "02"...) vem do cabeçalho {@code X-Terminal} que o painel manda (só informativo/auditoria).
 */
@Component
public class UsuarioAutenticado {

    public static final String CABECALHO_TERMINAL = "X-Terminal";

    /** Vazio quando não há usuário (ex.: agente de impressão, job). */
    public Optional<UUID> usuarioId() {
        return jwt().map(j -> UUID.fromString(j.getSubject()));
    }

    public UUID barId() {
        return jwt().map(j -> j.getClaimAsString(TokenService.CLAIM_BAR))
                .map(UUID::fromString)
                .orElseThrow(() -> new AcessoNegadoException("Requisição sem bar identificado"));
    }

    /** Nome gravado na auditoria (usuario_nome das vendas, do caixa, das perdas...). */
    public String nome() {
        return jwt().map(j -> j.getClaimAsString(TokenService.CLAIM_NOME)).orElse("sistema");
    }

    public Optional<UUID> sessaoId() {
        return jwt().map(j -> j.getClaimAsString(TokenService.CLAIM_SESSAO)).filter(s -> !s.isBlank()).map(UUID::fromString);
    }

    public boolean pode(String permissao) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().map(GrantedAuthority::getAuthority).anyMatch(permissao::equals);
    }

    public Optional<String> terminal() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) return Optional.empty();
        HttpServletRequest req = attrs.getRequest();
        String t = req.getHeader(CABECALHO_TERMINAL);
        return t == null || t.isBlank() ? Optional.empty() : Optional.of(t.trim().length() > 40 ? t.trim().substring(0, 40) : t.trim());
    }

    private Optional<Jwt> jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken token) return Optional.of(token.getToken());
        return Optional.empty();
    }
}
