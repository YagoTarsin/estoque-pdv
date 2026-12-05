# Estoque PDV — Masmorra

Sistema de PDV para bar: caixa, contas (comandas), estoque com ficha técnica e chopp, finanças e ajustes.
Refatoração do `masmorra-bar` (PyQt6 + Supabase) para **Spring Boot + Vue**, usado no computador e no celular.

| Pasta | O que é |
|---|---|
| [`masmorra-schema`](masmorra-schema) | Banco PostgreSQL: migrações Flyway (`V1`…`V6`) e dados de exemplo para desenvolvimento |
| [`masmorra-backend`](masmorra-backend) | API Spring Boot 3.5 / Java 17, JDBC, hexagonal por contexto, e o agente de impressão |
| [`masmorra-frontend`](masmorra-frontend) | Painel Vue 3 + TypeScript + Vite (layout de PC e de celular) |

As três pastas precisam ficar lado a lado: o `docker-compose` do backend usa `../masmorra-schema` e `../masmorra-frontend`.

## Subir tudo (Docker)

```
cd masmorra-backend
docker compose -f docker-compose.dev.yml up -d --build
```

- Painel: http://localhost:8082 · login `admin` / `masmorra` (ou `garcom` / `garcom`)
- No celular, no mesmo Wi-Fi: `http://<IP-do-PC>:8082` (o `subir.bat` mostra o endereço)
- O Flyway aplica as migrações e os dados de exemplo a cada subida.

## Desenvolvimento

- Frontend: `cd masmorra-frontend && npm install && npm run dev` · testes `npx vitest run` · tipos `npx vue-tsc --noEmit`
- Backend: `cd masmorra-backend && ./gradlew bootRun` · testes `./gradlew test` (Docker ou `TEST_DB_URL`)
- Banco: veja [`masmorra-schema/README.md`](masmorra-schema/README.md)

Cada pasta tem o seu `README.md` e `CLAUDE.md` com as convenções.
