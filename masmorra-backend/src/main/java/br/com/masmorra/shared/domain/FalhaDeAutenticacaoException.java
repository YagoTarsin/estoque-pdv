package br.com.masmorra.shared.domain;

import java.util.Map;

/**
 * Falha ao entrar ou renovar a sessão. O {@code tipo} vira o código que o painel traduz em mensagem
 * (credenciais inválidas, bloqueio temporário com a hora, acesso inativo, sessão inválida).
 */
public class FalhaDeAutenticacaoException extends RuntimeException {

    public enum Tipo {
        CREDENCIAIS_INVALIDAS(401), BLOQUEIO_TEMPORARIO(429), ACESSO_SUSPENSO(403), SESSAO_INVALIDA(401);

        private final int status;

        Tipo(int status) {
            this.status = status;
        }

        public int status() {
            return status;
        }
    }

    private final Tipo tipo;
    private final Map<String, String> dados;

    public FalhaDeAutenticacaoException(Tipo tipo, String mensagem) {
        this(tipo, mensagem, Map.of());
    }

    public FalhaDeAutenticacaoException(Tipo tipo, String mensagem, Map<String, String> dados) {
        super(mensagem);
        this.tipo = tipo;
        this.dados = Map.copyOf(dados);
    }

    public Tipo getTipo() {
        return tipo;
    }

    public Map<String, String> getDados() {
        return dados;
    }
}
