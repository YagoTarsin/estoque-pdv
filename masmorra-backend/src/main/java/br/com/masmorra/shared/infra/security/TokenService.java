package br.com.masmorra.shared.infra.security;

import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Emite o access token (JWT RS256, 15 min): sub = id do usuário, bid = bar (tenant), perms = códigos de permissão.
 * Claims de exibição: nome (vai para a auditoria), perfil, bar_nome e sid (sessão).
 */
@Component
public class TokenService {

    public static final String CLAIM_BAR = "bid";
    public static final String CLAIM_PERMISSOES = "perms";
    public static final String CLAIM_NOME = "nome";
    public static final String CLAIM_PERFIL = "perfil";
    public static final String CLAIM_NOME_BAR = "bar_nome";
    public static final String CLAIM_SESSAO = "sid";

    private final JwtEncoder encoder;
    private final JwtProperties props;

    public TokenService(JwtEncoder encoder, JwtProperties props) {
        this.encoder = encoder;
        this.props = props;
    }

    /** {@code extras}: claims de exibição (nome, perfil, bar_nome, sid). Valores nulos são ignorados. */
    public String emitirAccessToken(UUID usuarioId, UUID barId, Collection<String> permissoes, Map<String, String> extras) {
        Instant agora = Instant.now();
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(props.issuer())
                .subject(usuarioId.toString())
                .issuedAt(agora)
                .expiresAt(agora.plus(props.accessTtl()))
                .claim(CLAIM_BAR, barId.toString())
                .claim(CLAIM_PERMISSOES, List.copyOf(permissoes));
        extras.forEach((nome, valor) -> {
            if (valor != null && !valor.isBlank()) claims.claim(nome, valor);
        });
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}
