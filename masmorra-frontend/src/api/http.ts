import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { useAuthStore } from '@/stores/auth'
import { useTerminalStore } from '@/stores/terminal'
import type { ErroResposta } from './tipos'

/** Cliente HTTP único. Em dev o Vite encaminha /api para o backend. */
export const http = axios.create({ baseURL: '/api' })

http.interceptors.request.use((config) => {
  const auth = useAuthStore()
  if (auth.accessToken) config.headers.Authorization = `Bearer ${auth.accessToken}`
  config.headers['X-Terminal'] = useTerminalStore().codigo
  return config
})

type RequisicaoComRetry = InternalAxiosRequestConfig & { _retry?: boolean }

// 401 -> tenta renovar o token UMA vez (várias requisições simultâneas compartilham a mesma renovação).
http.interceptors.response.use(
  (resposta) => resposta,
  async (erro: AxiosError) => {
    const original = erro.config as RequisicaoComRetry | undefined
    const auth = useAuthStore()
    const ehAuth = original?.url?.startsWith('/auth/')
    if (erro.response?.status === 401 && original && !original._retry && !ehAuth && auth.refreshToken) {
      original._retry = true
      if (await auth.renovar()) return http(original)
    }
    if (erro.response?.status === 401 && !ehAuth) auth.sair({ motivo: 'sessao-encerrada', notificar: false })
    return Promise.reject(erro)
  },
)

/** Mensagem amigável a partir do ErroResposta do backend. */
export function mensagemDeErro(erro: unknown): string {
  const ax = erro as AxiosError<ErroResposta>
  const dados = ax?.response?.data
  if (dados?.campos) return Object.values(dados.campos).join(' · ')
  if (dados?.mensagem) return dados.mensagem
  if (ax?.response === undefined && ax?.request) return 'Sem conexão com o servidor. Confira a rede e tente de novo.'
  return 'Não foi possível concluir a operação.'
}

/** Erros por campo (422/409) para mostrar embaixo de cada campo do formulário. */
export function camposDoErro(erro: unknown): Record<string, string> {
  return (erro as AxiosError<ErroResposta>)?.response?.data?.campos ?? {}
}

export function codigoDoErro(erro: unknown): string | undefined {
  return (erro as AxiosError<ErroResposta>)?.response?.data?.codigo
}
