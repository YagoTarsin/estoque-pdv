package br.com.masmorra.estoque;

import br.com.masmorra.IntegracaoBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Drinks e porções com controle real contra o seed de dev (R__dev_seed_exemplos_receitas.sql). */
@SuppressWarnings({"rawtypes", "unchecked"})
class ReceitaHttpTest extends IntegracaoBase {

    static final String BATATA = "0f000000-0000-7000-8000-000000000101";
    static final String BACON = "0f000000-0000-7000-8000-000000000103";
    static final String MAIONESE = "0f000000-0000-7000-8000-000000000107";
    static final String ALHO = "0f000000-0000-7000-8000-000000000108";
    static final String MOLHO = "0f000000-0000-7000-8000-000000000201";
    static final String BATATA_CASA = "0f000000-0000-7000-8000-000000000301";
    static final String LOTE_BACON_VENCIDO = "0f000000-0000-7000-8000-000000000601";

    @Autowired
    TestRestTemplate http;

    HttpHeaders admin() {
        ResponseEntity<Map> r = http.postForEntity("/api/auth/login", Map.of("login", "admin", "senha", "masmorra"), Map.class);
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth((String) r.getBody().get("accessToken"));
        return h;
    }

    BigDecimal saldo(String id) {
        return jdbc.queryForObject("select quantidade from catalogo.produto where id = ?::uuid", BigDecimal.class, id);
    }

    @Test
    void receitaMostraOBrutoQueSaiDoEstoqueEQuantasDaParaFazer() {
        ResponseEntity<Map> r = http.exchange("/api/receitas/" + BATATA_CASA, HttpMethod.GET, new HttpEntity<>(admin()), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map batata = ((List<Map>) r.getBody().get("itens")).get(0);
        assertThat(((Number) batata.get("quantidade")).doubleValue()).isEqualTo(400.0);
        assertThat(((Number) batata.get("bruta")).doubleValue()).isEqualTo(472.0);
        // o molho (600 ml, 40 ml por porção) limita antes da batata (12 kg / 472 g = 25)
        assertThat(r.getBody()).containsEntry("podeFazer", 15).containsEntry("limitante", "Molho da casa");
        assertThat((List<Map>) r.getBody().get("adicionais")).extracting(a -> a.get("nome")).contains("Bacon extra", "Cheddar");
    }

    @Test
    void producaoTiraOsIngredientesComOFatorEPoeOPrePreparoNoEstoque() {
        BigDecimal maionese = saldo(MAIONESE), alho = saldo(ALHO), molho = saldo(MOLHO);
        ResponseEntity<Map> r = http.exchange("/api/receitas/" + MOLHO + "/producoes", HttpMethod.POST,
                new HttpEntity<>(Map.of("receitas", 1, "produzido", 900), admin()), Map.class);
        assertThat(r.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(saldo(MAIONESE)).isEqualByComparingTo(maionese.subtract(new BigDecimal("700")));
        assertThat(saldo(ALHO)).isEqualByComparingTo(alho.subtract(new BigDecimal("34.5")));
        assertThat(saldo(MOLHO)).isEqualByComparingTo(molho.add(new BigDecimal("900")));
        assertThat(jdbc.queryForObject("select count(*) from estoque.lote where produto_id = ?::uuid and quantidade = 900", Integer.class, MOLHO)).isOne();
    }

    @Test
    void entradaPelaEmbalagemEDescarteDoLoteVencido() {
        HttpHeaders h = admin();
        BigDecimal batata = saldo(BATATA);
        ResponseEntity<Map> e = http.exchange("/api/ingredientes/" + BATATA + "/entradas", HttpMethod.POST,
                new HttpEntity<>(Map.of("embalagens", 2, "custoEmbalagem", 40), h), Map.class);
        assertThat(e.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(saldo(BATATA)).isEqualByComparingTo(batata.add(new BigDecimal("10000")));

        BigDecimal bacon = saldo(BACON);
        ResponseEntity<Map> d = http.exchange("/api/lotes/" + LOTE_BACON_VENCIDO + "/descartar", HttpMethod.POST, new HttpEntity<>(h), Map.class);
        assertThat(d.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(saldo(BACON)).isEqualByComparingTo(bacon.subtract(new BigDecimal("500")));
        assertThat(jdbc.queryForObject("""
                select count(*) from estoque.perda p join estoque.tipo_perda t on t.id = p.tipo_perda_id
                 where p.origem = 'LOTE' and p.origem_id = ?::uuid and t.codigo_sistema = 'VENCIDO'""", Integer.class, LOTE_BACON_VENCIDO)).isOne();
    }
}
