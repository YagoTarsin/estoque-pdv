import axios from 'axios'
import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type { Tokens } from '@/api/tipos'
import { authApi } from '@/services/auth/auth'
import { lerToken, type SessaoToken } from '@/utils/jwt'
import { useTerminalStore } from './terminal'

const CHAVE_REFRESH = 'masmorra.refreshToken'

/**
 * Sessão do operador.
 *   POST /api/auth/login   { login, senha }  -> { accessToken, refreshToken }
 *   POST /api/auth/refresh { refreshToken }  -> { accessToken, refreshToken }  (rotação: o antigo deixa de valer)
 *   POST /api/auth/logout  { refreshToken }  -> 204
 * O access token (15 min) fica só em memória e carrega as permissões; o refresh fica no localStorage do terminal
 * (o caixa do bar fica logado a noite toda; "Trocar operador" encerra a sessão).
 */
export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<string | null>(null)
  const refreshToken = ref<string | null>(localStorage.getItem(CHAVE_REFRESH))
  const sessao = ref<SessaoToken | null>(null)
  let renovacaoEmAndamento: Promise<boolean> | null = null

  const autenticado = computed(() => accessToken.value !== null)
  const permissoes = computed(() => new Set(sessao.value?.permissoes ?? []))
  const usuarioId = computed(() => sessao.value?.usuarioId ?? null)
  const nome = computed(() => sessao.value?.nome ?? '')
  const perfil = computed(() => sessao.value?.perfil ?? '')
  const bar = computed(() => sessao.value?.bar ?? 'Masmorra')

  function tem(permissao?: string): boolean {
    return !permissao || permissoes.value.has(permissao)
  }

  function guardar(tokens: Tokens) {
    accessToken.value = tokens.accessToken
    refreshToken.value = tokens.refreshToken
    sessao.value = lerToken(tokens.accessToken)
    localStorage.setItem(CHAVE_REFRESH, tokens.refreshToken)
  }

  async function entrar(login: string, senha: string) {
    guardar(await authApi.entrar(login, senha, useTerminalStore().codigo))
  }

  /** Troca o refresh token por um novo par. Retorna false se a sessão não pôde ser renovada. */
  function renovar(): Promise<boolean> {
    if (!refreshToken.value) return Promise.resolve(false)
    renovacaoEmAndamento ??= authApi
      .renovar(refreshToken.value, useTerminalStore().codigo)
      .then((tokens) => {
        guardar(tokens)
        return true
      })
      .catch((erro) => {
        const status = axios.isAxiosError(erro) ? erro.response?.status : undefined
        // sem resposta (rede caiu) a sessão continua; só 401/403 significa sessão encerrada ou usuário inativado
        if (status === 401 || status === 403) sair({ motivo: 'sessao-encerrada', notificar: false })
        return false
      })
      .finally(() => {
        renovacaoEmAndamento = null
      })
    return renovacaoEmAndamento
  }

  function sair(opcoes: { motivo?: string; notificar?: boolean } = {}) {
    const refresh = refreshToken.value
    if (refresh && opcoes.notificar !== false) void authApi.sair(refresh).catch(() => undefined)
    accessToken.value = null
    refreshToken.value = null
    sessao.value = null
    localStorage.removeItem(CHAVE_REFRESH)
    import('@/router').then(({ default: router }) => router.push({ name: 'login', query: opcoes.motivo ? { motivo: opcoes.motivo } : {} }))
  }

  return { accessToken, refreshToken, sessao, autenticado, permissoes, usuarioId, nome, perfil, bar, tem, entrar, renovar, sair }
})
