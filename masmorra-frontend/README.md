# masmorra-frontend

Painel do **Masmorra PDV** (Vue 3 + TypeScript + Vite + Pinia + Vue Router). Consome a API do `masmorra-backend` em `/api`.
Mesmo app para o caixa (PC) e para o garçom (celular, layout responsivo).

- `npm ci` · `npm run dev` (http://localhost:5173, proxy de `/api` para `VITE_BACKEND_URL`, padrão `http://localhost:8085`)
- `npm run typecheck` · `npm run test` (Vitest) · `npm run build`
- O dev server escuta na rede (`host: true`): o celular do garçom abre `http://<IP-do-PC>:5173`.

## Imagem
`docker build -t masmorra-frontend .` — nginx servindo o `dist`; o destino da API vem de `BACKEND_URL` (padrão `http://backend:8080`).

## Módulos
| Rota | Tela |
|---|---|
| `/painel/vendas` | PDV de balcão: abas de categoria, cards com ESGOTADO / SEM CHOPP / SEM INSUMO, carrinho, F2 busca, F5/F6/F7 pagamento, dividir pagamento, últimas vendas (cancelar devolve estoque) |
| `/painel/contas` | Contas em aberto (cartões), detalhe com extrato, pedido com itens pendentes, fechar (pagamento) ou fechar como perda. No celular vira tela única (extrato ↔ catálogo) para o garçom |
| `/painel/estoque` | Tabela/cards, filtros, abaixo do mínimo, cadastro com foto e ficha técnica, entrada (custo médio), perda, kardex, contagem, CSV |
| `/painel/estoque/chopp` | Chopp: torneiras com nível do barril, troca registrada (desperdício por barril), barris na fila, medição, histórico |
| `/painel/estoque/receitas` | Drinks, porções e pré-preparos: o que vai em cada um em kg/L (líquido e o que sai do estoque pelo fator), quantos dá para fazer, custo e margem, adicionais, produção de pré-preparo, ingredientes (embalagem, lotes, vencidos) e teórico × real |
| `/painel/financeiro` | Período (hoje / 7 / 30 / de-até) e abas Fechamento (DRE), Resumo (gráfico por dia), Comercial, Vendas por produto, Perdas, Sem movimento, Vendas da noite, Despesas |
| `/painel/configuracoes` | Igual ao app desktop: PERSONALIZAR (logotipo, aparência: tema e nome) e MANUTENÇÃO DE PARÂMETROS (categorias, combos, chopp, drinks, porções (abrem as telas acima), usuários, tipos de perda, cozinha, impressora), cada botão abrindo sua janela |
| `/painel/usuarios` | Usuários e perfis com permissões |

O caixa (abrir, sangria/reforço, conferência no fechamento, histórico) fica na barra lateral, em todas as telas.
