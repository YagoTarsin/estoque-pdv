import { http } from '@/api/http'

export type TipoProduto = 'PRODUTO' | 'COMPOSTO' | 'INSUMO' | 'CHOPP'
export type Unidade = 'UN' | 'ML' | 'G'
export type CentroCusto = 'BAR' | 'COZINHA' | 'EVENTOS' | 'CUSTOS_FIXOS'

export interface Categoria { id: string; nome: string; ordem: number; ocultarPdv: boolean; ocultarEstoque: boolean; produtos: number; version: number }
export interface TipoPerda { id: string; nome: string; codigoSistema: string | null; consumoProprio: boolean }
export interface Produto {
  id: string; tipo: TipoProduto; nome: string; categoriaId: string | null; categoriaNome: string | null; unidade: Unidade
  precoVenda: number; custoUnitario: number; quantidade: number; estoqueMinimo: number; estoqueBaixo: boolean
  centroCusto: CentroCusto; fornecedor: string | null; fotoKey: string | null; version: number
}
export interface ItemFicha { insumoId: string; insumoNome: string; unidade: Unidade; insumoTipo: TipoProduto; quantidade: number; custo: number }
export interface ProdutoDetalhe { produto: Produto; ficha: ItemFicha[] }
export interface ProdutoForm {
  tipo: TipoProduto; nome: string; categoriaId: string | null; unidade: Unidade; precoVenda: number | null; precoCusto: number | null
  quantidadeInicial?: number | null; estoqueMinimo: number | null; centroCusto: CentroCusto; fornecedor?: string | null; fotoKey?: string | null
  ficha?: { insumoId: string; quantidade: number }[]; version?: number
}
export interface Combo { id: string; nome: string; categoriaId: string | null; categoriaNome: string | null; precoVenda: number; produtoBaseId: string; produtoBaseNome: string; quantidadeBase: number; custoUnitario: number; fotoKey: string | null; version: number }
export interface Barril { id: string; numero: number; volumeMl: number; vendidoMl: number; restanteMl: number; custo: number; situacao: 'CHEIO' | 'NA_TORNEIRA' | 'ESGOTADO'; abertoEm: string | null; esgotadoEm: string | null }
export interface Dose { produtoId: string; nome: string; categoriaId: string | null; ml: number; precoVenda: number; custo: number }
export interface Chopp { id: string; nome: string; categoriaId: string | null; categoriaNome: string | null; quantidadeMl: number; custoMl: number; estoqueMinimo: number; fornecedor: string | null; fotoKey: string | null; doses: Dose[]; barris: Barril[]; version: number }
export interface Movimento { id: string; tipo: string; quantidade: number; saldoApos: number; observacao: string | null; ocorridoEm: string; usuarioNome: string | null }
export interface ResultadoContagem { contagemId: string; itens: number; faltas: number; sobras: number; custoFaltas: number }

export const estoqueApi = {
  categorias: () => http.get<Categoria[]>('/categorias').then((r) => r.data),
  salvarCategoria: (c: Partial<Categoria>, id?: string) => (id ? http.put<Categoria>(`/categorias/${id}`, c) : http.post<Categoria>('/categorias', c)).then((r) => r.data),
  excluirCategoria: (id: string) => http.delete(`/categorias/${id}`),
  tiposPerda: () => http.get<TipoPerda[]>('/tipos-perda').then((r) => r.data),
  criarTipoPerda: (nome: string, consumoProprio: boolean) => http.post<TipoPerda>('/tipos-perda', { nome, consumoProprio }).then((r) => r.data),
  excluirTipoPerda: (id: string) => http.delete(`/tipos-perda/${id}`),
  produtos: (filtro: { busca?: string; categoriaId?: string; tipos?: TipoProduto[] } = {}) =>
    http.get<Produto[]>('/produtos', { params: { busca: filtro.busca || undefined, categoriaId: filtro.categoriaId || undefined, tipos: filtro.tipos?.join(',') || undefined } }).then((r) => r.data),
  produto: (id: string) => http.get<ProdutoDetalhe>(`/produtos/${id}`).then((r) => r.data),
  movimentos: (id: string) => http.get<Movimento[]>(`/produtos/${id}/movimentos`).then((r) => r.data),
  salvarProduto: (f: ProdutoForm, id?: string) => (id ? http.put<ProdutoDetalhe>(`/produtos/${id}`, f) : http.post<ProdutoDetalhe>('/produtos', f)).then((r) => r.data),
  excluirProduto: (id: string) => http.delete(`/produtos/${id}`),
  entrada: (id: string, quantidade: number, custoUnitario: number | null, observacao?: string) => http.post<Produto>(`/produtos/${id}/entradas`, { quantidade, custoUnitario, observacao }).then((r) => r.data),
  perda: (id: string, tipoPerdaId: string, quantidade: number, descricao?: string) => http.post<Produto>(`/produtos/${id}/perdas`, { tipoPerdaId, quantidade, descricao }).then((r) => r.data),
  contagem: (itens: { produtoId: string; contado: number }[]) => http.post<ResultadoContagem>('/contagens', { itens }).then((r) => r.data),
  combos: () => http.get<Combo[]>('/combos').then((r) => r.data),
  salvarCombo: (c: Partial<Combo>, id?: string) => (id ? http.put<Combo>(`/combos/${id}`, c) : http.post<Combo>('/combos', c)).then((r) => r.data),
  excluirCombo: (id: string) => http.delete(`/combos/${id}`),
  chopps: () => http.get<Chopp[]>('/chopps').then((r) => r.data),
  criarChopp: (f: { nome: string; categoriaId: string | null; estoqueMinimo: number | null; fornecedor?: string | null; fotoKey?: string | null; custoBarril?: number | null; doses: { ml: number; precoVenda: number }[]; barril?: { numero: number; volumeMl: number; custo: number } | null }) =>
    http.post<Chopp>('/chopps', f).then((r) => r.data),
  atualizarChopp: (id: string, f: { nome: string; categoriaId: string | null; estoqueMinimo: number | null; fornecedor?: string | null; fotoKey?: string | null; custoBarril?: number | null; version: number }) => http.put<Chopp>(`/chopps/${id}`, f).then((r) => r.data),
  excluirChopp: (id: string) => http.delete(`/chopps/${id}`),
  adicionarDose: (id: string, ml: number, precoVenda: number, nome?: string, categoriaId?: string | null) => http.post<Chopp>(`/chopps/${id}/doses`, { ml, precoVenda, nome, categoriaId }).then((r) => r.data),
  atualizarDose: (id: string, doseId: string, f: { ml: number; precoVenda: number; nome: string; categoriaId: string | null }) => http.put<Chopp>(`/chopps/${id}/doses/${doseId}`, f).then((r) => r.data),
  centroCusto: (id: string, centroCusto: CentroCusto) => http.put<Produto>(`/produtos/${id}/centro-custo`, { centroCusto }).then((r) => r.data),
  removerDose: (id: string, doseId: string) => http.delete<Chopp>(`/chopps/${id}/doses/${doseId}`).then((r) => r.data),
  adicionarBarril: (id: string, numero: number, volumeMl: number, custo: number) => http.post<Chopp>(`/chopps/${id}/barris`, { numero, volumeMl, custo }).then((r) => r.data),
  encerrarBarril: (id: string) => http.post<{ residuoMl: number; custoPerda: number; receitaPotencial: number }>(`/barris/${id}/encerrar`).then((r) => r.data),
  enviarFoto: async (arquivo: Blob) => {
    const dados = new FormData()
    dados.append('arquivo', arquivo, 'foto.jpg')
    return http.post<{ chave: string }>('/arquivos', dados).then((r) => r.data.chave)
  },
}

export function urlFoto(chave: string | null | undefined): string | null {
  return chave ? `/api/arquivos?chave=${encodeURIComponent(chave)}` : null
}

export const NOMES_TIPO: Record<TipoProduto, string> = { PRODUTO: 'Produto', COMPOSTO: 'Com ficha técnica', INSUMO: 'Insumo', CHOPP: 'Chopp' }
export const NOMES_UNIDADE: Record<Unidade, string> = { UN: 'un', ML: 'ml', G: 'g' }
export const NOMES_CENTRO: Record<CentroCusto, string> = { BAR: 'Bar', COZINHA: 'Cozinha', EVENTOS: 'Eventos', CUSTOS_FIXOS: 'Custos fixos' }

/** Saldo para exibir: chopp e ml em litros ("17,6 L"), o resto na unidade. */
export function saldoTexto(qtd: number, unidade: Unidade): string {
  if (unidade === 'ML' && Math.abs(qtd) >= 1000) return `${(qtd / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 })} L`
  if (unidade === 'G' && Math.abs(qtd) >= 1000) return `${(qtd / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 })} kg`
  return `${Number(qtd).toLocaleString('pt-BR', { maximumFractionDigits: 3 })} ${NOMES_UNIDADE[unidade]}`
}

/** Reduz a imagem para no máximo 480 px (JPEG 85%), como o app antigo, antes de enviar. */
export function comprimirImagem(arquivo: File, maximo = 480): Promise<Blob> {
  return new Promise((resolve, reject) => {
    const img = new Image()
    img.onload = () => {
      const escala = Math.min(1, maximo / Math.max(img.width, img.height))
      const canvas = document.createElement('canvas')
      canvas.width = Math.round(img.width * escala)
      canvas.height = Math.round(img.height * escala)
      const ctx = canvas.getContext('2d')!
      ctx.fillStyle = '#fff'
      ctx.fillRect(0, 0, canvas.width, canvas.height)
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height)
      canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('Falha ao comprimir'))), 'image/jpeg', 0.85)
      URL.revokeObjectURL(img.src)
    }
    img.onerror = () => reject(new Error('Imagem inválida'))
    img.src = URL.createObjectURL(arquivo)
  })
}

/** Envia a imagem escolhida (reduzida como no app antigo) e devolve a chave. */
export async function enviarImagem(arquivo: File): Promise<string> {
  return estoqueApi.enviarFoto(await comprimirImagem(arquivo))
}
