/**
 * Contas das demonstrações do tutorial de Drinks e porções: as MESMAS regras do backend (RegrasReceita).
 * Quantidades em g/ml (como no banco); a tela converte para kg/L.
 */

/** Bruto = líquido x fator de correção (o que sai do estoque para pôr o líquido no prato). */
export function bruta(liquida: number, fator: number): number {
  return Math.round(liquida * (fator || 1) * 1000) / 1000
}

/** Quantas vezes o saldo faz a quantidade bruta (null sem quantidade). */
export function daPara(saldo: number, brutaPorUnidade: number): number | null {
  if (!(brutaPorUnidade > 0)) return null
  if (!(saldo > 0)) return 0
  return Math.floor(saldo / brutaPorUnidade)
}

export interface IngredienteDemo {
  nome: string
  saldo: number
  liquida: number
  fator: number
}

/** Quantas dá para fazer da receita e qual ingrediente acaba primeiro. */
export function podeFazer(itens: IngredienteDemo[]): { n: number; limitante: string | null } {
  let n: number | null = null
  let limitante: string | null = null
  for (const i of itens) {
    const d = daPara(i.saldo, bruta(i.liquida, i.fator))
    if (d !== null && (n === null || d < n)) {
      n = d
      limitante = i.nome
    }
  }
  return { n: n ?? 0, limitante }
}

/** Margem em % sobre o preço (null sem preço). */
export function margem(preco: number, custo: number): number | null {
  if (!(preco > 0)) return null
  return Math.round(((preco - custo) * 1000) / preco) / 10
}

/** Produção de pré-preparo: rendimento real (%) e custo de cada unidade (por ml/g) pelo que rendeu de verdade. */
export function producao(receitas: number, rendimentoPorReceita: number, produzido: number, custoReceita: number) {
  const previsto = receitas * rendimentoPorReceita
  return {
    previsto,
    rendimento: previsto > 0 ? Math.round((produzido * 1000) / previsto) / 10 : null,
    custoTotal: Math.round(receitas * custoReceita * 100) / 100,
    custoUnidade: produzido > 0 ? (receitas * custoReceita) / produzido : 0,
  }
}

/**
 * Teórico x real de um ingrediente no período: o estoque deveria ter (entrou - saiu pelas fichas - perdas lançadas);
 * a contagem achou o que achou; a diferença é o desvio (desperdício que ninguém lançou).
 */
export function desvio(entradas: number, pelasFichas: number, perdas: number, contado: number, saldoInicial = 0) {
  const esperado = saldoInicial + entradas - pelasFichas - perdas
  const d = esperado - contado
  return { esperado, desvio: d, pct: pelasFichas > 0 ? Math.round((d * 1000) / pelasFichas) / 10 : null }
}
