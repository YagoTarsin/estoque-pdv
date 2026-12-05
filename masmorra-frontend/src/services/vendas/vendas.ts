import { http } from '@/api/http'

export type Metodo = 'DINHEIRO' | 'CARTAO' | 'PIX'
export type TipoCartao = 'CREDITO' | 'DEBITO'

export interface CategoriaPdv { id: string; nome: string }
export interface ItemCatalogo { tipo: 'PRODUTO' | 'COMBO'; id: string; nome: string; categoriaId: string | null; precoVenda: number; fotoKey: string | null; centroCusto: string; disponivel: boolean; motivo: string | null }
export interface Catalogo { categorias: CategoriaPdv[]; itens: ItemCatalogo[] }
export interface PagamentoEntrada { metodo: Metodo; tipoCartao?: TipoCartao | null; valor: number; valorRecebido?: number | null }
export interface ItemPedido { tipo: 'PRODUTO' | 'COMBO'; produtoId?: string | null; comboId?: string | null; quantidade: number }
export interface VendaDetalhe {
  id: string; numero: number; origem: string; realizadaEm: string; subtotal: number; desconto: number; total: number; situacao: 'CONCLUIDA' | 'CANCELADA'
  usuario: string; terminal: string | null; motivoCancelamento: string | null; troco: number
  itens: { tipo: string; nome: string; quantidade: number; precoUnitario: number; subtotal: number }[]
  pagamentos: { metodo: Metodo; tipoCartao: TipoCartao | null; valor: number; valorRecebido: number | null; troco: number | null }[]
}
export interface VendaResumo { id: string; numero: number; realizadaEm: string; origem: string; total: number; desconto: number; metodos: string | null; itens: string | null; situacao: 'CONCLUIDA' | 'CANCELADA'; usuario: string }

export const vendasApi = {
  catalogo: () => http.get<Catalogo>('/pdv/catalogo').then((r) => r.data),
  registrar: (itens: ItemPedido[], desconto: number, pagamentos: PagamentoEntrada[]) => http.post<VendaDetalhe>('/vendas', { itens, desconto, pagamentos }).then((r) => r.data),
  ultimas: (limite = 30) => http.get<VendaResumo[]>('/vendas/ultimas', { params: { limite } }).then((r) => r.data),
  doTurno: (turnoId: string) => http.get<VendaResumo[]>(`/vendas/turno/${turnoId}`).then((r) => r.data),
  detalhe: (id: string) => http.get<VendaDetalhe>(`/vendas/${id}`).then((r) => r.data),
  cancelar: (id: string, motivo?: string) => http.post<VendaDetalhe>(`/vendas/${id}/cancelar`, { motivo }).then((r) => r.data),
}

/** Chave de um item do catálogo no pedido (produto e combo podem ter o mesmo id). */
export const chaveItem = (i: Pick<ItemCatalogo, 'tipo' | 'id'>) => `${i.tipo}:${i.id}`

export const NOMES_METODO: Record<string, string> = { DINHEIRO: 'Dinheiro', CARTAO: 'Cartão', PIX: 'Pix' }
