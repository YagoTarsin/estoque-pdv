import type { Periodo } from '@/services/financeiro/financeiro'

/** Atalhos de período do topo de Finanças. */
export type Atalho = 'hoje' | '7d' | '30d' | 'mes' | 'mes-passado' | 'personalizado'

export const ATALHOS: { id: Atalho; nome: string; curto: string }[] = [
  { id: 'hoje', nome: 'Hoje', curto: 'Hoje' },
  { id: '7d', nome: 'Últimos 7 dias', curto: '7 dias' },
  { id: '30d', nome: 'Últimos 30 dias', curto: '30 dias' },
  { id: 'mes', nome: 'Este mês', curto: 'Este mês' },
  { id: 'mes-passado', nome: 'Mês passado', curto: 'Mês passado' },
  { id: 'personalizado', nome: 'Escolher datas', curto: 'Datas' },
]

export interface Intervalo {
  atual: Periodo
  anterior: Periodo
  /** "comparado com ..." */
  comparacao: string
  /** mês (AAAA-MM) usado no cartão da meta */
  mes: string
  /** dias do período (para médias) */
  dias: number
}

const DIA = 86_400_000
const MESES = ['janeiro', 'fevereiro', 'março', 'abril', 'maio', 'junho', 'julho', 'agosto', 'setembro', 'outubro', 'novembro', 'dezembro']

function inicioDoDia(d: Date) {
  const x = new Date(d)
  x.setHours(0, 0, 0, 0)
  return x
}
function somaDias(d: Date, n: number) {
  const x = new Date(d)
  x.setDate(x.getDate() + n)
  return x
}
function somaMeses(d: Date, n: number) {
  const x = new Date(d)
  const dia = x.getDate()
  x.setDate(1)
  x.setMonth(x.getMonth() + n)
  const ultimo = new Date(x.getFullYear(), x.getMonth() + 1, 0).getDate()
  x.setDate(Math.min(dia, ultimo))
  return x
}
function iso(p: { de: Date; ate: Date }): Periodo {
  return { de: p.de.toISOString(), ate: p.ate.toISOString() }
}
export function chaveMes(d: Date) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
}
export function nomeMes(chave: string) {
  const [a, m] = chave.split('-').map(Number)
  return `${MESES[m - 1]} de ${a}`
}
/** "2026-12-04" → Date local 00:00 */
export function dataLocal(texto: string) {
  const [a, m, d] = texto.split('-').map(Number)
  return new Date(a, m - 1, d)
}
export function textoData(d: Date) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/**
 * Período escolhido + o período anterior do mesmo tamanho, para comparar.
 * "Este mês" compara com o mês passado até o mesmo dia; "Hoje" com ontem até a mesma hora.
 */
export function intervalo(atalho: Atalho, de?: string, ate?: string, agora = new Date()): Intervalo {
  const hoje = inicioDoDia(agora)
  const fim = new Date(agora.getTime() + 60_000)
  switch (atalho) {
    case 'hoje':
      return { atual: iso({ de: hoje, ate: fim }), anterior: iso({ de: somaDias(hoje, -1), ate: new Date(fim.getTime() - DIA) }), comparacao: 'ontem até esta hora', mes: chaveMes(hoje), dias: 1 }
    case '7d':
    case '30d': {
      const n = atalho === '7d' ? 7 : 30
      const ini = somaDias(hoje, -(n - 1))
      return { atual: iso({ de: ini, ate: fim }), anterior: iso({ de: somaDias(ini, -n), ate: new Date(fim.getTime() - n * DIA) }), comparacao: `${n} dias anteriores`, mes: chaveMes(hoje), dias: n }
    }
    case 'mes': {
      const ini = new Date(hoje.getFullYear(), hoje.getMonth(), 1)
      const antIni = somaMeses(ini, -1)
      const antFim = new Date(Math.min(somaMeses(fim, -1).getTime(), ini.getTime()))
      return { atual: iso({ de: ini, ate: fim }), anterior: iso({ de: antIni, ate: antFim }), comparacao: 'mesmo período do mês passado', mes: chaveMes(hoje), dias: hoje.getDate() }
    }
    case 'mes-passado': {
      const fimMes = new Date(hoje.getFullYear(), hoje.getMonth(), 1)
      const ini = somaMeses(fimMes, -1)
      return { atual: iso({ de: ini, ate: fimMes }), anterior: iso({ de: somaMeses(ini, -1), ate: ini }), comparacao: 'mês anterior', mes: chaveMes(ini), dias: Math.round((fimMes.getTime() - ini.getTime()) / DIA) }
    }
    case 'personalizado': {
      const ini = de ? dataLocal(de) : hoje
      const ultimo = ate ? dataLocal(ate) : ini
      const a = ini <= ultimo ? ini : ultimo
      const b = somaDias(ini <= ultimo ? ultimo : ini, 1)
      const n = Math.max(1, Math.round((b.getTime() - a.getTime()) / DIA))
      return { atual: iso({ de: a, ate: b }), anterior: iso({ de: somaDias(a, -n), ate: a }), comparacao: `${n} ${n === 1 ? 'dia anterior' : 'dias anteriores'}`, mes: chaveMes(somaDias(b, -1)), dias: n }
    }
  }
}

/** Variação % de {@code atual} sobre {@code anterior}; nula quando não há base. */
export function variacao(atual: number, anterior: number): number | null {
  if (!anterior) return null
  return ((atual - anterior) / Math.abs(anterior)) * 100
}

export const DIAS_SEMANA = ['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom']
export const DIAS_SEMANA_LONGO = ['segunda', 'terça', 'quarta', 'quinta', 'sexta', 'sábado', 'domingo']
