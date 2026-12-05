/**
 * Contas do estoque usadas pela tela, pela entrada/perda e pelo tutorial (as mesmas do backend: RegrasEstoque,
 * ProdutoServico e o "estoque baixo" do repositório).
 */

/** Custo médio ponderado de uma entrada: (saldo × custo atual + entrada × custo da entrada) ÷ (saldo + entrada). Saldo negativo conta como zero. */
export function precoMedio(saldo: number, custoAtual: number, entrada: number, custoEntrada: number): number {
  const base = Math.max(saldo, 0)
  const total = base + entrada
  return total > 0 ? (base * custoAtual + entrada * custoEntrada) / total : custoEntrada
}

/** Margem sobre o preço de venda, em % inteiro: (venda − custo) ÷ venda. Sem preço, null. */
export function margemPercentual(venda: number, custo: number): number | null {
  return venda > 0 ? Math.round(((venda - custo) / venda) * 100) : null
}

/** Faixa da margem no cadastro: abaixo de 20% baixa, até 45% média, acima boa. */
export function nivelMargem(m: number | null): '' | 'baixa' | 'media' | 'boa' {
  return m === null ? '' : m < 20 ? 'baixa' : m < 45 ? 'media' : 'boa'
}

/** Alerta "abaixo do mínimo": só com mínimo maior que zero, e vale quando o saldo chega no mínimo (≤). */
export function abaixoDoMinimo(saldo: number, minimo: number): boolean {
  return minimo > 0 && saldo <= minimo
}

/** Barrinha do saldo: cheia em 4 × o mínimo. Sem mínimo, cheia se tiver saldo. */
export function barraSaldo(saldo: number, minimo: number): number {
  if (minimo <= 0) return saldo > 0 ? 100 : 0
  return Math.max(0, Math.min(100, Math.round((saldo / (minimo * 4)) * 100)))
}

const reais = (v: number) => Math.round(v * 100) / 100 + 0

/** Perda (manual ou falta na contagem): o custo e quanto deixou de faturar (pelo preço de venda). */
export function valoresPerda(quantidade: number, custoUnitario: number, precoVenda: number) {
  return { custo: reais(quantidade * custoUnitario), deixouDeFaturar: reais(quantidade * precoVenda) }
}

/** Uma linha da contagem: diferença = contado − sistema; falta vira perda de inventário, sobra só ajusta o saldo. */
export function linhaContagem(sistema: number, contado: number, custoUnitario: number, precoVenda: number) {
  const diferenca = Math.round((contado - sistema) * 1000) / 1000 + 0
  const falta = diferenca < 0 ? -diferenca : 0
  return { diferenca, tipo: diferenca === 0 ? ('igual' as const) : diferenca < 0 ? ('falta' as const) : ('sobra' as const), ...valoresPerda(falta, custoUnitario, precoVenda) }
}
