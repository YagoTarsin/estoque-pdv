import { describe, expect, it } from 'vitest'
import { comAdicionais, partesNome, type ItemCatalogo } from '@/services/vendas/vendas'
import { paraTela, pct, qtd } from './receitas'

describe('quantidades das receitas', () => {
  it('mostra gramas em kg e ml em L', () => {
    expect(qtd(472, 'G')).toBe('0,472 kg')
    expect(qtd(60, 'ML')).toBe('0,06 L')
    expect(qtd(2, 'UN')).toBe('2 un')
    expect(qtd(null, 'G')).toBe('0 kg')
  })

  it('leva o valor para o campo sem separador de milhar', () => {
    expect(paraTela(12000, 'G')).toBe('12')
    expect(paraTela(1500000, 'G')).toBe('1500')
    expect(paraTela(null, 'ML')).toBe('')
  })

  it('formata percentual com vírgula', () => {
    expect(pct(86.1)).toBe('86,1%')
    expect(pct(null)).toBe('—')
  })
})

describe('adicionais no pedido', () => {
  const batata = {
    tipo: 'PRODUTO', id: 'b', nome: 'Batata Frita', precoVenda: 32, categoriaId: null, fotoKey: null, disponivel: true, motivo: null,
    restam: 10, adicionais: [{ id: 'a1', nome: 'Bacon extra', precoVenda: 9 }, { id: 'a2', nome: 'Cheddar', precoVenda: 7 }],
  } as unknown as ItemCatalogo

  it('soma o preço e nomeia na ordem do cadastro', () => {
    const i = comAdicionais(batata, [batata.adicionais![1], batata.adicionais![0]])
    expect(i.nome).toBe('Batata Frita (+ Bacon extra, + Cheddar)')
    expect(i.precoVenda).toBe(48)
  })

  it('separa o nome base dos adicionais', () => {
    expect(partesNome('Batata Frita (+ Bacon extra, + Cheddar)')).toEqual({ base: 'Batata Frita', extras: '+ Bacon extra, + Cheddar' })
    expect(partesNome('Porção (meia)')).toEqual({ base: 'Porção (meia)', extras: '' })
  })
})
