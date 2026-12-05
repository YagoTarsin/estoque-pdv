import type { RouteRecordRaw } from 'vue-router'

/** Rotas dos módulos construídos (as permissões são as mesmas de config/modulos.ts). */
export const rotasModulos: RouteRecordRaw[] = [
  { path: 'vendas', name: 'vendas', component: () => import('@/modules/vendas/VendasView.vue'), meta: { titulo: 'Vendas', permissao: 'VENDAS_VER', moduloId: 'vendas' } },
  { path: 'contas', name: 'contas', component: () => import('@/modules/contas/ContasView.vue'), meta: { titulo: 'Contas', permissao: 'CONTAS_VER', moduloId: 'contas' } },
  { path: 'estoque/receitas', name: 'receitas', component: () => import('@/modules/receitas/ReceitasView.vue'), meta: { titulo: 'Drinks e porções', permissao: 'ESTOQUE_VER', moduloId: 'estoque' } },
  { path: 'estoque/chopp', name: 'chopp', component: () => import('@/modules/chopp/ChoppView.vue'), meta: { titulo: 'Chopp', permissao: 'ESTOQUE_VER', moduloId: 'estoque' } },
  { path: 'estoque', name: 'estoque', component: () => import('@/modules/estoque/EstoqueView.vue'), meta: { titulo: 'Estoque', permissao: 'ESTOQUE_VER', moduloId: 'estoque' } },
  { path: 'financeiro', name: 'financeiro', component: () => import('@/modules/financeiro/FinanceiroView.vue'), meta: { titulo: 'Financeiro', permissao: 'FINANCEIRO_VER', moduloId: 'financeiro' } },
  { path: 'configuracoes', name: 'configuracoes', component: () => import('@/modules/configuracoes/ConfiguracoesView.vue'), meta: { titulo: 'Configurações', permissao: 'CONFIG_VER', moduloId: 'configuracoes' } },
]
