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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Chopp com controle real contra o seed de dev (R__dev_seed_exemplos_chopp.sql). */
@SuppressWarnings({"rawtypes", "unchecked"})
class ChoppHttpTest extends IntegracaoBase {

    static final String IPA = "0e000000-0000-7000-8000-000000000100";
    static final String IPA_4 = "0e000000-0000-7000-8000-000000000020";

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
    void trocaRegistradaParaTrasPassaAsVendasParaOProximoEPodeSerDesfeita() {
        HttpHeaders h = admin();
        BigDecimal antes = saldo(IPA);
        String duasHoras = Instant.now().minus(2, ChronoUnit.HOURS).toString();

        ResponseEntity<Map> previa = http.exchange("/api/chopps/" + IPA + "/troca/previa?motivo=SECOU&trocadoEm=" + duasHoras,
                HttpMethod.GET, new HttpEntity<>(h), Map.class);
        assertThat(previa.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) previa.getBody().get("movidoMl")).doubleValue()).isEqualTo(2400.0);

        ResponseEntity<Map> troca = http.exchange("/api/chopps/" + IPA + "/troca", HttpMethod.POST,
                new HttpEntity<>(Map.of("motivo", "SECOU", "trocadoEm", duasHoras), h), Map.class);
        assertThat(troca.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(troca.getBody()).containsEntry("avaliacao", "NORMAL").containsEntry("proximoNumero", 5);
        assertThat(((Number) troca.getBody().get("vendidoMl")).doubleValue()).isEqualTo(29100.0);
        assertThat(saldo(IPA)).isEqualByComparingTo(antes.subtract(new BigDecimal("900")));
        assertThat(jdbc.queryForObject("select situacao from estoque.barril where id = ?::uuid", String.class, IPA_4)).isEqualTo("ESGOTADO");

        ResponseEntity<Map> chopp = http.exchange("/api/chopps/" + IPA + "/desfazer-troca", HttpMethod.POST, new HttpEntity<>(h), Map.class);
        assertThat(chopp.getStatusCode()).isEqualTo(HttpStatus.OK);
        List<Map> barris = (List<Map>) chopp.getBody().get("barris");
        assertThat(barris.get(0)).containsEntry("id", IPA_4).containsEntry("situacao", "NA_TORNEIRA");
        assertThat(((Number) barris.get(0).get("vendidoMl")).doubleValue()).isEqualTo(31500.0);
        assertThat(saldo(IPA)).isEqualByComparingTo(antes);
        assertThat(jdbc.queryForObject("select count(*) from estoque.perda where origem_id = ?::uuid", Integer.class, IPA_4)).isZero();
    }

    @Test
    void cadastroCompletoCriaCoposEBarrisEOFechamentoSeparaONormalDoDesperdicio() {
        HttpHeaders h = admin();
        Map<String, Object> form = Map.of("nome", "Chopp Teste Http", "perdaPct", 8, "barrilVolumeMl", 50000, "barrilCusto", 450,
                "doses", List.of(Map.of("ml", 500, "precoVenda", 20)), "barrisIniciais", 2);
        ResponseEntity<Map> criado = http.exchange("/api/chopps", HttpMethod.POST, new HttpEntity<>(form, h), Map.class);
        assertThat(criado.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = (String) criado.getBody().get("id");
        List<Map> barris = (List<Map>) criado.getBody().get("barris");
        assertThat(barris).extracting(b -> b.get("situacao")).containsExactly("NA_TORNEIRA", "CHEIO");
        String torneira = (String) barris.get(0).get("id");

        // 80 copos de 500 ml = 40 L vendidos de um barril de 50 L
        jdbc.update("update estoque.barril set vendido_ml = 40000 where id = ?::uuid", torneira);
        jdbc.update("update catalogo.produto set quantidade = quantidade - 40000 where id = ?::uuid", id);

        ResponseEntity<Map> troca = http.exchange("/api/chopps/" + id + "/troca", HttpMethod.POST, new HttpEntity<>(Map.of("motivo", "SECOU"), h), Map.class);
        assertThat(troca.getBody()).containsEntry("avaliacao", "ACIMA");
        assertThat(((Number) troca.getBody().get("perdaNormalMl")).doubleValue()).isEqualTo(3478.3);
        assertThat(((Number) troca.getBody().get("perdaExcessoMl")).doubleValue()).isEqualTo(6521.7);
        assertThat(saldo(id)).isEqualByComparingTo("50000");   // só o barril da fila

        List<String> tipos = jdbc.queryForList("""
                select t.codigo_sistema from estoque.perda p join estoque.tipo_perda t on t.id = p.tipo_perda_id
                 where p.origem_id = ?::uuid order by 1""", String.class, torneira);
        assertThat(tipos).containsExactly("CHOPP_EXCESSO", "SOBRA_BARRIL");

        ResponseEntity<Map> excluir = http.exchange("/api/chopps/" + id, HttpMethod.DELETE, new HttpEntity<>(h), Map.class);
        assertThat(excluir.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        UUID.fromString(id);
    }
}
