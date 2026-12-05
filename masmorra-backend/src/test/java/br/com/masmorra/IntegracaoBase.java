package br.com.masmorra;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Base dos testes de integração: PostgreSQL 16 real com o schema aplicado do zero pelas migrations do repositório
 * {@code masmorra-schema} (o app não migra o banco; pasta em {@code SCHEMA_DIR}, padrão {@code ../masmorra-schema}).
 * <p>
 * Banco: {@code TEST_DB_URL} (+ {@code TEST_DB_USER}/{@code TEST_DB_PASSWORD}) aponta para um Postgres já no ar, que é
 * LIMPO e migrado a cada execução; sem ela, sobe um container (Testcontainers, precisa de Docker). Sem nenhum dos dois,
 * os testes de integração falham com a explicação.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class IntegracaoBase {

    private static final String URL;
    private static final String USUARIO;
    private static final String SENHA;

    static {
        String externo = System.getenv("TEST_DB_URL");
        if (externo != null && !externo.isBlank()) {
            URL = externo;
            USUARIO = System.getenv().getOrDefault("TEST_DB_USER", "postgres");
            SENHA = System.getenv().getOrDefault("TEST_DB_PASSWORD", "postgres");
        } else if (DockerClientFactory.instance().isDockerAvailable()) {
            // um único PostgreSQL para a JVM inteira (o Spring guarda o contexto em cache entre as classes)
            PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine").withCommand("postgres", "-c", "max_connections=300");
            pg.start();
            URL = pg.getJdbcUrl();
            USUARIO = pg.getUsername();
            SENHA = pg.getPassword();
        } else {
            throw new IllegalStateException("Sem banco para os testes: ligue o Docker ou defina TEST_DB_URL.");
        }
        migrar();
    }

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", () -> URL);
        registro.add("spring.datasource.username", () -> USUARIO);
        registro.add("spring.datasource.password", () -> SENHA);
    }

    /** Bar de exemplo do seed de dev (os testes usam o cardápio e os usuários dele). */
    protected static final UUID BAR_SEED = UUID.fromString("01000000-0000-7000-8000-000000000001");

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void limparBloqueios() {
        jdbc.update("update acesso.usuario set tentativas_falhas = 0, bloqueado_ate = null");
    }

    private static void migrar() {
        Path raiz = Path.of(System.getenv().getOrDefault("SCHEMA_DIR", "../masmorra-schema")).toAbsolutePath().normalize();
        Path migracoes = raiz.resolve("migrations");
        if (!Files.isDirectory(migracoes)) {
            throw new IllegalStateException("Migrations não encontradas em " + migracoes + ". Clone masmorra-schema ao lado ou defina SCHEMA_DIR.");
        }
        Flyway flyway = Flyway.configure().dataSource(URL, USUARIO, SENHA).cleanDisabled(false)
                .locations("filesystem:" + migracoes, "filesystem:" + raiz.resolve("dev")).load();
        flyway.clean();
        flyway.migrate();
    }
}
