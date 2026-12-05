package br.com.masmorra.caixa.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Caixa (turno): abertura com troco, sangria/reforço, conferência por forma de pagamento no fechamento. */
public final class Caixa {

    private Caixa() {
    }

    public record Turno(UUID id, String situacao, Instant abertoEm, BigDecimal trocoInicial, String operador, String abertoPor,
                        Instant fechadoEm, String fechadoPor, BigDecimal declaradoDinheiro, BigDecimal declaradoCartao,
                        BigDecimal declaradoPix, String observacao, long version) {
    }

    /** Totais do turno: vendas concluídas (pelos pagamentos) e movimentos. */
    public record Totais(BigDecimal dinheiro, BigDecimal cartao, BigDecimal credito, BigDecimal debito, BigDecimal pix,
                         BigDecimal sangrias, BigDecimal reforcos, long vendas, BigDecimal descontos) {
    }

    public record Conferencia(BigDecimal esperado, BigDecimal declarado, BigDecimal diferenca) {
    }

    public record Resumo(BigDecimal trocoInicial, BigDecimal vendasDinheiro, BigDecimal vendasCartao, BigDecimal vendasCredito,
                         BigDecimal vendasDebito, BigDecimal vendasPix, BigDecimal totalVendas, long quantidadeVendas,
                         BigDecimal descontos, BigDecimal sangrias, BigDecimal reforcos, Conferencia dinheiro,
                         Conferencia cartao, Conferencia pix) {
    }

    public record Movimento(UUID id, String tipo, BigDecimal valor, String motivo, Instant registradoEm, String usuario) {
    }

    public record Detalhe(Turno turno, Resumo resumo, List<Movimento> movimentos) {
    }

    public record AberturaForm(BigDecimal trocoInicial, String operador) {
    }

    public record MovimentoForm(String tipo, BigDecimal valor, String motivo) {
    }

    public record FechamentoForm(BigDecimal declaradoDinheiro, BigDecimal declaradoCartao, BigDecimal declaradoPix,
                                 String observacao) {
    }

    /**
     * Esperado em dinheiro = troco inicial + vendas em dinheiro - sangrias + reforços; cartão e pix pelas vendas.
     * Diferença = declarado - esperado (positiva = SOBRA, negativa = FALTA); sem declaração, diferença nula.
     */
    public static Resumo resumir(Turno t, Totais x) {
        BigDecimal esperadoDinheiro = t.trocoInicial().add(x.dinheiro()).subtract(x.sangrias()).add(x.reforcos());
        BigDecimal total = x.dinheiro().add(x.cartao()).add(x.pix());
        return new Resumo(t.trocoInicial(), x.dinheiro(), x.cartao(), x.credito(), x.debito(), x.pix(), total, x.vendas(),
                x.descontos(), x.sangrias(), x.reforcos(), conferir(esperadoDinheiro, t.declaradoDinheiro()),
                conferir(x.cartao(), t.declaradoCartao()), conferir(x.pix(), t.declaradoPix()));
    }

    private static Conferencia conferir(BigDecimal esperado, BigDecimal declarado) {
        BigDecimal e = esperado.setScale(2, RoundingMode.HALF_UP);
        return new Conferencia(e, declarado, declarado == null ? null : declarado.subtract(e));
    }
}
