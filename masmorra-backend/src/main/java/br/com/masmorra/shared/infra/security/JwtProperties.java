package br.com.masmorra.shared.infra.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuração do JWT emitido pelo próprio sistema (RS256). Sem chaves configuradas, um par efêmero é gerado na
 * subida (só para desenvolvimento: os access tokens deixam de valer a cada restart; o refresh token, que fica no
 * banco, continua renovando a sessão).
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String issuer, Duration accessTtl, Duration refreshTtl, String privateKeyPem,
                            String publicKeyPem) {
    public JwtProperties {
        if (issuer == null) issuer = "masmorra";
        if (accessTtl == null) accessTtl = Duration.ofMinutes(15);
        if (refreshTtl == null) refreshTtl = Duration.ofDays(30);
    }
}
