package br.com.masmorra.acesso.domain.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Senhas vindas do sistema antigo (Supabase): {@code LEGADO:salt$sha256hex(salt + senha)}. O login confere esse
 * formato uma única vez e troca o hash por BCrypt (o formato antigo não é aceito em senhas novas).
 */
public final class SenhaLegada {

    public static final String PREFIXO = "LEGADO:";

    private SenhaLegada() {
    }

    public static boolean ehLegada(String hash) {
        return hash != null && hash.startsWith(PREFIXO);
    }

    public static boolean confere(String senha, String hash) {
        if (!ehLegada(hash) || senha == null) return false;
        String resto = hash.substring(PREFIXO.length());
        int sep = resto.indexOf('$');
        if (sep < 0) return false;
        String salt = resto.substring(0, sep);
        String esperado = resto.substring(sep + 1);
        return MessageDigest.isEqual(sha256(salt + senha.trim()).getBytes(StandardCharsets.UTF_8),
                esperado.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    static String sha256(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
