import type { Avaliacao, Barril, Chopp } from '@/services/estoque/estoque'

const L1 = new Intl.NumberFormat('pt-BR', { minimumFractionDigits: 1, maximumFractionDigits: 1 })
const L0 = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 1 })

/** 33450 → "33,5" (litros com 1 casa). */
export function litros(ml: number | null | undefined): string {
  return L1.format((ml ?? 0) / 1000)
}

/** 50000 → "50" ; 30500 → "30,5" (volume de barril, sem casa quando é inteiro). */
export function litrosCurto(ml: number | null | undefined): string {
  return L0.format((ml ?? 0) / 1000)
}

export function pct(v: number | null | undefined): string {
  return v === null || v === undefined ? '—' : `${L1.format(v)}%`
}

export const torneira = (c: Chopp): Barril | null => c.barris.find((b) => b.situacao === 'NA_TORNEIRA') ?? null
export const fila = (c: Chopp): Barril[] => c.barris.filter((b) => b.situacao !== 'NA_TORNEIRA')

/** Como cada fechamento aparece (rótulo + tom para o chip; o tom nunca vai sozinho, sempre com o texto). */
export const AVALIACAO: Record<Avaliacao, { rotulo: string; tom: 'ok' | 'alerta' | 'perigo' | 'neutro'; explica: string }> = {
  NORMAL: { rotulo: 'Dentro do normal', tom: 'ok', explica: 'O que não virou copo ficou dentro da perda normal de espuma e limpeza.' },
  ACIMA: { rotulo: 'Acima do normal', tom: 'alerta', explica: 'Saiu mais chopp do barril do que os copos vendidos explicam.' },
  PROBLEMA: { rotulo: 'Problema', tom: 'perigo', explica: 'O barril deu problema: o que sobrou entra como desperdício.' },
  SOBROU: { rotulo: 'Vendeu além do volume', tom: 'alerta', explica: 'Os copos somam mais do que cabia no barril: copo servido abaixo da medida ou barril maior que o cadastrado.' },
  RETIRADO: { rotulo: 'Na reserva', tom: 'neutro', explica: 'O barril saiu da torneira com chopp dentro e volta depois.' },
  SEM_META: { rotulo: 'Sistema antigo', tom: 'neutro', explica: 'Trocado antes do controle de desperdício.' },
}

/** Dias e horas desde a abertura: "há 2 dias". */
export function aberto(iso: string | null): string {
  if (!iso) return ''
  const h = Math.floor((Date.now() - new Date(iso).getTime()) / 3600000)
  if (h < 1) return 'agora há pouco'
  if (h < 24) return `há ${h} h`
  const d = Math.floor(h / 24)
  return `há ${d} ${d === 1 ? 'dia' : 'dias'}`
}

/** Valor para <input type="datetime-local"> no fuso do navegador. */
export function paraLocal(d: Date): string {
  const z = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${z(d.getMonth() + 1)}-${z(d.getDate())}T${z(d.getHours())}:${z(d.getMinutes())}`
}
