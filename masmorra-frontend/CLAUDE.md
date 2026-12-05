# CLAUDE.md — masmorra-frontend

Painel do Masmorra PDV (refatoração do desktop PyQt6 do `masmorra-bar` para Vue, no padrão do painel do Sereno).
Responda e documente em português (pt-BR).

## Regras
- **`src/config/modulos.ts` é a ÚNICA fonte** do menu lateral e das rotas. Módulo novo = uma linha aqui (`pronto: true` quando
  a tela existir) + as rotas em `src/router/<modulo>.ts`. Sem permissão `*_VER` o item some do menu.
- Permissões: `usePermissao().pode('VENDAS_CRIAR')` (claim `perms` do JWT). Os códigos são os do catálogo da V1 do schema.
- **Cores só por token**: `var(--cor-...)`. As camadas de fundo/texto/destaque vêm do tema (`assets/styles/temas.css`, gerado
  a partir do `tema.py` antigo: os mesmos 15 temas); as semânticas (sucesso, perigo, pix...) estão em `tokens.css`.
  O tema é por terminal (`stores/terminal.ts`, `localStorage`) e vai em `<html data-tema>`.
- Visual do sistema antigo: títulos e botões em CAIXA ALTA e negrito, sidebar de 220px, destaque vermelho no item ativo,
  cards com raio 8px, botões com raio 4px. Prints de referência: `masmorra-bar/contexto-claude/screenshots/`.
- Erros do backend vêm como `ErroResposta`; use `mensagemDeErro()` / `camposDoErro()` (`api/http.ts`). Edição envia a `version` lida.
- Toda requisição leva `X-Terminal` (código do terminal deste PC, editável na tela de login).
- Moeda: `moeda()` de `utils/formatacao.ts` (R$ 1.234,56); número digitado: `lerNumero()`.

## Testar sem backend
Os prints de conferência simulam a API com Playwright (`page.route` só em `/api/`; cuidado: `**/api/**` também casa com
`/src/api/*.ts` do Vite e a página fica em branco).
