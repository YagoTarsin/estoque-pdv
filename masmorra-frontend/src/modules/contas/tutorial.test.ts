import { describe, expect, it } from 'vitest'
import { dividirIgual, lancarNaConta, totalItens } from './tutorial'

describe('contas do tutorial de Contas', () => {
  it('divide entre pessoas somando exatamente o total', () => {
    expect(dividirIgual(100, 3)).toEqual([33.34, 33.33, 33.33])
    expect(dividirIgual(187.5, 4)).toEqual([46.88, 46.88, 46.87, 46.87])
    expect(dividirIgual(90, 2)).toEqual([45, 45])
    expect(dividirIgual(50, 0)).toEqual([50])
    for (const [t, n] of [[100, 3], [187.5, 4], [0.1, 3], [254.03, 7]] as const) {
      expect(Math.round(dividirIgual(t, n).reduce((s, v) => s + v, 0) * 100)).toBe(Math.round(t * 100))
    }
  })

  it('lançar junta o mesmo item na mesma linha', () => {
    const conta = [{ nome: 'Chopp 300ml', preco: 12, quantidade: 2 }]
    const novo = lancarNaConta(conta, [
      { nome: 'Chopp 300ml', preco: 12, quantidade: 3 },
      { nome: 'Batata frita', preco: 32, quantidade: 1 },
    ])
    expect(novo).toEqual([
      { nome: 'Chopp 300ml', preco: 12, quantidade: 5 },
      { nome: 'Batata frita', preco: 32, quantidade: 1 },
    ])
    expect(conta[0].quantidade).toBe(2) // não mexe na lista original
    // preço mudou no cadastro: vira outra linha, com o preço novo
    expect(lancarNaConta(novo, [{ nome: 'Chopp 300ml', preco: 13, quantidade: 1 }])).toHaveLength(3)
    expect(totalItens(novo)).toBe(92)
  })
})
