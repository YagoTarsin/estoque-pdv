import { describe, expect, it } from 'vitest'
import { abaixoDoMinimo, barraSaldo, linhaContagem, margemPercentual, nivelMargem, precoMedio, valoresPerda } from './calculos'

describe('contas do estoque (tela, entrada/perda e tutorial)', () => {
  it('custo médio ponderado da entrada', () => {
    expect(precoMedio(10, 5, 20, 6)).toBeCloseTo(5.6667, 4) // (50 + 120) ÷ 30
    expect(precoMedio(-4, 5, 10, 6)).toBe(6) // saldo negativo conta como zero
    expect(precoMedio(0, 5, 12, 4.5)).toBe(4.5)
    expect(precoMedio(0, 5, 0, 7)).toBe(7)
  })

  it('margem e faixa do cadastro', () => {
    expect(margemPercentual(10, 4.2)).toBe(58)
    expect(margemPercentual(0, 3)).toBeNull()
    expect(nivelMargem(19)).toBe('baixa')
    expect(nivelMargem(20)).toBe('media')
    expect(nivelMargem(45)).toBe('boa')
    expect(nivelMargem(null)).toBe('')
  })

  it('alerta e barrinha do saldo', () => {
    expect(abaixoDoMinimo(12, 12)).toBe(true) // chegou no mínimo já avisa
    expect(abaixoDoMinimo(13, 12)).toBe(false)
    expect(abaixoDoMinimo(0, 0)).toBe(false) // sem mínimo, sem alerta
    expect(barraSaldo(24, 12)).toBe(50)
    expect(barraSaldo(60, 12)).toBe(100)
    expect(barraSaldo(-3, 12)).toBe(0)
    expect(barraSaldo(5, 0)).toBe(100)
  })

  it('perda e contagem', () => {
    expect(valoresPerda(3, 4.2, 10)).toEqual({ custo: 12.6, deixouDeFaturar: 30 })
    expect(linhaContagem(24, 21, 4.2, 10)).toEqual({ diferenca: -3, tipo: 'falta', custo: 12.6, deixouDeFaturar: 30 })
    expect(linhaContagem(24, 26, 4.2, 10)).toEqual({ diferenca: 2, tipo: 'sobra', custo: 0, deixouDeFaturar: 0 })
    expect(linhaContagem(24, 24, 4.2, 10).tipo).toBe('igual')
  })
})
