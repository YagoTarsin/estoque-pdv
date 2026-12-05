import { describe, expect, it } from 'vitest'
import { agruparPorModulo } from './acesso'

describe('agruparPorModulo', () => {
  it('agrupa mantendo a ordem do catálogo', () => {
    const g = agruparPorModulo([
      { codigo: 'VENDAS_VER', modulo: 'VENDAS', acao: 'VER', descricao: '' },
      { codigo: 'VENDAS_CRIAR', modulo: 'VENDAS', acao: 'CRIAR', descricao: '' },
      { codigo: 'CAIXA_VER', modulo: 'CAIXA', acao: 'VER', descricao: '' },
    ])
    expect(g.map((x) => x.nome)).toEqual(['Vendas', 'Caixa'])
    expect(g[0].itens).toHaveLength(2)
  })
})
