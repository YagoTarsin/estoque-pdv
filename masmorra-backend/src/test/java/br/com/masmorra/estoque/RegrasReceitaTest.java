package br.com.masmorra.estoque;

import br.com.masmorra.estoque.domain.model.Receitas.Lote;
import br.com.masmorra.estoque.domain.model.Receitas.LoteBruto;
import br.com.masmorra.estoque.domain.model.RegrasReceita;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Contas das receitas (sem banco). */
class RegrasReceitaTest {

    static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    static void igual(String esperado, BigDecimal valor) {
        assertEquals(0, d(esperado).compareTo(valor), "esperado " + esperado + ", veio " + valor);
    }

    @Test
    void brutoEhOLiquidoVezesOFator() {
        igual("472", RegrasReceita.bruta(d("400"), d("1.18")));
        igual("50", RegrasReceita.bruta(d("50"), null));
    }

    @Test
    void quantasDaParaFazerArredondaParaBaixoENuncaFicaNegativo() {
        assertEquals(25, RegrasReceita.daPara(d("12000"), d("472")));
        assertEquals(0, RegrasReceita.daPara(d("-30"), d("472")));
        assertEquals(null, RegrasReceita.daPara(d("100"), d("0")));
    }

    @Test
    void margemECustoDoPreparo() {
        igual("82.5", RegrasReceita.margem(d("32"), d("5.60")));
        igual("0.015035", RegrasReceita.custoUnidade(d("15.035"), d("1000")));
        igual("95.0", RegrasReceita.rendimento(d("950"), d("1000")));
    }

    @Test
    void saldoFicaNosLotesMaisNovosEOQueVencePrimeiroVemEmCima() {
        LocalDate hoje = LocalDate.of(2026, 12, 4);
        UUID velho = UUID.randomUUID(), novo = UUID.randomUUID();
        List<LoteBruto> lotes = List.of(
                new LoteBruto(velho, hoje.minusDays(1), d("500"), "ENTRADA", Instant.parse("2026-11-18T12:00:00Z")),
                new LoteBruto(novo, hoje.plusDays(2), d("1000"), "ENTRADA", Instant.parse("2026-11-21T12:00:00Z")));
        List<Lote> l = RegrasReceita.lotes(lotes, d("1200"), hoje);
        assertEquals(2, l.size());
        assertEquals(velho, l.get(0).id());
        igual("200", l.get(0).restante());
        assertEquals(-1, l.get(0).dias());
        igual("1000", l.get(1).restante());
        assertEquals(1, RegrasReceita.lotes(lotes, d("800"), hoje).size());
    }

    @Test
    void desvioSobreOConsumoTeorico() {
        igual("8.8", RegrasReceita.desvioPct(d("620"), d("7080")));
        assertEquals(null, RegrasReceita.desvioPct(d("10"), d("0")));
    }
}
