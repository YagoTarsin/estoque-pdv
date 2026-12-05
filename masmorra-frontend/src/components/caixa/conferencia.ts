import { moeda } from '@/utils/formatacao'

/** Resultado da conferência (contado − esperado) como o operador lê: OK, Falta R$ x, Sobra R$ x. */
export function textoDiferenca(d: number | null | undefined): string {
  if (d === null || d === undefined) return ''
  return d > 0 ? `Sobra ${moeda(d)}` : d < 0 ? `Falta ${moeda(-d)}` : 'Confere'
}

export function classeDiferenca(d: number | null | undefined): '' | 'ok' | 'sobra' | 'falta' {
  if (d === null || d === undefined) return ''
  return d === 0 ? 'ok' : d > 0 ? 'sobra' : 'falta'
}

export const centavos = (v: number) => Math.round(v * 100) / 100
