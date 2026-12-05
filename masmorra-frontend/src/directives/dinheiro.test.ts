import { describe, expect, it } from 'vitest'
import { lerNumero } from '@/utils/formatacao'
import { formatarDigitacao, formatarValor } from './dinheiro'

describe('formatarDigitacao (jeito dos bancos)', () => {
  it('cada dígito entra pela direita: 10 reais = 1, 0, 0, 0', () => {
    expect(formatarDigitacao('')).toBe('')
    expect(formatarDigitacao('1')).toBe('0,01')
    expect(formatarDigitacao('R$ 0,010')).toBe('0,10')
    expect(formatarDigitacao('R$ 0,100')).toBe('1,00')
    expect(formatarDigitacao('R$ 1,000')).toBe('10,00')
  })
  it('backspace tira o último dígito', () => {
    expect(formatarDigitacao('R$ 10,0')).toBe('1,00')
    expect(formatarDigitacao('R$ 0,0')).toBe('0,00')
    expect(formatarDigitacao('0')).toBe('0,00')
  })
  it('milhar e outras casas', () => {
    expect(formatarDigitacao('123456')).toBe('1.234,56')
    expect(formatarDigitacao('R$ 1.420,005')).toBe('14.200,05')
    expect(formatarDigitacao('45', 4)).toBe('0,0045')
  })
})

describe('formatarValor (valor posto pelo código)', () => {
  it('mostra com as casas do campo', () => {
    expect(formatarValor('50,00')).toBe('50,00')
    expect(formatarValor('1.420,00')).toBe('1.420,00')
    expect(formatarValor('6.5')).toBe('6,50')
    expect(formatarValor('4,8', 4)).toBe('4,8000')
    expect(formatarValor('')).toBe('')
    expect(formatarValor('0')).toBe('0,00')
  })
  it('o texto do campo volta a ser número', () => {
    expect(lerNumero(`R$ ${formatarDigitacao('1000')}`)).toBe(10)
    expect(lerNumero(`R$ ${formatarDigitacao('123456')}`)).toBe(1234.56)
  })
})
