package br.com.masmorra.acesso;

import br.com.masmorra.IntegracaoBase;
import br.com.masmorra.acesso.domain.model.SenhaLegada;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Contrato HTTP do login e do cadastro de usuários, com JWT real, contra o seed de dev. */
class AcessoHttpTest extends IntegracaoBase {

    @Autowired
    TestRestTemplate http;

    @SuppressWarnings("unchecked")
    Map<String, Object> login(String login, String senha) {
        ResponseEntity<Map> r = http.postForEntity("/api/auth/login", Map.of("login", login, "senha", senha), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        return r.getBody();
    }

    HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }

    @Test
    void loginDevolveTokensERefreshRotaciona() {
        Map<String, Object> t = login("admin", "masmorra");
        assertThat(t).containsKeys("accessToken", "refreshToken");

        ResponseEntity<Map> r1 = http.postForEntity("/api/auth/refresh", Map.of("refreshToken", t.get("refreshToken")), Map.class);
        assertThat(r1.getStatusCode()).isEqualTo(HttpStatus.OK);
        // o refresh antigo não vale mais, e reapresentá-lo derruba a família inteira
        ResponseEntity<Map> r2 = http.postForEntity("/api/auth/refresh", Map.of("refreshToken", t.get("refreshToken")), Map.class);
        assertThat(r2.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        ResponseEntity<Map> r3 = http.postForEntity("/api/auth/refresh", Map.of("refreshToken", r1.getBody().get("refreshToken")), Map.class);
        assertThat(r3.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void senhaErradaCincoVezesBloqueia() {
        for (int i = 0; i < 4; i++) {
            ResponseEntity<Map> r = http.postForEntity("/api/auth/login", Map.of("login", "garcom", "senha", "x"), Map.class);
            assertThat(r.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(r.getBody()).containsEntry("codigo", "CREDENCIAIS_INVALIDAS");
        }
        ResponseEntity<Map> r = http.postForEntity("/api/auth/login", Map.of("login", "garcom", "senha", "x"), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        // nem a senha certa entra durante o bloqueio
        r = http.postForEntity("/api/auth/login", Map.of("login", "garcom", "senha", "garcom"), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void senhaDoSistemaAntigoEntraUmaVezEViraBcrypt() {
        String hashLegado = SenhaLegada.PREFIXO + "abc123$" + sha256("abc123" + "segredo");
        jdbc.update("update acesso.usuario set senha_hash = ? where login = 'garcom'", hashLegado);
        login("garcom", "segredo");
        String novo = jdbc.queryForObject("select senha_hash from acesso.usuario where login = 'garcom'", String.class);
        assertThat(novo).startsWith("$2");
        login("garcom", "segredo");
        jdbc.update("update acesso.usuario set senha_hash = '$2a$10$I82bnRBK0s/h5RssJjg59uwuQlbGzg/aKOGGCJsS/q.kIELQJ/FV2' where login = 'garcom'");
    }

    @Test
    void garcomNaoVeUsuariosEAdminVe() {
        String garcom = (String) login("garcom", "garcom").get("accessToken");
        ResponseEntity<Map> negado = http.exchange("/api/usuarios", HttpMethod.GET, new HttpEntity<>(bearer(garcom)), Map.class);
        assertThat(negado.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        String admin = (String) login("admin", "masmorra").get("accessToken");
        ResponseEntity<List> ok = http.exchange("/api/usuarios", HttpMethod.GET, new HttpEntity<>(bearer(admin)), List.class);
        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(ok.getBody()).hasSize(2);
    }

    @Test
    void naoDaParaRemoverOUltimoAdministrador() {
        String admin = (String) login("admin", "masmorra").get("accessToken");
        String id = jdbc.queryForObject("select id::text from acesso.usuario where login = 'admin'", String.class);
        ResponseEntity<Map> r = http.exchange("/api/usuarios/" + id, HttpMethod.DELETE, new HttpEntity<>(bearer(admin)), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void cadastraUsuarioComLoginUnico() {
        String admin = (String) login("admin", "masmorra").get("accessToken");
        String perfil = jdbc.queryForObject("select id::text from acesso.perfil where nome = 'Garçom'", String.class);
        Map<String, Object> corpo = Map.of("nome", "Bia", "login", "Bia.Caixa", "senha", "1234", "perfilId", perfil);
        ResponseEntity<Map> r = http.exchange("/api/usuarios", HttpMethod.POST, new HttpEntity<>(corpo, bearer(admin)), Map.class);
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(r.getBody()).containsEntry("login", "bia.caixa").doesNotContainKey("senha");
        ResponseEntity<Map> dup = http.exchange("/api/usuarios", HttpMethod.POST, new HttpEntity<>(corpo, bearer(admin)), Map.class);
        assertThat(dup.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        jdbc.update("delete from acesso.usuario where login = 'bia.caixa'");
    }

    private static String sha256(String s) {
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
