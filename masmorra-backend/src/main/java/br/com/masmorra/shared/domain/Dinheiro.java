package br.com.masmorra.shared.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Arredondamento de valores em reais (2 casas, meio para cima) e custos (6 casas). */
public final class Dinheiro {

    public static final BigDecimal ZERO = new BigDecimal("0.00");

    private Dinheiro() {
    }

    public static BigDecimal reais(BigDecimal valor) {
        return valor == null ? ZERO : valor.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal custo(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO.setScale(6) : valor.setScale(6, RoundingMode.HALF_UP);
    }

    public static BigDecimal nz(BigDecimal valor) {
        return valor == null ? BigDecimal.ZERO : valor;
    }
}
