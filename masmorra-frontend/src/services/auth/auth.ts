import axios from 'axios'
import type { Tokens } from '@/api/tipos'

/** Chamadas de autenticação com axios "puro" (fora do interceptor de renovação). */
export const authApi = {
  entrar: (login: string, senha: string, terminal: string) =>
    axios.post<Tokens>('/api/auth/login', { login, senha }, { headers: { 'X-Terminal': terminal } }).then((r) => r.data),
  renovar: (refreshToken: string, terminal: string) =>
    axios.post<Tokens>('/api/auth/refresh', { refreshToken }, { headers: { 'X-Terminal': terminal } }).then((r) => r.data),
  sair: (refreshToken: string) => axios.post('/api/auth/logout', { refreshToken }),
}
