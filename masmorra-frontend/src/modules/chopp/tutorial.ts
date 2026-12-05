import type { Avaliacao } from '@/services/estoque/estoque'

/**
 * Conta da troca do barril para as demonstrações do tutorial: a MESMA regra do backend (RegrasChopp.fechar), em ml.
 *   não virou copo = volume - vendido
 *   perda normal   = o menor entre isso e vendido x p / (100 - p)
 *   acima do normal = o resto; até 1% do volume ainda conta como normal na avaliação
 */
export interface Simulacao {
  desperdicioMl: number
  normalMl: number
  excessoMl: number
  excedenteMl: number
  rendimento: number
  custoNormal: number
  custoExcesso: number
  avaliacao: Avaliacao
}

export function simularTroca(volumeMl: number, vendidoMl: number, perdaPct: number, custoBarril: number, problema = false): Simulacao {
  const desperdicio = volumeMl - vendidoMl
  let normal = 0
  let excesso = 0
  let excedente = 0
  if (desperdicio > 0) {
    normal = Math.min(desperdicio, perdaPct >= 100 ? vendidoMl : (Math.max(vendidoMl, 0) * perdaPct) / (100 - perdaPct))
    excesso = desperdicio - normal
  } else {
    excedente = -desperdicio
  }
  const custoMl = volumeMl > 0 ? custoBarril / volumeMl : 0
  const avaliacao: Avaliacao = problema ? 'PROBLEMA' : desperdicio < 0 ? 'SOBROU' : excesso > volumeMl * 0.01 ? 'ACIMA' : 'NORMAL'
  return {
    desperdicioMl: desperdicio,
    normalMl: normal,
    excessoMl: excesso,
    excedenteMl: excedente,
    rendimento: volumeMl > 0 ? Math.round((vendidoMl / volumeMl) * 1000) / 10 : 0,
    custoNormal: Math.round(normal * custoMl * 100) / 100,
    custoExcesso: Math.round(excesso * custoMl * 100) / 100,
    avaliacao,
  }
}

/** O que deve ter de verdade no barril depois de vender: tira os copos e a espuma/limpeza normal que eles geram. */
export function estimadoNoBarril(volumeMl: number, vendidoMl: number, perdaPct: number): number {
  const normal = perdaPct >= 100 ? vendidoMl : (vendidoMl * perdaPct) / (100 - perdaPct)
  return Math.max(0, volumeMl - vendidoMl - normal)
}

/** Peso na balança → litros de chopp (tira o barril vazio e divide pela densidade 1,01). */
export function litrosPeloPeso(pesoKg: number, taraKg: number): number {
  return Math.max(0, pesoKg - taraKg) / 1.01
}
