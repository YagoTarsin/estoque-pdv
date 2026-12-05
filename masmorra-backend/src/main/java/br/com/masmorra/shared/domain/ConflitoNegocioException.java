package br.com.masmorra.shared.domain;

/** Ação que conflita com o estado atual, ex.: caixa já aberto (HTTP 409). */
public class ConflitoNegocioException extends RuntimeException {

    public ConflitoNegocioException(String mensagem) {
        super(mensagem);
    }
}
