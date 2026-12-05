/**
 * Contas dos simuladores do tutorial do Caixa. São as mesmas regras do sistema: disponibilidade do catálogo
 * (VendaJdbcRepositorio), pagamento (components/pdv/pagamento.ts) e conferência do caixa (Caixa.resumir no backend).
 */
import { centavos } from '@/components/pdv/pagamento'

export { calcularDesconto, sugestoesDeNotas } from '@/components/pdv/pagamento'

export interface IngredienteDemo {
  nome: string
  /** saldo no estoque, na unidade do ingrediente */
  saldo: number
  /** quanto vai em 1 unidade vendida (líquido, como na ficha) */
  porUnidade: number
  /** fator de correção: o que se perde ao limpar/preparar (1,25 = compra 125 g para usar 100 g) */
  fator: number
  chopp?: boolean
}

/**
 * Quantas unidades de um item com ficha ainda saem do estoque e o selo do catálogo.
 * Cada ingrediente precisa do consumo BRUTO (líquido × fator); o que acaba primeiro manda.
 * Faltando chopp para 1 unidade o selo é SEM CHOPP; faltando outro ingrediente, SEM INSUMO.
 */
export function disponibilidade(ingredientes: IngredienteDemo[]): { restam: number; motivo: '' | 'SEM CHOPP' | 'SEM INSUMO'; limitante: string } {
  if (!ingredientes.length) return { restam: 0, motivo: '', limitante: '' }
  let restam = Infinity
  let limitante = ''
  for (const i of ingredientes) {
    const n = Math.floor(i.saldo / (i.porUnidade * i.fator) + 1e-9)
    if (n < restam) {
      restam = n
      limitante = i.nome
    }
  }
  const falta = (i: IngredienteDemo) => i.saldo < i.porUnidade * i.fator
  const motivo = ingredientes.some((i) => i.chopp && falta(i)) ? 'SEM CHOPP' : ingredientes.some(falta) ? 'SEM INSUMO' : ''
  return { restam: Math.max(restam, 0), motivo, limitante }
}

/** Troco do dinheiro: recebido − total (negativo = ainda falta). */
export function troco(total: number, recebido: number): number {
  return centavos(recebido - total)
}

/** Pagamento dividido: quanto ainda falta para as partes somarem exatamente o total (negativo = passou). */
export function faltaNasPartes(total: number, partes: number[]): number {
  return centavos(total - partes.reduce((s, p) => s + p, 0))
}

/** Dinheiro na gaveta depois de uma sangria (tira) ou de um reforço (põe). */
export function gavetaDepois(naGaveta: number, tipo: 'SANGRIA' | 'REFORCO', valor: number): number {
  return centavos(naGaveta + (tipo === 'SANGRIA' ? -valor : valor))
}

export interface Turno {
  troco: number
  dinheiro: number
  cartao: number
  pix: number
  sangrias: number
  reforcos: number
}

/**
 * Conferência do fechamento: dinheiro esperado = troco inicial + vendas em dinheiro − sangrias + reforços;
 * cartão e Pix esperados = as vendas daquela forma. Diferença = contado − esperado (positiva sobra, negativa falta).
 */
export function conferenciaTurno(t: Turno, contado: { dinheiro: number; cartao: number; pix: number }) {
  const esperado = { dinheiro: centavos(t.troco + t.dinheiro - t.sangrias + t.reforcos), cartao: centavos(t.cartao), pix: centavos(t.pix) }
  const diferenca = {
    dinheiro: centavos(contado.dinheiro - esperado.dinheiro),
    cartao: centavos(contado.cartao - esperado.cartao),
    pix: centavos(contado.pix - esperado.pix),
  }
  return { esperado, diferenca, total: centavos(diferenca.dinheiro + diferenca.cartao + diferenca.pix), vendido: centavos(t.dinheiro + t.cartao + t.pix) }
}
