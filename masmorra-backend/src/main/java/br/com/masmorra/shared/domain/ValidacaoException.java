package br.com.masmorra.shared.domain;

import java.util.Map;

/** Dados inválidos por campo (HTTP 422): {@code campos} traz a mensagem de cada campo. */
public class ValidacaoException extends RuntimeException {

    private final Map<String, String> campos;

    public ValidacaoException(Map<String, String> campos) {
        super("Dados inválidos");
        this.campos = Map.copyOf(campos);
    }

    public static ValidacaoException campo(String campo, String mensagem) {
        return new ValidacaoException(Map.of(campo, mensagem));
    }

    public Map<String, String> getCampos() {
        return campos;
    }
}
