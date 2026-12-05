/** Contas dos simuladores do tutorial de Contas. */

/**
 * Divide o total entre N pessoas em partes que somam exatamente o total: os centavos que sobram
 * vão, um a um, para as primeiras partes (R$ 100 em 3 = 33,34 + 33,33 + 33,33).
 */
export function dividirIgual(total: number, pessoas: number): number[] {
  const n = Math.max(1, Math.floor(pessoas))
  const emCentavos = Math.round(total * 100)
  const base = Math.floor(emCentavos / n)
  const resto = emCentavos - base * n
  return Array.from({ length: n }, (_, i) => (base + (i < resto ? 1 : 0)) / 100)
}

export interface ItemDemo {
  nome: string
  preco: number
  quantidade: number
}

/** Junta um pedido novo ao que já está na conta: o mesmo item (mesmo preço) soma na mesma linha. */
export function lancarNaConta(naConta: ItemDemo[], pedido: ItemDemo[]): ItemDemo[] {
  const conta = naConta.map((i) => ({ ...i }))
  for (const p of pedido) {
    const igual = conta.find((i) => i.nome === p.nome && i.preco === p.preco)
    if (igual) igual.quantidade += p.quantidade
    else conta.push({ ...p })
  }
  return conta
}

export const totalItens = (itens: ItemDemo[]) => Math.round(itens.reduce((s, i) => s + i.preco * i.quantidade, 0) * 100) / 100
