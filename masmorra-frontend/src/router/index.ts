import { useTerminalStore } from '@/stores/terminal'
import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { modulos } from '@/config/modulos'
import { useAuthStore } from '@/stores/auth'
import { rotasAcesso } from './acesso'
import { rotasModulos } from './modulos'

declare module 'vue-router' {
  interface RouteMeta {
    publica?: boolean
    titulo?: string
    /** permissão exigida (códigos do catálogo da V1) */
    permissao?: string
    moduloId?: string
  }
}

/** Módulos ainda não construídos apontam para a tela "em construção" (gerados de config/modulos.ts). */
const rotasEmConstrucao: RouteRecordRaw[] = modulos
  .filter((m) => !m.pronto)
  .map((m) => ({
    path: m.rota.replace('/painel/', ''),
    name: m.id,
    component: () => import('@/views/ModuloEmConstrucao.vue'),
    meta: { titulo: m.nome, permissao: m.permissao, moduloId: m.id },
  }))

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/painel' },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { publica: true, titulo: 'Entrar' },
    },
    {
      path: '/painel',
      component: () => import('@/layouts/PainelLayout.vue'),
      children: [
        { path: '', name: 'inicio', component: () => import('@/views/InicioView.vue'), meta: { titulo: 'Início' } },
        ...rotasEmConstrucao,
        ...rotasAcesso,
        ...rotasModulos,
        { path: 'sem-permissao', name: 'sem-permissao', component: () => import('@/views/SemPermissaoView.vue'), meta: { titulo: 'Sem permissão' } },
      ],
    },
    { path: '/:resto(.*)*', redirect: '/painel' },
  ],
})

router.beforeEach(async (to) => {
  const auth = useAuthStore()
  if (to.name === 'login' && auth.autenticado) return '/painel'
  if (to.meta.publica) return true

  // recarregou a página: o access token (em memória) sumiu, mas o refresh token ainda vale
  if (!auth.autenticado && auth.refreshToken) await auth.renovar()
  if (!auth.autenticado) return { name: 'login', query: { redirect: to.fullPath } }

  // /painel leva ao primeiro módulo permitido (o caixa abre direto em Vendas)
  if (to.name === 'inicio') {
    const primeiro = modulos.find((m) => auth.tem(m.permissao))
    return primeiro ? primeiro.rota : true
  }
  if (!auth.tem(to.meta.permissao)) return { name: 'sem-permissao' }
  return true
})

router.afterEach((to) => {
  const titulo = [...to.matched].reverse().find((r) => r.meta.titulo)?.meta.titulo
  const terminal = useTerminalStore()
  const janela = `Sistema ${terminal.nome} - ${terminal.codigo}`
  document.title = titulo ? `${titulo} · ${janela}` : janela
})

export default router
