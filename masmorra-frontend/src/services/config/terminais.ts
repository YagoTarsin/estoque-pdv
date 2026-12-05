import { http } from '@/api/http'

export interface Terminal {
  id: string; codigo: string; nome: string
  imprimePrincipal: boolean; impressoraPrincipal: string | null; imprimeCozinha: boolean; impressoraCozinha: string | null
  imprimeComprovante: boolean; imprimeFicha: boolean; temToken: boolean; vistoEm: string | null
  impressorasDisponiveis: string[]; impressorasVistasEm: string | null; version: number
}
export interface ConfigImpressora { imprimePrincipal: boolean; impressoraPrincipal: string | null; imprimeCozinha: boolean; impressoraCozinha: string | null }

export const terminaisApi = {
  listar: () => http.get<Terminal[]>('/terminais').then((r) => r.data),
  /** Terminal deste computador; null se o código ainda não foi cadastrado. */
  porCodigo: (codigo: string) => http.get<Terminal | ''>(`/terminais/codigo/${encodeURIComponent(codigo)}`).then((r) => r.data || null),
  configurarImpressoras: (codigo: string, f: ConfigImpressora) => http.put<Terminal>(`/terminais/codigo/${encodeURIComponent(codigo)}/impressoras`, f).then((r) => r.data),
  gerarToken: (id: string) => http.post<{ token: string }>(`/terminais/${id}/token`).then((r) => r.data.token),
  teste: (id: string) => http.post(`/terminais/${id}/teste`),
}
