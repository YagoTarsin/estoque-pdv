# masmorra-schema

Dono do schema do PostgreSQL do **Masmorra PDV**. Nenhuma aplicação migra o banco ao subir: só este repositório (Flyway CLI).

- `migrations/` V1..V8 (depois que uma versão estiver em uso, **nunca edite** uma migração já aplicada: crie a próxima)
- `dev/R__dev_seed.sql` dados de exemplo, **só para desenvolvimento** (nunca em produção)
- `dev/R__dev_seed_exemplos.sql` mais categorias e produtos de exemplo; só acrescenta (não apaga nada e pula o que já existe pelo nome)
- `dev/R__dev_seed_exemplos_chopp.sql` chopp com histórico de barris trocados (rendimentos variados, um com problema), medição e um barril de IPA que já passou do volume (troca esquecida); não duplica
- `dev/R__dev_seed_exemplos_receitas.sql` ingredientes com embalagem e fator de correção, 2 pré-preparos (molho e xarope), porções em kg, adicionais (Bacon extra, Cheddar, Dose dupla, Sem gelo), uma produção, lotes (um vencido, um vencendo) e kardex com desvio na contagem; não duplica
- `dev/R__dev_seed_exemplos_contas.sql` contas em aberto de exemplo (com baixa de estoque e kardex, como o app faz); não duplica se rodar de novo
- `dev/R__dev_seed_exemplos_financas.sql` ~75 dias de histórico (caixas, vendas, perdas, contas a pagar e metas) para a tela de Finanças; não duplica

| Migração | Conteúdo |
|---|---|
| V1 | bar (tenant), usuários, perfis, catálogo de permissões, refresh tokens |
| V2 | categorias, produtos (PRODUTO/COMPOSTO/INSUMO/CHOPP), fichas técnicas, combos, barris, perdas, tipos de perda, movimentos de estoque, contagens |
| V3 | turnos de caixa e sangria/reforço, contas (comandas), vendas, itens e pagamentos |
| V4 | despesas, terminais e fila de impressão |
| V5 | logotipo e impressoras |
| V6 | contas a pagar (vencimento, pago/pendente, recorrência mensal) e meta mensal de faturamento |
| V7 | chopp com controle real: troca do barril registrada, desperdício (normal x acima do normal), reserva, medição, casco |
| V8 | drinks e porções com controle real: embalagem de compra, fator de correção (bruto x líquido), pré-preparo (PREPARO) com produção e rendimento, lotes com validade, adicionais que baixam estoque, perda "Produto vencido" |

## Rodar local

```bash
docker compose --profile dev up migrate-dev     # Postgres em localhost:5433 + schema + dados de exemplo
docker compose up migrate                       # só o schema
```

Logins do seed: `admin` / `masmorra` (Administrador) e `garcom` / `garcom` (Garçom).

## Convenções (as mesmas do Sereno)

- PK `uuid` v7 gerada pela aplicação; `bar_id` em toda raiz (multi-bar); `version` (edição concorrente = 409); `deleted_at` (exclusão lógica).
- `created_at/by`, `updated_at/by`; datas `timestamptz` (UTC); dinheiro `numeric(12,2)`; enums em `varchar` + `CHECK`.
- Um schema por contexto: `estabelecimento`, `acesso`, `catalogo`, `estoque`, `caixa`, `conta`, `venda`, `financeiro`, `impressao`.
- `legado_id`: id da linha no sistema antigo (Supabase), usado só pela migração de dados.
