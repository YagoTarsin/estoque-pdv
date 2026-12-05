import { describe, expect, it } from 'vitest'
import { bruta, daPara, desvio, margem, podeFazer, producao } from './tutorial'

describe('contas do tutorial de drinks e porções (mesmas do backend)', () => {
  it('bruto pelo fator e quantas dá para fazer', () => {
    expect(bruta(400, 1.18)).toBe(472)
    expect(bruta(60, 0)).toBe(60)
    expect(daPara(12000, 472)).toBe(25)
    expect(daPara(0, 472)).toBe(0)
    expect(daPara(100, 0)).toBeNull()
  })

  it('o ingrediente que acaba primeiro limita a receita', () => {
    const r = podeFazer([
      { nome: 'Batata', saldo: 12000, liquida: 400, fator: 1.18 },
      { nome: 'Óleo', saldo: 9000, liquida: 60, fator: 1 },
      { nome: 'Molho', saldo: 600, liquida: 40, fator: 1 },
    ])
    expect(r).toEqual({ n: 15, limitante: 'Molho' })
  })

  it('margem, produção e desvio', () => {
    expect(margem(32, 4.45)).toBe(86.1)
    expect(margem(0, 1)).toBeNull()
    const p = producao(2, 1000, 1800, 15.04)
    expect(p.rendimento).toBe(90)
    expect(p.custoTotal).toBe(30.08)
    expect(p.custoUnidade).toBeCloseTo(0.016711, 5)
    expect(desvio(20000, 7080, 300, 12000)).toEqual({ esperado: 12620, desvio: 620, pct: 8.8 })
  })
})
