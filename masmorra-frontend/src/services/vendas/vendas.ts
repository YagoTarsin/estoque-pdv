import { http } from '@/api/http'

export type Metodo = 'DINHEIRO' | 'CARTAO' | 'PIX'
export type TipoCartao = 'CREDITO' | 'DEBITO'

export interface CategoriaPdv { id: string; nome: string }
export interface AdicionalPdv { id: string; nome: string; precoVenda: number }
/** {@code restam}: quantas ainda saem com o estoque; {@code adicionais}: opções do item; {@code escolhidos}: as marcadas (no pedido). */
export interface ItemCatalogo {
  tipo: 'PRODUTO' | 'COMBO'; id: string; nome: string; categoriaId: string | null; precoVenda: number; fotoKey: string | null; centroCusto: string
  disponivel: boolean; motivo: string | null; restam?: number | null; adicionais?: AdicionalPdv[]; escolhidos?: AdicionalPdv[]
}
export interface Catalogo { categorias: CategoriaPdv[]; itens: ItemCatalogo[] }
export interface PagamentoEntrada { metodo: Metodo; tipoCartao?: TipoCartao | null; valor: number; valorRecebido?: number | null }
export interface ItemPedido { tipo: 'PRODUTO' | 'COMBO'; produtoId?: string | null; comboId?: string | null; quantidade: number; adicionais?: string[] }
export interface VendaDetalhe {
  id: string; numero: number; origem: string; realizadaEm: string; subtotal: number; desconto: number; total: number; situacao: 'CONCLUIDA' | 'CANCELADA'
  usuario: string; terminal: string | null; motivoCancelamento: string | null; troco?: number | null
  itens: { tipo: string; nome: string; quantidade: number; precoUnitario: number; subtotal: number }[]
  pagamentos: { metodo: Metodo; tipoCartao: TipoCartao | null; valor: number; valorRecebido: number | null; troco: number | null }[]
}
export interface VendaResumo { id: string; numero: number; realizadaEm: string; origem: string; total: number; desconto: number; metodos: string | null; itens: string | null; situacao: 'CONCLUIDA' | 'CANCELADA'; usuario: string }

/** Troco da venda: o total que vem da API ou, se não vier, a soma dos trocos dos pagamentos em dinheiro. */
export function trocoDaVenda(v: Pick<VendaDetalhe, 'troco' | 'pagamentos'>): number {
  if (typeof v.troco === 'number') return v.troco
  return Math.round(v.pagamentos.reduce((s, p) => s + (p.troco ?? 0), 0) * 100) / 100
}

export const vendasApi = {
  catalogo: () => http.get<Catalogo>('/pdv/catalogo').then((r) => r.data),
  registrar: (itens: ItemPedido[], desconto: number, pagamentos: PagamentoEntrada[]) => http.post<VendaDetalhe>('/vendas', { itens, desconto, pagamentos }).then((r) => r.data),
  ultimas: (limite = 30) => http.get<VendaResumo[]>('/vendas/ultimas', { params: { limite } }).then((r) => r.data),
  doTurno: (turnoId: string) => http.get<VendaResumo[]>(`/vendas/turno/${turnoId}`).then((r) => r.data),
  detalhe: (id: string) => http.get<VendaDetalhe>(`/vendas/${id}`).then((r) => r.data),
  cancelar: (id: string, motivo?: string) => http.post<VendaDetalhe>(`/vendas/${id}/cancelar`, { motivo }).then((r) => r.data),
}

/** Chave do item do catálogo (produto e combo podem ter o mesmo id). */
export const chaveBase = (i: Pick<ItemCatalogo, 'tipo' | 'id'>) => `${i.tipo}:${i.id}`

/** Chave da linha do pedido: o mesmo item com adicionais diferentes vira outra linha. */
export const chaveItem = (i: Pick<ItemCatalogo, 'tipo' | 'id' | 'escolhidos'>) =>
  chaveBase(i) + (i.escolhidos?.length ? `|${i.escolhidos.map((a) => a.id).sort().join(',')}` : '')

/** O item com os adicionais marcados: nome "Batata (+ Bacon extra)" e preço somado, como o backend grava. */
export function comAdicionais(i: ItemCatalogo, escolhidos: AdicionalPdv[]): ItemCatalogo {
  if (!escolhidos.length) return i
  const ordem = new Map((i.adicionais ?? []).map((a, n) => [a.id, n]))
  const lista = [...escolhidos].sort((a, b) => (ordem.get(a.id) ?? 0) - (ordem.get(b.id) ?? 0))
  return {
    ...i,
    escolhidos: lista,
    nome: `${i.nome} (${lista.map((a) => `+ ${a.nome}`).join(', ')})`,
    precoVenda: Math.round((i.precoVenda + lista.reduce((s, a) => s + a.precoVenda, 0)) * 100) / 100,
  }
}

/** "Batata (+ Bacon, + Cheddar)" → base e adicionais, para mostrar os adicionais numa linha à parte. */
export function partesNome(nome: string): { base: string; extras: string } {
  const m = /^(.*) \((\+ .*)\)$/.exec(nome)
  return m ? { base: m[1], extras: m[2] } : { base: nome, extras: '' }
}

/** Linha do pedido para a API. */
export function paraPedido(i: ItemCatalogo, quantidade: number): ItemPedido {
  return {
    tipo: i.tipo,
    produtoId: i.tipo === 'PRODUTO' ? i.id : null,
    comboId: i.tipo === 'COMBO' ? i.id : null,
    quantidade,
    adicionais: i.escolhidos?.length ? i.escolhidos.map((a) => a.id) : undefined,
  }
}

/** Quantidade no cartão do catálogo: soma as linhas do mesmo item (com e sem adicionais). */
export function quantidadesPorItem(pedido: Map<string, { item: ItemCatalogo; quantidade: number }>): Record<string, number> {
  const q: Record<string, number> = {}
  for (const { item, quantidade } of pedido.values()) q[chaveBase(item)] = (q[chaveBase(item)] ?? 0) + quantidade
  return q
}

/** O "−" do cartão tira da última linha daquele item. */
export function ultimaLinha(pedido: Map<string, { item: ItemCatalogo }>, base: string): string | undefined {
  return [...pedido.entries()].reverse().find(([, v]) => chaveBase(v.item) === base)?.[0]
}

export const NOMES_METODO: Record<string, string> = { DINHEIRO: 'Dinheiro', CARTAO: 'Cartão', PIX: 'Pix' }
