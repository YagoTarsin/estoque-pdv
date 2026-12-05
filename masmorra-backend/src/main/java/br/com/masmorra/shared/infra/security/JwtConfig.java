package br.com.masmorra.shared.infra.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.UUID;

@Configuration

public class JwtConfig {

    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

    @Bean
    public RSAKey rsaKey(JwtProperties props) throws Exception {
        RSAPublicKey publica;
        RSAPrivateKey privada;
        if (props.privateKeyPem() != null && !props.privateKeyPem().isBlank()
                && props.publicKeyPem() != null && !props.publicKeyPem().isBlank()) {
            KeyFactory kf = KeyFactory.getInstance("RSA");
            privada = (RSAPrivateKey) kf.generatePrivate(new PKCS8EncodedKeySpec(decodificarPem(props.privateKeyPem())));
            publica = (RSAPublicKey) kf.generatePublic(new X509EncodedKeySpec(decodificarPem(props.publicKeyPem())));
        } else {
            log.warn("app.jwt.private-key-pem/public-key-pem não configurados: gerando par RSA EFÊMERO (apenas desenvolvimento).");
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair par = gen.generateKeyPair();
            publica = (RSAPublicKey) par.getPublic();
            privada = (RSAPrivateKey) par.getPrivate();
        }
        return new RSAKey.Builder(publica).privateKey(privada).keyID(UUID.randomUUID().toString()).build();
    }

    @Bean
    public JwtEncoder jwtEncoder(RSAKey rsaKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(rsaKey)));
    }

    @Bean
    public JwtDecoder jwtDecoder(RSAKey rsaKey) throws Exception {
        return NimbusJwtDecoder.withPublicKey(rsaKey.toRSAPublicKey())
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();
    }

    private static byte[] decodificarPem(String pem) {
        String base64 = pem.replaceAll("-----(BEGIN|END) [A-Z ]+-----", "").replaceAll("\\s", "");
        return Base64.getDecoder().decode(base64);
    }
}
