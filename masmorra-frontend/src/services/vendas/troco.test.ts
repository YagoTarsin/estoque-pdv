import { describe, expect, it } from 'vitest'
import { trocoDaVenda } from './vendas'

describe('troco da venda', () => {
  const pag = (troco: number | null) => ({ metodo: 'DINHEIRO' as const, tipoCartao: null, valor: 10, valorRecebido: null, troco })

  it('usa o troco da API quando vem', () => {
    expect(trocoDaVenda({ troco: 7, pagamentos: [pag(1)] })).toBe(7)
  })

  it('sem o campo, soma o troco dos pagamentos (a API antiga não mandava)', () => {
    expect(trocoDaVenda({ pagamentos: [pag(23), pag(null), pag(0.1), pag(0.2)] })).toBe(23.3)
    expect(trocoDaVenda({ troco: null, pagamentos: [] })).toBe(0)
  })
})
