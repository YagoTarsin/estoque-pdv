import { describe, expect, it } from 'vitest'
import { estimadoNoBarril, litrosPeloPeso, simularTroca } from './tutorial'

describe('simulação da troca (mesma regra do backend)', () => {
  it('50 L, 45 L vendidos, 8%: tudo dentro do normal', () => {
    const s = simularTroca(50000, 45000, 8, 550)
    expect(s.desperdicioMl).toBe(5000)
    expect(Math.round(s.normalMl)).toBe(3913) // 45000 x 8 / 92
    expect(Math.round(s.excessoMl)).toBe(1087)
    expect(s.avaliacao).toBe('ACIMA') // 1,087 L > 1% de 50 L
    expect(s.rendimento).toBe(90)
  })

  it('perda pequena fica normal; vender além do volume é SOBROU', () => {
    expect(simularTroca(50000, 46000, 8, 550).avaliacao).toBe('NORMAL')
    const s = simularTroca(50000, 51000, 8, 550)
    expect(s.avaliacao).toBe('SOBROU')
    expect(s.excedenteMl).toBe(1000)
    expect(simularTroca(50000, 30000, 8, 550, true).avaliacao).toBe('PROBLEMA')
  })

  it('custo do que se perdeu sai do preço do barril', () => {
    const s = simularTroca(50000, 40000, 8, 500)
    expect(s.custoNormal + s.custoExcesso).toBeCloseTo(100, 1) // 10 L de 50 L a R$ 500
  })

  it('barril estimado e peso', () => {
    expect(Math.round(estimadoNoBarril(50000, 23000, 8))).toBe(25000)
    expect(litrosPeloPeso(23.1, 13)).toBeCloseTo(10, 1)
    expect(litrosPeloPeso(10, 13)).toBe(0)
  })
})
