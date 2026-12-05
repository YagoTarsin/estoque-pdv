package br.com.masmorra.estoque.domain.model;

import br.com.masmorra.estoque.domain.model.Receitas.Lote;
import br.com.masmorra.estoque.domain.model.Receitas.LoteBruto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Contas das receitas (sem SQL, sem Spring): bruto pelo fator, quantas dá para fazer, produção e lotes. */
public final class RegrasReceita {

    private RegrasReceita() {
    }

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    /** Bruto = líquido x fator (fator vazio = 1). */
    public static BigDecimal bruta(BigDecimal liquida, BigDecimal fator) {
        return liquida.multiply(fator == null ? BigDecimal.ONE : fator).setScale(3, RoundingMode.HALF_UP);
    }

    /** Quantas vezes o saldo faz a quantidade bruta (nunca negativo; null se a quantidade for zero). */
    public static Integer daPara(BigDecimal saldo, BigDecimal bruta) {
        if (bruta == null || bruta.signum() <= 0) return null;
        if (saldo == null || saldo.signum() <= 0) return 0;
        return saldo.divide(bruta, 0, RoundingMode.FLOOR).intValue();
    }

    /** Margem em % sobre o preço (null sem preço). */
    public static BigDecimal margem(BigDecimal preco, BigDecimal custo) {
        if (preco == null || preco.signum() <= 0) return null;
        return preco.subtract(custo).multiply(CEM).divide(preco, 1, RoundingMode.HALF_UP);
    }

    /** Custo de 1 unidade do preparo: custo da receita / rendimento. */
    public static BigDecimal custoUnidade(BigDecimal custoReceita, BigDecimal rendimento) {
        if (rendimento == null || rendimento.signum() <= 0) return BigDecimal.ZERO;
        return custoReceita.divide(rendimento, 6, RoundingMode.HALF_UP);
    }

    /** Rendimento real da produção em % (produzido / previsto). */
    public static BigDecimal rendimento(BigDecimal produzido, BigDecimal previsto) {
        if (previsto == null || previsto.signum() <= 0) return null;
        return produzido.multiply(CEM).divide(previsto, 1, RoundingMode.HALF_UP);
    }

    /**
     * Quanto resta de cada lote pelo saldo do produto: quem entrou primeiro sai primeiro, então o saldo é dos lotes mais
     * novos. Descartados não entram. Volta na ordem de validade (o que vence primeiro em cima).
     */
    public static List<Lote> lotes(List<LoteBruto> doMaisAntigo, BigDecimal saldo, LocalDate hoje) {
        BigDecimal resta = saldo == null ? BigDecimal.ZERO : saldo.max(BigDecimal.ZERO);
        List<Lote> out = new ArrayList<>();
        List<LoteBruto> doMaisNovo = new ArrayList<>(doMaisAntigo);
        Collections.reverse(doMaisNovo);
        for (LoteBruto l : doMaisNovo) {
            BigDecimal restante = l.quantidade().min(resta);
            resta = resta.subtract(restante);
            if (restante.signum() > 0) {
                out.add(new Lote(l.id(), l.validade(), l.quantidade(), restante, (int) ChronoUnit.DAYS.between(hoje, l.validade()),
                        l.origem(), l.entrouEm()));
            }
        }
        out.sort((a, b) -> a.validade().compareTo(b.validade()));
        return out;
    }

    /** Desvio sobre o consumo teórico, em % (null sem consumo). */
    public static BigDecimal desvioPct(BigDecimal desvio, BigDecimal consumoTeorico) {
        if (consumoTeorico == null || consumoTeorico.signum() <= 0) return null;
        return desvio.multiply(CEM).divide(consumoTeorico, 1, RoundingMode.HALF_UP);
    }
}
