const MOEDA = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })
const NUMERO = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 3 })
const DATA_HORA = new Intl.DateTimeFormat('pt-BR', { dateStyle: 'short', timeStyle: 'short', timeZone: 'America/Sao_Paulo' })
const HORA = new Intl.DateTimeFormat('pt-BR', { hour: '2-digit', minute: '2-digit', timeZone: 'America/Sao_Paulo' })

/** R$ 1.234,56 (o backend manda número; null/undefined vira R$ 0,00). */
export function moeda(valor: number | string | null | undefined): string {
  return MOEDA.format(Number(valor ?? 0)).replace(/ /g, ' ')
}

export function numero(valor: number | string | null | undefined): string {
  return NUMERO.format(Number(valor ?? 0))
}

export function dataHora(iso: string | null | undefined): string {
  return iso ? DATA_HORA.format(new Date(iso)) : '—'
}

const DIA_CURTO = new Intl.DateTimeFormat('pt-BR', { weekday: 'short', day: '2-digit', month: '2-digit', timeZone: 'America/Sao_Paulo' })

/** "qua., 03/12" — para listas de turnos/dias. */
export function diaCurto(iso: string | null | undefined): string {
  return iso ? DIA_CURTO.format(new Date(iso)) : '—'
}

/** "agora", "há 15 min", "há 2 h", "há 3 dias" — quanto tempo uma conta está aberta. */
export function tempoDesde(iso: string | null | undefined, agora = Date.now()): string {
  if (!iso) return ''
  const min = Math.max(0, Math.floor((agora - new Date(iso).getTime()) / 60000))
  if (min < 1) return 'agora'
  if (min < 60) return `há ${min} min`
  const h = Math.floor(min / 60)
  if (h < 24) return `há ${h} h`
  const d = Math.floor(h / 24)
  return `há ${d} ${d === 1 ? 'dia' : 'dias'}`
}

export function hora(iso: string | null | undefined): string {
  return iso ? HORA.format(new Date(iso)) : '--:--'
}

/** "12,5" ou "12.5" -> 12.5 (campo de dinheiro/quantidade digitado no padrão brasileiro). */
/** Número → texto de campo de dinheiro ("1.500,00"); o campo com v-dinheiro mostra com "R$". */
export function paraCampo(v: number | null | undefined, casas = 2): string {
  if (v === null || v === undefined || !Number.isFinite(v)) return ''
  return v.toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: casas })
}

export function lerNumero(texto: string | number | null | undefined): number | null {
  if (texto === null || texto === undefined) return null
  if (typeof texto === 'number') return Number.isFinite(texto) ? texto : null
  const limpo = texto.trim().replace(/\s/g, '').replace(/^R\$/, '')
  if (!limpo) return null
  const normalizado = limpo.includes(',') ? limpo.replace(/\./g, '').replace(',', '.') : limpo
  const n = Number(normalizado)
  return Number.isFinite(n) ? n : null
}

/** Telefone para exibir: "(21) 98765-4321". Fora de 10/11 dígitos, devolve como veio. */
export function telefoneTexto(valor: string | null | undefined): string {
  const d = (valor ?? '').replace(/\D/g, '')
  if (d.length === 11) return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`
  if (d.length === 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`
  return valor ?? ''
}

/** Máscara de telefone enquanto digita: (21) 9876-5432 → (21) 98765-4321. */
export function mascaraTelefone(valor: string): string {
  const d = valor.replace(/\D/g, '').slice(0, 11)
  if (!d) return ''
  if (d.length <= 2) return `(${d}`
  if (d.length <= 6) return `(${d.slice(0, 2)}) ${d.slice(2)}`
  if (d.length <= 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`
  return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`
}

/** Máscara de CPF enquanto digita: 123.456.789-01. */
export function mascaraCpf(valor: string): string {
  const d = valor.replace(/\D/g, '').slice(0, 11)
  return d.replace(/(\d{3})(\d)/, '$1.$2').replace(/(\d{3})(\d)/, '$1.$2').replace(/(\d{3})(\d{1,2})$/, '$1-$2')
}
