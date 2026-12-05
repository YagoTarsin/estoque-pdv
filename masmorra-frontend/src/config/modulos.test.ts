import { describe, expect, it } from 'vitest'
import { modulos, modulosVisiveis } from './modulos'

describe('modulos', () => {
  it('o garçom (vendas e contas) só vê os dois módulos dele', () => {
    const perms = new Set(['VENDAS_VER', 'VENDAS_CRIAR', 'CONTAS_VER'])
    expect(modulosVisiveis((p) => perms.has(p)).map((m) => m.id)).toEqual(['vendas', 'contas'])
  })
  it('ids e rotas são únicos', () => {
    expect(new Set(modulos.map((m) => m.id)).size).toBe(modulos.length)
    expect(new Set(modulos.map((m) => m.rota)).size).toBe(modulos.length)
  })
})
