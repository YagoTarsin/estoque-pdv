import { describe, expect, it } from 'vitest'
import { calcularDesconto, conferenciaTurno, disponibilidade, faltaNasPartes, gavetaDepois, sugestoesDeNotas, troco } from './tutorial'

describe('contas do tutorial do Caixa (mesmas do catálogo, do pagamento e do fechamento)', () => {
  it('disponibilidade pelo ingrediente que acaba primeiro, com o fator de correção', () => {
    const caipirinha = [
      { nome: 'Cachaça', saldo: 700, porUnidade: 60, fator: 1 }, // 11,6 → 11
      { nome: 'Limão', saldo: 900, porUnidade: 80, fator: 1.25 }, // bruto 100 g → 9
      { nome: 'Açúcar', saldo: 1000, porUnidade: 20, fator: 1 }, // 50
    ]
    expect(disponibilidade(caipirinha)).toEqual({ restam: 9, motivo: '', limitante: 'Limão' })
    // 90 g de limão não dão 1 caipirinha (precisa de 100 g bruto), mesmo sendo mais que os 80 g líquidos
    expect(disponibilidade([{ ...caipirinha[0] }, { ...caipirinha[1], saldo: 90 }]).motivo).toBe('SEM INSUMO')
    const chopp = [{ nome: 'Chopp Pilsen', saldo: 250, porUnidade: 300, fator: 1.1, chopp: true }]
    expect(disponibilidade(chopp)).toEqual({ restam: 0, motivo: 'SEM CHOPP', limitante: 'Chopp Pilsen' })
    // exatamente o bruto de 1 unidade ainda vende
    expect(disponibilidade([{ nome: 'Limão', saldo: 100, porUnidade: 80, fator: 1.25 }]).restam).toBe(1)
  })

  it('troco, sugestões de notas e desconto', () => {
    expect(troco(47.5, 50)).toBe(2.5)
    expect(troco(47.5, 40)).toBe(-7.5)
    expect(sugestoesDeNotas(47.5)).toEqual([50, 60, 100])
    expect(sugestoesDeNotas(50)).toEqual([60, 100, 200]) // nota igual ao total não é sugerida
    expect(calcularDesconto(120, 'PERCENTUAL', 10)).toBe(12)
    expect(calcularDesconto(120, 'PERCENTUAL', 150)).toBe(120) // no máximo 100%
    expect(calcularDesconto(120, 'VALOR', 200)).toBe(120) // nunca passa do subtotal
    expect(calcularDesconto(120, 'VALOR', null)).toBe(0)
  })

  it('pagamento dividido precisa bater no centavo', () => {
    expect(faltaNasPartes(150, [50, 70])).toBe(30)
    expect(faltaNasPartes(150, [50, 100])).toBe(0)
    expect(faltaNasPartes(150, [80, 100])).toBe(-30)
    expect(faltaNasPartes(0.3, [0.1, 0.2])).toBe(0)
  })

  it('gaveta e conferência do fechamento', () => {
    expect(gavetaDepois(1100, 'SANGRIA', 600)).toBe(500)
    expect(gavetaDepois(80, 'REFORCO', 50)).toBe(130)
    const c = conferenciaTurno({ troco: 200, dinheiro: 1500, cartao: 2300, pix: 900, sangrias: 600, reforcos: 50 }, { dinheiro: 1140, cartao: 2300, pix: 905 })
    expect(c.esperado).toEqual({ dinheiro: 1150, cartao: 2300, pix: 900 })
    expect(c.diferenca).toEqual({ dinheiro: -10, cartao: 0, pix: 5 })
    expect(c.total).toBe(-5)
    expect(c.vendido).toBe(4700)
  })
})
