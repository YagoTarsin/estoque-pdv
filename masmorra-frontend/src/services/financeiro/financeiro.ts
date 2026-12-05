import { http } from '@/api/http'

export interface Periodo { de: string; ate: string }
export type CategoriaDespesa = 'FIXO' | 'VARIAVEL' | 'SALARIO' | 'OUTRO'
export type SituacaoDespesa = 'PAGA' | 'PENDENTE' | 'VENCIDA'
export interface Despesa {
  id: string; descricao: string; categoria: CategoriaDespesa; valor: number; ocorridaEm: string; usuario: string
  vencimento: string; pagoEm: string | null; recorrente: boolean; observacao: string | null; situacao: SituacaoDespesa; version: number
}
export interface DespesaForm { descricao: string; categoria: string; valor: number; vencimento?: string; pago?: boolean; ocorridaEm?: string; recorrente?: boolean; observacao?: string | null; version?: number }
export interface ContasPagar {
  pendentes: Despesa[]; pagas: Despesa[]; vencido: number; qtdVencidas: number; venceHoje: number; proximos7: number
  pendenteTotal: number; pagoNoPeriodo: number; porCategoria: { categoria: CategoriaDespesa; valor: number }[]
}
export interface ResumoMes {
  mes: string; meta: number | null; realizado: number; percentualMeta: number | null; diasNoMes: number; diasDecorridos: number
  mediaDiaria: number; previsao: number; necessarioPorDia: number | null; custosFixos: number; margemContribuicao: number | null; pontoEquilibrio: number | null
}
export interface Calor { diaSemana: number; hora: number; vendas: number; receita: number }
export interface TurnoCaixa {
  id: string; situacao: 'ABERTO' | 'FECHADO'; abertoEm: string; fechadoEm: string | null; operador: string; vendas: number; totalVendas: number
  dinheiro: number; cartao: number; pix: number; sangrias: number; reforcos: number; esperadoDinheiro: number; declaradoDinheiro: number | null
  diferenca: number | null; observacao: string | null
}
export interface PorMetodo { metodo: string; vendas: number; valor: number }
export interface PorProduto { nome: string; categoria: string; quantidade: number; receita: number; custo: number; margem: number; participacao: number }
export interface PorCategoria { categoria: string; quantidade: number; receita: number; participacao: number }
export interface Dia { dia: string; receita: number; custos: number; lucro: number }
export interface Fechamento { receitaBruta: number; descontos: number; receitaLiquida: number; cmv: number; lucroBruto: number; perdas: number; consumoProprio: number; despesas: number; resultado: number; margemBruta: number; margemLiquida: number; ticketMedio: number; vendas: number; porMetodo: PorMetodo[]; top5: PorProduto[] }
export interface Perda { id: string; ocorridaEm: string; tipo: string; consumoProprio: boolean; produto: string | null; descricao: string; quantidade: number; unidade: string; custo: number; receitaPotencial: number; usuario: string }
export interface RelatorioPerdas { custoPerdas: number; receitaPotencial: number; ocorrencias: number; consumoProprio: number; itens: Perda[] }
export interface SemMovimento { nome: string; categoria: string; quantidade: number; unidade: string }

export const financeiroApi = {
  despesas: (p: Periodo) => http.get<Despesa[]>('/despesas', { params: p }).then((r) => r.data),
  criarDespesa: (f: DespesaForm) => http.post<Despesa>('/despesas', f).then((r) => r.data),
  editarDespesa: (id: string, f: DespesaForm) => http.put<Despesa>(`/despesas/${id}`, f).then((r) => r.data),
  pagarDespesa: (id: string, pagoEm?: string) => http.post<Despesa>(`/despesas/${id}/pagar`, pagoEm ? { pagoEm } : {}).then((r) => r.data),
  desfazerPagamento: (id: string) => http.post<Despesa>(`/despesas/${id}/desfazer-pagamento`).then((r) => r.data),
  excluirDespesa: (id: string) => http.delete(`/despesas/${id}`),
  contasPagar: (p: Periodo) => http.get<ContasPagar>('/contas-pagar', { params: p }).then((r) => r.data),
  mes: (mes: string) => http.get<ResumoMes>('/financeiro/mes', { params: { mes } }).then((r) => r.data),
  salvarMeta: (mes: string, valor: number | null) => http.put<ResumoMes>('/financeiro/meta', { mes, valor }).then((r) => r.data),
  mapaCalor: (p: Periodo) => http.get<Calor[]>('/relatorios/mapa-calor', { params: p }).then((r) => r.data),
  caixas: (p: Periodo) => http.get<TurnoCaixa[]>('/relatorios/caixas', { params: p }).then((r) => r.data),
  fechamento: (p: Periodo) => http.get<Fechamento>('/relatorios/fechamento', { params: p }).then((r) => r.data),
  dias: (p: Periodo) => http.get<Dia[]>('/relatorios/dias', { params: p }).then((r) => r.data),
  produtos: (p: Periodo, categoriaId?: string) => http.get<PorProduto[]>('/relatorios/produtos', { params: { ...p, categoriaId: categoriaId || undefined } }).then((r) => r.data),
  categorias: (p: Periodo) => http.get<PorCategoria[]>('/relatorios/categorias', { params: p }).then((r) => r.data),
  perdas: (p: Periodo) => http.get<RelatorioPerdas>('/relatorios/perdas', { params: p }).then((r) => r.data),
  semMovimento: (p: Periodo) => http.get<SemMovimento[]>('/relatorios/sem-movimento', { params: p }).then((r) => r.data),
}

export const NOMES_DESPESA: Record<string, string> = { FIXO: 'Fixa', VARIAVEL: 'Variável', SALARIO: 'Salários', OUTRO: 'Outra' }

/** Período rápido: hoje / últimos N dias (início do dia local até agora+1 min). */
export function periodoDias(dias: number): Periodo {
  const inicio = new Date()
  inicio.setHours(0, 0, 0, 0)
  inicio.setDate(inicio.getDate() - (dias - 1))
  return { de: inicio.toISOString(), ate: new Date(Date.now() + 60_000).toISOString() }
}
