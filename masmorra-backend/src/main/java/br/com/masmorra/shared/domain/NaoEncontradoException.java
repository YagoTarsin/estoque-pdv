package br.com.masmorra.shared.domain;

/** Registro inexistente ou de outro bar (HTTP 404). */
public class NaoEncontradoException extends RuntimeException {

    public NaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
