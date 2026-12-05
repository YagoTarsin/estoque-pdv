import { http } from '@/api/http'

/** Drinks, porções e pré-preparos com controle real dos ingredientes (quantidades em g, ml ou un). */
export type Grupo = 'DRINK' | 'PORCAO' | 'PREPARO'
export type UnidadeBase = 'G' | 'ML' | 'UN'

export interface ItemReceita {
  insumoId: string; nome: string; tipo: string; unidade: UnidadeBase; quantidade: number; fator: number; bruta: number
  custoUnitario: number; custo: number; saldo: number; daPara: number | null
}
export interface AdicionalResumo { id: string; nome: string; precoVenda: number }
export interface Producao {
  id: string; receitas: number; previsto: number; produzido: number; rendimento: number | null; custoTotal: number; custoUnidade: number
  validade: string | null; observacao: string | null; usuario: string | null; produzidoEm: string
}
export interface Receita {
  id: string; tipo: 'COMPOSTO' | 'PREPARO'; grupo: Grupo; nome: string; categoriaId: string | null; categoriaNome: string | null; precoVenda: number
  custo: number; custoUnidade: number | null; margem: number | null; centroCusto: string; fotoKey: string | null; unidade: UnidadeBase
  rendimento: number | null; validadeDias: number | null; saldo: number | null; estoqueMinimo: number | null; podeFazer: number | null
  limitante: string | null; itens: ItemReceita[]; adicionais: AdicionalResumo[]; producoes: Producao[]; version: number
}
export interface ItemReceitaForm { insumoId: string; quantidade: number; fator: number | null }
export interface ReceitaForm {
  grupo: Grupo; nome: string; categoriaId: string | null; precoVenda: number | null; fotoKey: string | null; unidade: UnidadeBase | null
  rendimento: number | null; validadeDias: number | null; estoqueMinimo: number | null; itens: ItemReceitaForm[]; adicionais: string[]; version?: number
}
export interface Adicional { id: string; nome: string; precoVenda: number; custo: number; itens: ItemReceita[]; produtoIds: string[]; version: number }
export interface AdicionalForm { nome: string; precoVenda: number; itens: ItemReceitaForm[]; produtoIds: string[]; version?: number }
export interface Lote { id: string; validade: string; quantidade: number; restante: number; dias: number; origem: 'ENTRADA' | 'PRODUCAO'; entrouEm: string }
export interface Ingrediente {
  id: string; nome: string; tipo: 'INSUMO' | 'PRODUTO' | 'PREPARO'; unidade: UnidadeBase; categoriaNome: string | null; saldo: number
  estoqueMinimo: number; custoUnitario: number; embalagemNome: string | null; embalagemQtd: number | null; fatorCorrecao: number | null
  validadeDias: number | null; usadoEm: number; lotes: Lote[]; baixo: boolean; version: number
}
export interface Consumo {
  produtoId: string; nome: string; tipo: string; unidade: UnidadeBase; custoUnitario: number; entradas: number; produzido: number; vendas: number
  usoPreparo: number; perdas: number; desvio: number; desvioPct: number | null; custoDesvio: number; custoPerdas: number; saldo: number
}
export interface RelatorioConsumo { itens: Consumo[]; custoDesvio: number; custoPerdas: number; custoTeorico: number }

export const receitasApi = {
  listar: (grupo?: Grupo) => http.get<Receita[]>('/receitas', { params: { grupo } }).then((r) => r.data),
  buscar: (id: string) => http.get<Receita>(`/receitas/${id}`).then((r) => r.data),
  salvar: (f: ReceitaForm, id?: string) => (id ? http.put<Receita>(`/receitas/${id}`, f) : http.post<Receita>('/receitas', f)).then((r) => r.data),
  excluir: (id: string) => http.delete(`/receitas/${id}`),
  produzir: (id: string, f: { receitas: number; produzido: number | null; observacao: string | null }) => http.post<Receita>(`/receitas/${id}/producoes`, f).then((r) => r.data),
  adicionais: () => http.get<Adicional[]>('/adicionais').then((r) => r.data),
  salvarAdicional: (f: AdicionalForm, id?: string) => (id ? http.put<Adicional>(`/adicionais/${id}`, f) : http.post<Adicional>('/adicionais', f)).then((r) => r.data),
  excluirAdicional: (id: string) => http.delete(`/adicionais/${id}`),
  ingredientes: () => http.get<Ingrediente[]>('/ingredientes').then((r) => r.data),
  compra: (id: string, f: { embalagemNome: string | null; embalagemQtd: number | null; fatorCorrecao: number | null; validadeDias: number | null }) =>
    http.put<Ingrediente>(`/ingredientes/${id}/compra`, f).then((r) => r.data),
  entrada: (id: string, f: { embalagens?: number | null; custoEmbalagem?: number | null; quantidade?: number | null; custoUnitario?: number | null; validade?: string | null }) =>
    http.post<Ingrediente>(`/ingredientes/${id}/entradas`, f).then((r) => r.data),
  descartarLote: (id: string) => http.post<Ingrediente>(`/lotes/${id}/descartar`).then((r) => r.data),
  consumo: (de: string, ate: string) => http.get<RelatorioConsumo>('/relatorios/consumo', { params: { de, ate } }).then((r) => r.data),
}

const N3 = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 3 })
const N1 = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 1 })

/** Unidade em que a tela mostra e recebe: kg para g, L para ml, un para un. */
export const UNIDADE_TELA: Record<UnidadeBase, string> = { G: 'kg', ML: 'L', UN: 'un' }
export const fatorTela = (u: UnidadeBase) => (u === 'UN' ? 1 : 1000)

/** 472 g → "0,472 kg"; 60 ml → "0,06 L"; 2 un → "2 un". */
export function qtd(valor: number | null | undefined, u: UnidadeBase): string {
  return `${N3.format((valor ?? 0) / fatorTela(u))} ${UNIDADE_TELA[u]}`
}

/** Valor para o campo, na unidade da tela ("0,4"). */
export function paraTela(valor: number | null | undefined, u: UnidadeBase): string {
  return valor === null || valor === undefined ? '' : N3.format(valor / fatorTela(u)).replace(/\./g, '')
}

export function pct(v: number | null | undefined): string {
  return v === null || v === undefined ? '—' : `${N1.format(v)}%`
}

export const NOMES_GRUPO: Record<Grupo, string> = { DRINK: 'Drink', PORCAO: 'Porção', PREPARO: 'Pré-preparo' }
