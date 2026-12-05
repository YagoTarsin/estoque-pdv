import { http } from '@/api/http'

export interface Marca { nome: string; nomeSistema: string; logoKey: string | null }

export const marcaApi = {
  /** Pública: a tela de login usa antes de entrar. */
  buscar: () => http.get<Marca>('/marca').then((r) => r.data),
  trocarLogo: (chave: string | null) => http.put<Marca>('/marca/logo', { chave }).then((r) => r.data),
}
