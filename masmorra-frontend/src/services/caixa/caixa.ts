import { http } from '@/api/http'

export interface Conferencia { esperado: number; declarado: number | null; diferenca: number | null }
export interface Turno { id: string; situacao: 'ABERTO' | 'FECHADO'; abertoEm: string; trocoInicial: number; operador: string; abertoPor: string; fechadoEm: string | null; fechadoPor: string | null; declaradoDinheiro: number | null; declaradoCartao: number | null; declaradoPix: number | null; observacao: string | null; version: number }
export interface ResumoCaixa { trocoInicial: number; vendasDinheiro: number; vendasCartao: number; vendasCredito: number; vendasDebito: number; vendasPix: number; totalVendas: number; quantidadeVendas: number; descontos: number; sangrias: number; reforcos: number; dinheiro: Conferencia; cartao: Conferencia; pix: Conferencia }
export interface MovimentoCaixa { id: string; tipo: 'SANGRIA' | 'REFORCO'; valor: number; motivo: string | null; registradoEm: string; usuario: string }
export interface CaixaDetalhe { turno: Turno; resumo: ResumoCaixa; movimentos: MovimentoCaixa[] }

export const caixaApi = {
  atual: () => http.get<CaixaDetalhe | ''>('/caixa/atual').then((r) => (r.status === 204 || !r.data ? null : (r.data as CaixaDetalhe))),
  historico: () => http.get<CaixaDetalhe[]>('/caixa/historico').then((r) => r.data),
  detalhe: (id: string) => http.get<CaixaDetalhe>(`/caixa/${id}`).then((r) => r.data),
  abrir: (trocoInicial: number, operador?: string) => http.post<CaixaDetalhe>('/caixa/abrir', { trocoInicial, operador }).then((r) => r.data),
  movimentar: (id: string, tipo: 'SANGRIA' | 'REFORCO', valor: number, motivo?: string) => http.post<CaixaDetalhe>(`/caixa/${id}/movimentos`, { tipo, valor, motivo }).then((r) => r.data),
  fechar: (id: string, f: { declaradoDinheiro: number; declaradoCartao: number; declaradoPix: number; observacao?: string }) => http.post<CaixaDetalhe>(`/caixa/${id}/fechar`, f).then((r) => r.data),
}
