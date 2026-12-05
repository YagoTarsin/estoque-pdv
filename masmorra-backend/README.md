# masmorra-backend

API do **Masmorra PDV** (Spring Boot 3.5, Java 17, JDBC). Hexagonal por contexto em `br.com.masmorra`, no padrão do Sereno.

- **Não migra o banco.** O schema é do repositório `masmorra-schema` (Flyway). A aplicação só conecta.
- **Sem ORM.** Todo acesso a dados é JDBC (`JdbcSuporte` / `JdbcClient`).

## Rodar
1. Banco com schema e dados de exemplo: `docker compose -f docker-compose.dev.yml up -d postgres migrate`
   (ou, no `masmorra-schema`, `docker compose --profile dev up migrate-dev`). Fica em `localhost:5433`.
2. `./gradlew bootRun` (JDK 17; variáveis `DB_URL`, `DB_USER`, `DB_PASSWORD` com padrão para o banco acima).
3. Swagger: http://localhost:8085/api/swagger-ui.html · login `admin` / `masmorra`.

Stack inteira em containers (banco + schema + API + painel): `docker compose -f docker-compose.dev.yml up -d --build`
→ painel em http://localhost:8082.

**No celular:** com o celular no mesmo Wi-Fi do PC, abra `http://<IP-do-PC>:8082` — o `subir.bat` mostra esse endereço no fim. Abaixo de 700 px de largura o painel usa o layout de celular (barra inferior, carrinho estilo iFood, telas cheias).

## Testes
`./gradlew test` — ArchUnit + integração em PostgreSQL real com as migrations + seed de `../masmorra-schema` (ou `SCHEMA_DIR`).
O banco vem do Docker (Testcontainers) ou de `TEST_DB_URL` (um Postgres já no ar, que é **limpo** a cada execução).

## Contextos
`acesso` (login, usuários, perfis) · `estabelecimento` (logotipo) · `estoque` (catálogo, ficha técnica, combos, chopp/barris com troca e desperdício, receitas: drinks/porções/pré-preparo com fator de correção, produção, lotes com validade, adicionais e teórico × real; entradas, perdas, contagem, kardex) ·
`caixa` (turno, sangria/reforço, conferência) · `venda` (PDV, cancelamento com devolução) · `conta` (comandas, fechamento vira
uma venda com N pagamentos, perda) · `financeiro` (contas a pagar, meta do mês, relatórios e mapa de calor) · `impressao` (fila por terminal + agente local).

Regras que o sistema antigo não garantia: preço sempre vem do banco; cada item vendido grava o custo do momento (CMV real);
desconto sai da receita; a ficha baixa o peso bruto (líquido × fator de correção) e os adicionais escolhidos baixam os ingredientes deles; pagamento dividido = uma venda com vários pagamentos; conta fecha uma vez só; remover item de conta
devolve os insumos; sessão expira e senha é BCrypt (hash antigo aceito uma vez e convertido).

## Impressão
`agente-impressao/` — um programa Java de um arquivo que roda em cada PC com impressora térmica: busca a fila do seu terminal
(`/api/agente/trabalhos`, token gerado em Configurações → Configurar impressora), informa as impressoras do PC e
imprime na que foi escolhida no sistema. `iniciar-agente.bat` · `java Agente.java --impressoras`.
