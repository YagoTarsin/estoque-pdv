package br.com.masmorra.shared.domain;

import java.util.Map;

/** Valor que precisa ser único já está em uso (HTTP 409), com a mensagem no campo. */
public class DuplicidadeException extends RuntimeException {

    private final Map<String, String> campos;

    public DuplicidadeException(String campo, String mensagem) {
        super(mensagem);
        this.campos = Map.of(campo, mensagem);
    }

    public Map<String, String> getCampos() {
        return campos;
    }
}
