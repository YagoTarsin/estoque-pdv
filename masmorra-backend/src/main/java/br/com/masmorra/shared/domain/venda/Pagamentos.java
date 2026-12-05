package br.com.masmorra.shared.domain.venda;

import br.com.masmorra.shared.domain.ValidacaoException;
import br.com.masmorra.shared.domain.Validador;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Regras de pagamento de venda e de conta. Uma venda pode ter várias formas (pagamento dividido): a soma precisa bater
 * exatamente com o total. Dinheiro pode receber a mais (gera troco); cartão exige débito ou crédito.
 */
public final class Pagamentos {

    public static final Set<String> METODOS = Set.of("DINHEIRO", "CARTAO", "PIX");
    public static final Set<String> TIPOS_CARTAO = Set.of("CREDITO", "DEBITO");

    private Pagamentos() {
    }

    /** O que o operador informou. {@code valorRecebido}: só dinheiro (o que o cliente entregou). */
    public record Entrada(String metodo, String tipoCartao, BigDecimal valor, BigDecimal valorRecebido, String transacaoRef) {
    }

    /** Pagamento validado, pronto para gravar. */
    public record Linha(String metodo, String tipoCartao, BigDecimal valor, BigDecimal valorRecebido, BigDecimal troco,
                        String transacaoRef) {
    }

    /** Total = subtotal - desconto (desconto entre 0 e o subtotal). */
    public static BigDecimal total(BigDecimal subtotal, BigDecimal desconto) {
        BigDecimal d = desconto == null ? BigDecimal.ZERO : desconto;
        if (d.signum() < 0) throw ValidacaoException.campo("desconto", "O desconto não pode ser negativo.");
        if (d.compareTo(subtotal) > 0) throw ValidacaoException.campo("desconto", "O desconto não pode passar do total.");
        return subtotal.subtract(d).setScale(2, RoundingMode.HALF_UP);
    }

    public static List<Linha> validar(List<Entrada> entradas, BigDecimal total) {
        if (entradas == null || entradas.isEmpty()) throw ValidacaoException.campo("pagamentos", "Informe a forma de pagamento.");
        List<Linha> linhas = new ArrayList<>();
        BigDecimal soma = BigDecimal.ZERO;
        for (Entrada e : entradas) {
            Validador v = new Validador().entre("pagamentos", e.metodo(), METODOS, "Forma de pagamento inválida.");
            if (e.valor() == null || e.valor().signum() <= 0) v.erro("pagamentos", "Cada pagamento precisa de valor maior que zero.");
            v.lancar();
            BigDecimal valor = e.valor().setScale(2, RoundingMode.HALF_UP);
            String tipoCartao = null;
            BigDecimal recebido = null;
            BigDecimal troco = null;
            if ("CARTAO".equals(e.metodo())) {
                if (e.tipoCartao() == null || !TIPOS_CARTAO.contains(e.tipoCartao()))
                    throw ValidacaoException.campo("pagamentos", "Escolha débito ou crédito.");
                tipoCartao = e.tipoCartao();
            }
            if ("DINHEIRO".equals(e.metodo()) && e.valorRecebido() != null) {
                recebido = e.valorRecebido().setScale(2, RoundingMode.HALF_UP);
                if (recebido.compareTo(valor) < 0) throw ValidacaoException.campo("valorRecebido", "O valor recebido é menor que o valor a pagar.");
                troco = recebido.subtract(valor);
            }
            soma = soma.add(valor);
            linhas.add(new Linha(e.metodo(), tipoCartao, valor, recebido, troco, Validador.limpo(e.transacaoRef())));
        }
        if (soma.compareTo(total) != 0) {
            throw ValidacaoException.campo("pagamentos", "A soma dos pagamentos (" + soma.toPlainString()
                    + ") não bate com o total (" + total.toPlainString() + ").");
        }
        return linhas;
    }
}
