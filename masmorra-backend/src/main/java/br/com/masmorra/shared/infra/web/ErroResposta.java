package br.com.masmorra.shared.infra.web;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/**
 * Corpo de todo erro. {@code campos} (validação e duplicidade) traz a mensagem por campo; {@code codigo} identifica
 * casos que o painel trata de forma própria (VERSAO_CONFLITANTE, BLOQUEIO_TEMPORARIO...); {@code dados} traz valores
 * extras desse código (ex.: {@code bloqueadoAte}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErroResposta(int status, String mensagem, Map<String, String> campos, String codigo,
                           Map<String, String> dados, Instant timestamp) {

    public static ErroResposta de(int status, String mensagem) {
        return new ErroResposta(status, mensagem, null, null, null, Instant.now());
    }

    public static ErroResposta comCampos(int status, String mensagem, Map<String, String> campos) {
        return new ErroResposta(status, mensagem, campos, null, null, Instant.now());
    }

    public static ErroResposta comCodigo(int status, String mensagem, String codigo) {
        return new ErroResposta(status, mensagem, null, codigo, null, Instant.now());
    }

    public static ErroResposta comCodigoEDados(int status, String mensagem, String codigo, Map<String, String> dados) {
        return new ErroResposta(status, mensagem, null, codigo, dados.isEmpty() ? null : dados, Instant.now());
    }
}
