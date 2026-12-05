import { describe, expect, it } from 'vitest'
import { conferencia, curvaAbc, demonstrativo, grupoCardapio, pontoEquilibrio, ritmoMeta, ticketMedio } from './tutorial'

describe('contas do tutorial do Financeiro (mesmas do backend e da tela)', () => {
  it('demonstrativo do faturamento ao lucro', () => {
    const d = demonstrativo(50000, 1000, 15000, 800, 400, 20000)
    expect(d).toEqual({ faturamento: 49000, lucroBruto: 34000, resultado: 12800, margemBruta: 69.4, margemLiquida: 26.1 })
    expect(ticketMedio(49000, 980)).toBe(50)
    expect(ticketMedio(100, 0)).toBe(0)
  })

  it('ritmo da meta conta o dia de hoje', () => {
    const r = ritmoMeta(60000, 18000, 10, 30)
    expect(r.esperado).toBe(20000)
    expect(r.noRitmo).toBe(false)
    expect(r.necessarioPorDia).toBe(2000) // 42.000 ÷ 21 dias (do dia 10 ao 30)
    expect(r.media).toBe(1800)
    expect(r.previsao).toBe(54000)
    expect(r.percentual).toBe(30)
  })

  it('ponto de equilíbrio', () => {
    const p = pontoEquilibrio(15000, 30000, 9000, 600)
    expect(p.margem).toBe(68)
    expect(p.ponto).toBe(22058.82)
    expect(p.coberto).toBe(true)
    expect(pontoEquilibrio(0, 1000, 100, 0).ponto).toBeNull()
  })

  it('matriz do cardápio, curva ABC e conferência do caixa', () => {
    const g = grupoCardapio([
      { nome: 'Chopp', quantidade: 400, receita: 4800, custo: 1200 },
      { nome: 'Heineken', quantidade: 300, receita: 3600, custo: 1650 },
      { nome: 'Gin', quantidade: 40, receita: 1120, custo: 200 },
      { nome: 'Vinho', quantidade: 10, receita: 400, custo: 330 },
    ])
    expect(Object.fromEntries(g.map((x) => [x.nome, x.grupo]))).toEqual({ Chopp: 'destaque', Heineken: 'giro', Gin: 'oportunidade', Vinho: 'rever' })
    const abc = curvaAbc([{ nome: 'a', receita: 70 }, { nome: 'b', receita: 15 }, { nome: 'c', receita: 10 }, { nome: 'd', receita: 5 }])
    expect(abc.map((x) => x.classe).join('')).toBe('AABC') // o item que cruza os 80% ainda é A
    expect(conferencia(200, 1500, 600, 0, 1080)).toEqual({ esperado: 1100, diferenca: -20 })
  })
})
