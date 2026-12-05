package br.com.masmorra.acesso.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Tokens opacos (refresh token, convite, redefinição): 256 bits aleatórios entregues à pessoa; no banco fica só o
 * SHA-256 em hexadecimal (64 caracteres), então um vazamento do banco não revela nenhum token.
 */
public final class Segredos {

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private Segredos() {
    }

    public static String novoToken() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String hash(String token) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
