/**
 * Contas das demonstrações do tutorial do Financeiro: as MESMAS regras do backend (Financeiro.fechamento e
 * Financeiro.resumoMes) e da tela (ritmo da meta, matriz do cardápio, curva ABC).
 */

const r2 = (v: number) => Math.round(v * 100) / 100
const r1 = (v: number) => Math.round(v * 10) / 10

/** Demonstrativo: bruto − descontos = faturamento − custo vendido = lucro bruto − perdas − casa − despesas = resultado. */
export function demonstrativo(bruto: number, descontos: number, cmv: number, perdas: number, consumoCasa: number, despesas: number) {
  const faturamento = bruto - descontos
  const lucroBruto = faturamento - cmv
  const resultado = lucroBruto - perdas - consumoCasa - despesas
  return {
    faturamento: r2(faturamento),
    lucroBruto: r2(lucroBruto),
    resultado: r2(resultado),
    margemBruta: faturamento ? r1((lucroBruto * 100) / faturamento) : 0,
    margemLiquida: faturamento ? r1((resultado * 100) / faturamento) : 0,
  }
}

export function ticketMedio(faturamento: number, vendas: number) {
  return vendas ? r2(faturamento / vendas) : 0
}

/** Ritmo da meta: onde deveria estar hoje, se está no ritmo, quanto precisa por dia (contando hoje) e a previsão. */
export function ritmoMeta(meta: number, realizado: number, diaDeHoje: number, diasNoMes: number) {
  const esperado = (meta * diaDeHoje) / diasNoMes
  const restantes = diasNoMes - diaDeHoje + 1
  const media = diaDeHoje ? realizado / diaDeHoje : 0
  return {
    esperado: r2(esperado),
    noRitmo: diaDeHoje < diasNoMes ? realizado >= esperado : realizado >= meta,
    necessarioPorDia: restantes > 0 ? r2(Math.max(meta - realizado, 0) / restantes) : null,
    media: r2(media),
    previsao: r2(media * diasNoMes),
    percentual: meta ? r1((realizado * 100) / meta) : 0,
  }
}

/** Ponto de equilíbrio: custos fixos ÷ margem de contribuição ((receita − custo vendido − perdas) ÷ receita). */
export function pontoEquilibrio(custosFixos: number, receita: number, cmv: number, perdas: number) {
  const margem = receita ? r1(((receita - cmv - perdas) * 100) / receita) : null
  const ponto = margem === null || margem <= 0 || !custosFixos ? null : r2((custosFixos * 100) / margem)
  return { margem, ponto, coberto: ponto !== null && receita >= ponto, falta: ponto === null ? null : r2(Math.max(ponto - receita, 0)) }
}

export type GrupoCardapio = 'destaque' | 'giro' | 'oportunidade' | 'rever'
/** Engenharia de cardápio: popular = vende ≥ 70% da média de unidades; lucra = lucro por unidade ≥ lucro médio ponderado. */
export function grupoCardapio(itens: { nome: string; quantidade: number; receita: number; custo: number }[]) {
  const lista = itens.filter((p) => p.quantidade > 0)
  const totalQtd = lista.reduce((s, p) => s + p.quantidade, 0)
  const corteQtd = (totalQtd / lista.length) * 0.7
  const corteLucro = lista.reduce((s, p) => s + (p.receita - p.custo), 0) / totalQtd
  return lista.map((p) => {
    const popular = p.quantidade >= corteQtd
    const lucra = (p.receita - p.custo) / p.quantidade >= corteLucro
    const grupo: GrupoCardapio = popular && lucra ? 'destaque' : popular ? 'giro' : lucra ? 'oportunidade' : 'rever'
    return { nome: p.nome, grupo }
  })
}

/** Curva ABC: A = itens que somam os primeiros 80% da receita, B = até 95%, C = o resto. */
export function curvaAbc(itens: { nome: string; receita: number }[]) {
  const total = itens.reduce((s, p) => s + p.receita, 0)
  let acumulado = 0
  return [...itens].sort((a, b) => b.receita - a.receita).map((p) => {
    const antes = acumulado
    acumulado += p.receita
    return { nome: p.nome, classe: antes / total < 0.8 ? 'A' : antes / total < 0.95 ? 'B' : 'C', acumulado: r1((acumulado * 100) / total) }
  })
}

/** Conferência do caixa: esperado em dinheiro = troco + vendas em dinheiro − sangrias + reforços. */
export function conferencia(troco: number, dinheiro: number, sangrias: number, reforcos: number, declarado: number) {
  const esperado = troco + dinheiro - sangrias + reforcos
  return { esperado: r2(esperado), diferenca: r2(declarado - esperado) }
}
