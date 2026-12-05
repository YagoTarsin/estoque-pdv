import { http } from '@/api/http'
import type { ItemPedido, PagamentoEntrada } from '@/services/vendas/vendas'

export interface ContaResumo { id: string; numero: number; clienteNome: string; telefone: string | null; cpf: string | null; abertaEm: string; abertaPor: string; total: number; itens: number; version: number }
export interface ContaItem { id: string; tipo: 'PRODUTO' | 'COMBO'; produtoId: string | null; comboId: string | null; nome: string; quantidade: number; precoUnitario: number; subtotal: number; fotoKey: string | null; lancadoEm: string; lancadoPor: string }
export interface ContaDetalhe { id: string; numero: number; clienteNome: string; telefone: string | null; cpf: string | null; situacao: string; abertaEm: string; abertaPor: string; total: number; vendaId: string | null; itens: ContaItem[]; version: number }

export const contasApi = {
  abertas: () => http.get<ContaResumo[]>('/contas').then((r) => r.data),
  detalhe: (id: string) => http.get<ContaDetalhe>(`/contas/${id}`).then((r) => r.data),
  abrir: (clienteNome: string, telefone?: string, cpf?: string) => http.post<ContaDetalhe>('/contas', { clienteNome, telefone, cpf }).then((r) => r.data),
  atualizar: (id: string, f: { clienteNome: string; telefone?: string | null; cpf?: string | null; version: number }) => http.put<ContaDetalhe>(`/contas/${id}`, f).then((r) => r.data),
  excluir: (id: string) => http.delete(`/contas/${id}`),
  lancar: (id: string, itens: ItemPedido[]) => http.post<ContaDetalhe>(`/contas/${id}/itens`, { itens }).then((r) => r.data),
  alterar: (id: string, itemId: string, delta: number) => http.patch<ContaDetalhe>(`/contas/${id}/itens/${itemId}`, { delta }).then((r) => r.data),
  remover: (id: string, itemId: string) => http.delete<ContaDetalhe>(`/contas/${id}/itens/${itemId}`).then((r) => r.data),
  fechar: (id: string, desconto: number, pagamentos: PagamentoEntrada[]) => http.post<{ vendaId: string; numeroVenda: number; total: number; troco: number }>(`/contas/${id}/fechar`, { desconto, pagamentos }).then((r) => r.data),
  perda: (id: string, tipoPerdaId: string) => http.post<ContaDetalhe>(`/contas/${id}/perda`, { tipoPerdaId }).then((r) => r.data),
}
