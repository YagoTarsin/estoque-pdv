package br.com.masmorra.shared.domain;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Acumula as mensagens de validação por campo (a primeira de cada campo vale) e lança {@link ValidacaoException}
 * (422) com todas de uma vez, como o painel espera. As mensagens são as exibidas ao usuário.
 */
public final class Validador {

    private final Map<String, String> erros = new LinkedHashMap<>();

    /** Texto sem espaços nas pontas; vazio vira {@code null}. */
    public static String limpo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    public static String digitos(String valor) {
        return valor == null ? null : limpo(valor.replaceAll("\\D", ""));
    }

    public Validador erro(String campo, String mensagem) {
        erros.putIfAbsent(campo, mensagem);
        return this;
    }

    /** {@code mensagemObrigatorio} nulo = campo opcional. */
    public Validador texto(String campo, String valor, int max, String mensagemObrigatorio) {
        String v = limpo(valor);
        if (v == null) {
            if (mensagemObrigatorio != null) erro(campo, mensagemObrigatorio);
        } else if (v.length() > max) {
            erro(campo, "Máximo de " + max + " caracteres.");
        }
        return this;
    }

    public Validador obrigatorio(String campo, Object valor, String mensagem) {
        if (valor == null) erro(campo, mensagem);
        return this;
    }

    /** Valor obrigatório e maior ou igual a zero. */
    public Validador naoNegativo(String campo, BigDecimal valor, String mensagemObrigatorio) {
        if (valor == null) erro(campo, mensagemObrigatorio);
        else if (valor.signum() < 0) erro(campo, "Não pode ser negativo.");
        return this;
    }

    /** Valor obrigatório e maior que zero. */
    public Validador positivo(String campo, BigDecimal valor, String mensagemObrigatorio) {
        if (valor == null) erro(campo, mensagemObrigatorio);
        else if (valor.signum() <= 0) erro(campo, "Precisa ser maior que zero.");
        return this;
    }

    public Validador entre(String campo, String valor, Set<String> permitidos, String mensagem) {
        if (valor == null || !permitidos.contains(valor)) erro(campo, mensagem);
        return this;
    }

    public boolean ok() {
        return erros.isEmpty();
    }

    public void lancar() {
        if (!erros.isEmpty()) throw new ValidacaoException(erros);
    }
}
