package br.com.masmorra.estoque.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Contas do chopp com controle real (sem SQL, sem Spring). Volumes em ml (1 casa), dinheiro com 2 casas, % com 1 casa.
 * <p>
 * Ideia central: a soma dos copos vendidos (vendido) é o teórico; o barril tem o volume comprado. Quando o barril é
 * trocado, o que não virou copo é desperdício. Parte dele é normal (espuma, limpeza da linha, primeiro copo): com perda
 * normal de p%, a cada (100 - p) ml servidos, p ml de perda é esperado. O resto é desperdício acima do normal.
 */
public final class RegrasChopp {

    private RegrasChopp() {
    }

    public static final BigDecimal PERDA_PADRAO = new BigDecimal("8");
    public static final BigDecimal BARRIL_PADRAO_ML = new BigDecimal("50000");
    /** Densidade do chopp (kg por litro), para converter peso em litros. */
    public static final BigDecimal DENSIDADE = new BigDecimal("1.01");
    /** Acima do normal até 1% do volume (menos de um copo grande em 50 L) ainda conta como normal na avaliação. */
    private static final BigDecimal TOLERANCIA = new BigDecimal("0.01");
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal MIL = BigDecimal.valueOf(1000);

    /** Resultado do fechamento de um barril. {@code excedenteMl} = vendido além do volume (sai do estoque a mais). */
    public record Fechamento(BigDecimal desperdicioMl, BigDecimal perdaNormalMl, BigDecimal perdaExcessoMl, BigDecimal excedenteMl,
                             BigDecimal rendimento, BigDecimal custoNormal, BigDecimal custoExcesso, BigDecimal custoDesperdicio,
                             BigDecimal receitaPerdida, String avaliacao) {
    }

    public static BigDecimal pct(BigDecimal configurado) {
        return configurado == null ? PERDA_PADRAO : configurado;
    }

    /**
     * Fecha o barril: {@code problema} = estragou/vazou (avaliação PROBLEMA); {@code precoMl} = preço por ml do copo de
     * referência, para estimar a receita perdida com o desperdício acima do normal.
     */
    public static Fechamento fechar(BigDecimal volumeMl, BigDecimal vendidoMl, BigDecimal perdaPct, BigDecimal custoBarril,
                                    BigDecimal precoMl, boolean problema) {
        BigDecimal p = pct(perdaPct);
        BigDecimal desperdicio = ml(volumeMl.subtract(vendidoMl));
        BigDecimal normal = BigDecimal.ZERO;
        BigDecimal excesso = BigDecimal.ZERO;
        BigDecimal excedente = BigDecimal.ZERO;
        if (desperdicio.signum() > 0) {
            normal = desperdicio.min(perdaNormalEsperada(vendidoMl, p));
            excesso = desperdicio.subtract(normal);
        } else {
            excedente = desperdicio.negate();
        }
        BigDecimal custoMl = volumeMl.signum() > 0 ? custoBarril.divide(volumeMl, 8, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal custoNormal = dinheiro(normal.multiply(custoMl));
        BigDecimal custoExcesso = dinheiro(excesso.multiply(custoMl));
        BigDecimal receita = precoMl == null ? dinheiro(BigDecimal.ZERO) : dinheiro(excesso.multiply(precoMl));
        String avaliacao = avaliar(problema ? "PROBLEMA" : "SECOU", p, desperdicio, excesso, volumeMl);
        return new Fechamento(desperdicio, normal, excesso, excedente, rendimento(vendidoMl, volumeMl),
                custoNormal, custoExcesso, custoNormal.add(custoExcesso), receita, avaliacao);
    }

    /** NORMAL, ACIMA (acima do normal além da tolerância), PROBLEMA, SOBROU (vendeu além do volume) ou SEM_META (sem %). */
    public static String avaliar(String motivo, BigDecimal perdaPct, BigDecimal desperdicioMl, BigDecimal excessoMl, BigDecimal volumeMl) {
        if ("PROBLEMA".equals(motivo)) return "PROBLEMA";
        if ("RETIRADO".equals(motivo)) return "RETIRADO";
        if (desperdicioMl != null && desperdicioMl.signum() < 0) return "SOBROU";
        if (perdaPct == null || excessoMl == null) return "SEM_META";
        return excessoMl.compareTo(volumeMl.multiply(TOLERANCIA)) > 0 ? "ACIMA" : "NORMAL";
    }

    /** Perda normal para o que foi servido: vendido x p / (100 - p). */
    public static BigDecimal perdaNormalEsperada(BigDecimal vendidoMl, BigDecimal perdaPct) {
        BigDecimal p = pct(perdaPct);
        if (p.compareTo(CEM) >= 0) return vendidoMl;
        return ml(vendidoMl.max(BigDecimal.ZERO).multiply(p).divide(CEM.subtract(p), 6, RoundingMode.HALF_UP));
    }

    /** vendido / base em %, 1 casa (null se a base for zero). */
    public static BigDecimal rendimento(BigDecimal vendidoMl, BigDecimal baseMl) {
        if (baseMl == null || baseMl.signum() <= 0) return null;
        return vendidoMl.multiply(CEM).divide(baseMl, 1, RoundingMode.HALF_UP);
    }

    /**
     * Quanto deve ter de verdade no barril: sem medição, volume - vendido - perda normal do que foi vendido; com medição,
     * o restante medido menos o que saiu depois (vendido desde então mais a perda normal disso). Entre 0 e o volume.
     */
    public static BigDecimal estimado(BigDecimal volumeMl, BigDecimal vendidoMl, BigDecimal perdaPct,
                                      BigDecimal medidoRestanteMl, BigDecimal medidoVendidoMl) {
        BigDecimal saiu;
        BigDecimal base;
        if (medidoRestanteMl != null && medidoVendidoMl != null) {
            base = medidoRestanteMl;
            BigDecimal depois = vendidoMl.subtract(medidoVendidoMl).max(BigDecimal.ZERO);
            saiu = depois.add(perdaNormalEsperada(depois, perdaPct));
        } else {
            base = volumeMl;
            saiu = vendidoMl.add(perdaNormalEsperada(vendidoMl, perdaPct));
        }
        return ml(base.subtract(saiu).max(BigDecimal.ZERO).min(volumeMl));
    }

    /** Litros a partir do peso: (peso - tara) / densidade. Nunca negativo. */
    public static BigDecimal restanteDoPeso(BigDecimal pesoKg, BigDecimal taraKg) {
        BigDecimal liquido = pesoKg.subtract(taraKg == null ? BigDecimal.ZERO : taraKg).max(BigDecimal.ZERO);
        return ml(liquido.multiply(MIL).divide(DENSIDADE, 6, RoundingMode.HALF_UP));
    }

    /** Desperdício até a medição: consumido de verdade (volume - restante) contra o vendido naquela hora. */
    public static BigDecimal[] parcial(BigDecimal volumeMl, BigDecimal restanteMl, BigDecimal vendidoMl) {
        BigDecimal consumido = ml(volumeMl.subtract(restanteMl).max(BigDecimal.ZERO));
        BigDecimal desperdicio = ml(consumido.subtract(vendidoMl));
        return new BigDecimal[]{consumido, desperdicio, rendimento(vendidoMl, consumido)};
    }

    /**
     * Custo de verdade do copo: o custo do ml servido dividido pelo rendimento (com 92% de rendimento, para servir 300 ml
     * sai do barril o equivalente a 326 ml). {@code rendimentoPct} em %, entre 1 e 100.
     */
    public static BigDecimal custoReal(BigDecimal ml, BigDecimal custoMl, BigDecimal rendimentoPct) {
        BigDecimal r = rendimentoPct == null ? CEM : rendimentoPct.max(BigDecimal.ONE).min(CEM);
        return ml.multiply(custoMl).multiply(CEM).divide(r, 2, RoundingMode.HALF_UP);
    }

    /** Rendimento que vale para o custo do copo: a média dos últimos barris ou, sem histórico, 100 - perda normal. */
    public static BigDecimal rendimentoBase(BigDecimal rendimentoMedio, BigDecimal perdaPct) {
        return rendimentoMedio != null ? rendimentoMedio.min(CEM) : CEM.subtract(pct(perdaPct));
    }

    public static BigDecimal ml(BigDecimal v) {
        return v.setScale(1, RoundingMode.HALF_UP);
    }

    public static BigDecimal dinheiro(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
