package br.com.masmorra.estoque;

import br.com.masmorra.estoque.domain.model.RegrasChopp;
import br.com.masmorra.estoque.domain.model.RegrasChopp.Fechamento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Contas do chopp com controle real (sem banco). */
class RegrasChoppTest {

    static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    static void igual(String esperado, BigDecimal valor) {
        assertEquals(0, d(esperado).compareTo(valor), "esperado " + esperado + ", veio " + valor);
    }

    @Test
    void barrilQueRendeuOEsperadoNaoTemDesperdicioAcimaDoNormal() {
        Fechamento f = RegrasChopp.fechar(d("50000"), d("46000"), d("8"), d("450"), null, false);
        igual("4000", f.desperdicioMl());
        igual("4000", f.perdaNormalMl());
        igual("0", f.perdaExcessoMl());
        igual("92.0", f.rendimento());
        assertEquals("NORMAL", f.avaliacao());
    }

    @Test
    void cinquentaLitrosQueSoVenderam40SeparaONormalDoDesperdicio() {
        Fechamento f = RegrasChopp.fechar(d("50000"), d("40000"), d("8"), d("450"), d("0.04"), false);
        igual("10000", f.desperdicioMl());
        igual("3478.3", f.perdaNormalMl());     // 40 L x 8 / 92
        igual("6521.7", f.perdaExcessoMl());
        igual("31.30", f.custoNormal());
        igual("58.70", f.custoExcesso());
        igual("90.00", f.custoDesperdicio());
        igual("260.87", f.receitaPerdida());
        igual("80.0", f.rendimento());
        assertEquals("ACIMA", f.avaliacao());
    }

    @Test
    void vendeuMaisQueOVolumeVoltaODiferencaParaOEstoque() {
        Fechamento f = RegrasChopp.fechar(d("50000"), d("51000"), d("8"), d("450"), null, false);
        igual("-1000", f.desperdicioMl());
        igual("1000", f.excedenteMl());
        igual("0", f.perdaNormalMl());
        igual("0", f.perdaExcessoMl());
        assertEquals("SOBROU", f.avaliacao());
    }

    @Test
    void barrilComProblemaLancaONormalDoQueFoiServidoEORestoComoDesperdicio() {
        Fechamento f = RegrasChopp.fechar(d("50000"), d("20000"), d("8"), d("450"), null, true);
        igual("1739.1", f.perdaNormalMl());
        igual("28260.9", f.perdaExcessoMl());
        assertEquals("PROBLEMA", f.avaliacao());
    }

    @Test
    void acimaDoNormalAteUmPorCentoDoVolumeAindaEhNormal() {
        assertEquals("ACIMA", RegrasChopp.fechar(d("50000"), d("45500"), d("8"), d("450"), null, false).avaliacao());
        assertEquals("NORMAL", RegrasChopp.fechar(d("50000"), d("45600"), d("8"), d("450"), null, false).avaliacao());
    }

    @Test
    void estimativaDoQueRestaDescontaAPerdaNormalOuDaMedicao() {
        igual("36956.5", RegrasChopp.estimado(d("50000"), d("12000"), d("8"), null, null));
        igual("36652.2", RegrasChopp.estimado(d("50000"), d("12000"), d("8"), d("41000"), d("8000")));
        igual("0", RegrasChopp.estimado(d("30000"), d("31500"), d("10"), null, null));
    }

    @Test
    void pesoViraLitrosPelaTaraEDensidade() {
        igual("40990.1", RegrasChopp.restanteDoPeso(d("54.4"), d("13")));
        igual("0", RegrasChopp.restanteDoPeso(d("10"), d("13")));
    }

    @Test
    void medicaoMostraODesperdicioAteAgora() {
        BigDecimal[] p = RegrasChopp.parcial(d("50000"), d("41000"), d("8000"));
        igual("9000", p[0]);
        igual("1000", p[1]);
        igual("88.9", p[2]);
    }

    @Test
    void custoRealDoCopoIncluiORendimento() {
        igual("2.93", RegrasChopp.custoReal(d("300"), d("0.009"), d("92")));
        igual("92", RegrasChopp.rendimentoBase(null, d("8")));
        igual("89.5", RegrasChopp.rendimentoBase(d("89.5"), d("8")));
    }
}
