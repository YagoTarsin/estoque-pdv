import { describe, expect, it } from 'vitest'
import { intervalo, variacao } from './periodo'

const local = (iso: string) => new Date(iso)

describe('períodos de Finanças', () => {
  const agora = local('2026-12-04T20:30:00')

  it('este mês compara com o mês passado até o mesmo dia', () => {
    const i = intervalo('mes', undefined, undefined, agora)
    expect(new Date(i.atual.de).getDate()).toBe(1)
    expect(new Date(i.atual.de).getMonth()).toBe(11)
    expect(new Date(i.anterior.de).getMonth()).toBe(10)
    expect(new Date(i.anterior.ate).getDate()).toBe(4)
    expect(i.mes).toBe('2026-12')
    expect(i.dias).toBe(4)
  })

  it('mês passado inteiro contra o mês anterior a ele', () => {
    const i = intervalo('mes-passado', undefined, undefined, agora)
    expect(new Date(i.atual.de).toDateString()).toBe(local('2026-11-01T00:00:00').toDateString())
    expect(new Date(i.atual.ate).toDateString()).toBe(local('2026-12-01T00:00:00').toDateString())
    expect(new Date(i.anterior.de).getMonth()).toBe(9)
    expect(i.mes).toBe('2026-11')
    expect(i.dias).toBe(30)
  })

  it('7 dias e o bloco de 7 dias antes', () => {
    const i = intervalo('7d', undefined, undefined, agora)
    expect(new Date(i.atual.de).getDate()).toBe(28)
    expect(new Date(i.anterior.de).getDate()).toBe(21)
    expect(new Date(i.anterior.ate).getTime()).toBe(new Date(i.atual.ate).getTime() - 7 * 86_400_000)
  })

  it('datas escolhidas incluem o último dia e aceitam ordem trocada', () => {
    const i = intervalo('personalizado', '2026-11-10', '2026-11-01', agora)
    expect(new Date(i.atual.de).getDate()).toBe(1)
    expect(new Date(i.atual.ate).getDate()).toBe(11)
    expect(i.dias).toBe(10)
    expect(i.comparacao).toBe('10 dias anteriores')
  })

  it('variação', () => {
    expect(variacao(110, 100)).toBeCloseTo(10)
    expect(variacao(-50, -100)).toBeCloseTo(50)
    expect(variacao(10, 0)).toBeNull()
  })
})
