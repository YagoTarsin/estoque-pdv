package br.com.masmorra.shared.domain;

/** Sem permissão para a ação (HTTP 403). */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
