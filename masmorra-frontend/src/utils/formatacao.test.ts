import { describe, expect, it } from 'vitest'
import { lerNumero, moeda, tempoDesde } from './formatacao'

describe('formatacao', () => {
  it('formata moeda no padrão brasileiro', () => {
    expect(moeda(1234.5)).toBe('R$ 1.234,50')
    expect(moeda(null)).toBe('R$ 0,00')
  })
  it('lê números digitados com vírgula ou ponto', () => {
    expect(lerNumero('12,5')).toBe(12.5)
    expect(lerNumero('1.234,56')).toBe(1234.56)
    expect(lerNumero('R$ 10')).toBe(10)
    expect(lerNumero('7.5')).toBe(7.5)
    expect(lerNumero('')).toBeNull()
    expect(lerNumero('abc')).toBeNull()
  })
})

describe('tempoDesde', () => {
  const base = new Date('2026-12-04T03:00:00Z').getTime()
  it('mostra minutos, horas e dias', () => {
    expect(tempoDesde('2026-12-04T02:59:40Z', base)).toBe('agora')
    expect(tempoDesde('2026-12-04T02:45:00Z', base)).toBe('há 15 min')
    expect(tempoDesde('2026-12-04T01:00:00Z', base)).toBe('há 2 h')
    expect(tempoDesde('2026-12-02T03:00:00Z', base)).toBe('há 2 dias')
  })
})
