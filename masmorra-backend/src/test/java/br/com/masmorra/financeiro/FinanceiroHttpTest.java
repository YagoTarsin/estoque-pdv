package br.com.masmorra.financeiro;

import br.com.masmorra.IntegracaoBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Contas a pagar (pendente → paga, recorrência), meta do mês e mapa de calor, contra o seed de dev. */
@SuppressWarnings({"rawtypes", "unchecked"})
class FinanceiroHttpTest extends IntegracaoBase {

    @Autowired
    TestRestTemplate http;

    HttpHeaders admin() {
        ResponseEntity<Map> r = http.postForEntity("/api/auth/login", Map.of("login", "admin", "senha", "masmorra"), Map.class);
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth((String) r.getBody().get("accessToken"));
        return h;
    }

    String periodo() {
        Instant agora = Instant.now();
        return "de=" + agora.minus(30, ChronoUnit.DAYS) + "&ate=" + agora.plus(1, ChronoUnit.DAYS);
    }

    @Test
    void contaRecorrenteAoPagarGeraADoMesSeguinte() {
        HttpHeaders h = admin();
        LocalDate venc = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3);
        Map<String, Object> form = Map.of("descricao", "Aluguel teste", "categoria", "FIXO", "valor", 3500, "vencimento", venc.toString(),
                "pago", false, "recorrente", true);
        ResponseEntity<Map> criada = http.exchange("/api/despesas", HttpMethod.POST, new HttpEntity<>(form, h), Map.class);
        assertThat(criada.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(criada.getBody()).containsEntry("situacao", "PENDENTE").containsEntry("recorrente", true);
        String id = (String) criada.getBody().get("id");

        ResponseEntity<Map> paga = http.exchange("/api/despesas/" + id + "/pagar", HttpMethod.POST, new HttpEntity<>(h), Map.class);
        assertThat(paga.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(paga.getBody()).containsEntry("situacao", "PAGA");

        // pagar de novo não pode
        ResponseEntity<Map> outra = http.exchange("/api/despesas/" + id + "/pagar", HttpMethod.POST, new HttpEntity<>(h), Map.class);
        assertThat(outra.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        ResponseEntity<Map> contas = http.exchange("/api/contas-pagar?" + periodo(), HttpMethod.GET, new HttpEntity<>(h), Map.class);
        List<Map> pendentes = (List<Map>) contas.getBody().get("pendentes");
        assertThat(pendentes).anySatisfy(d -> {
            assertThat(d).containsEntry("descricao", "Aluguel teste").containsEntry("vencimento", venc.plusMonths(1).toString());
        });
        List<Map> pagas = (List<Map>) contas.getBody().get("pagas");
        assertThat(pagas).anySatisfy(d -> assertThat(d).containsEntry("id", id));

        // desfazer volta a pendente; pagar de novo não duplica a do mês seguinte
        http.exchange("/api/despesas/" + id + "/desfazer-pagamento", HttpMethod.POST, new HttpEntity<>(h), Map.class);
        http.exchange("/api/despesas/" + id + "/pagar", HttpMethod.POST, new HttpEntity<>(h), Map.class);
        Integer proximas = jdbc.queryForObject("select count(*) from financeiro.despesa where descricao = 'Aluguel teste' and vencimento = ?",
                Integer.class, venc.plusMonths(1));
        assertThat(proximas).isEqualTo(1);
    }

    @Test
    void despesaSemVencimentoContinuaSendoPagaNaHora() {
        HttpHeaders h = admin();
        ResponseEntity<Map> r = http.exchange("/api/despesas", HttpMethod.POST,
                new HttpEntity<>(Map.of("descricao", "Gelo", "categoria", "VARIAVEL", "valor", 80), h), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(r.getBody()).containsEntry("situacao", "PAGA");
        assertThat(r.getBody().get("vencimento")).isNotNull();
    }

    @Test
    void metaDoMes() {
        HttpHeaders h = admin();
        String mes = YearMonth.now(ZoneId.of("America/Sao_Paulo")).toString();
        ResponseEntity<Map> r = http.exchange("/api/financeiro/meta", HttpMethod.PUT,
                new HttpEntity<>(Map.of("mes", mes, "valor", 80000), h), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(((Number) r.getBody().get("meta")).doubleValue()).isEqualTo(80000.0);
        assertThat(r.getBody()).containsKeys("realizado", "previsao", "pontoEquilibrio", "diasNoMes");

        ResponseEntity<Map> invalido = http.exchange("/api/financeiro/mes?mes=12-2026", HttpMethod.GET, new HttpEntity<>(h), Map.class);
        assertThat(invalido.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void mapaDeCalorResponde() {
        HttpHeaders h = admin();
        ResponseEntity<List> r = http.exchange("/api/relatorios/mapa-calor?" + periodo(), HttpMethod.GET, new HttpEntity<>(h), List.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
