package br.com.masmorra.shared.domain;

/** Registro alterado por outra pessoa desde a leitura (HTTP 409, código VERSAO_CONFLITANTE). */
public class ConflitoDeVersaoException extends RuntimeException {

    public ConflitoDeVersaoException(String mensagem) {
        super(mensagem);
    }
}
