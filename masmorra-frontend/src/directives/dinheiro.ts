import type { Directive } from 'vue'
import { lerNumero } from '@/utils/formatacao'

/**
 * Campo de dinheiro no jeito dos bancos (Pix): os dígitos entram pela direita, nos centavos.
 * Para digitar R$ 10,00: 1 → 0,01 · 0 → 0,10 · 0 → 1,00 · 0 → 10,00. Backspace tira o último dígito.
 *
 *   <input v-dinheiro v-model="preco" />            → "R$ 1.234,56"
 *   <input v-dinheiro:numero v-model="valor" />     → "1.234,56" (o "R$" já está desenhado ao lado do campo)
 *   <input v-dinheiro="4" v-model="custoPorGrama" /> → 4 casas ("R$ 0,0045")
 *   <input v-dinheiro="false" … />                   → desligado (ex.: desconto em %)
 *
 * Campo vazio fica vazio (o placeholder mostra "R$ 0,00"); digitar 0 ou apagar até o fim mostra "0,00".
 * O texto continua sendo lido com lerNumero().
 */

type Valor = boolean | number | undefined

interface Estado {
  ativo: boolean
  casas: number
  prefixo: boolean
  modoAntes: string
  aoDigitar: (e: Event) => void
  aoTeclar: (e: KeyboardEvent) => void
  aoFocar: () => void
}

const estados = new WeakMap<HTMLInputElement, Estado>()

/** Centavos (ou décimos de milésimo, com 4 casas) → "1.234,56". */
function montar(unidades: bigint, casas: number): string {
  const s = unidades.toString().padStart(casas + 1, '0')
  const inteiro = s.slice(0, s.length - casas).replace(/\B(?=(\d{3})+(?!\d))/g, '.')
  return `${inteiro},${s.slice(s.length - casas)}`
}

/**
 * Digitação estilo banco: só os dígitos contam, e o último digitado é o último centavo.
 * "1" → "0,01" · "10" → "0,10" · "1000" → "10,00" · "R$ 10,005" → "100,05". Só zeros → "0,00"; sem dígitos → "".
 */
export function formatarDigitacao(texto: string, casas = 2): string {
  const todos = texto.replace(/\D/g, '')
  if (!todos) return ''
  // só zeros (digitou "0", ou apagou até o fim) → "0,00", como nos bancos; dá para informar zero
  const digitos = todos.replace(/^0+/, '').slice(0, 15)
  return montar(digitos ? BigInt(digitos) : 0n, casas)
}

/** Valor posto pelo código (número ou texto "1.420,00", "6.5"): mostra com as casas do campo. */
export function formatarValor(texto: string, casas = 2): string {
  const n = lerNumero(texto)
  if (n === null || n < 0) return ''
  return montar(BigInt(Math.round(n * 10 ** casas)), casas)
}

function escrever(el: HTMLInputElement, est: Estado, corpo: string) {
  const novo = corpo && est.prefixo ? `R$ ${corpo}` : corpo
  if (novo === el.value) return
  el.value = novo
  if (document.activeElement === el) el.setSelectionRange(novo.length, novo.length)
  el.dispatchEvent(new Event('input', { bubbles: true }))
}

function configurar(el: HTMLInputElement, est: Estado, valor: Valor, arg: string | undefined) {
  est.ativo = valor !== false
  est.casas = typeof valor === 'number' ? valor : 2
  est.prefixo = arg !== 'numero'
  // teclado só de números no celular (não precisa de vírgula)
  el.inputMode = est.ativo ? 'numeric' : est.modoAntes
}

export const vDinheiro: Directive<HTMLInputElement, Valor> = {
  mounted(el, b) {
    const est: Estado = {
      ativo: true,
      casas: 2,
      prefixo: true,
      modoAntes: el.inputMode || 'decimal',
      aoDigitar: (e) => {
        if (!est.ativo || (e as InputEvent).isComposing) return
        escrever(el, est, formatarDigitacao(el.value, est.casas))
      },
      aoTeclar: (e) => {
        if (!est.ativo || e.ctrlKey || e.metaKey || e.altKey) return
        // vírgula e ponto não existem nesse jeito de digitar; setas não tiram o cursor do fim
        if ([',', '.', 'Decimal', 'ArrowLeft', 'Home'].includes(e.key)) e.preventDefault()
      },
      aoFocar: () => {
        if (!est.ativo) return
        // o cursor sempre no fim: os dígitos entram pela direita
        requestAnimationFrame(() => el.setSelectionRange(el.value.length, el.value.length))
      },
    }
    configurar(el, est, b.value, b.arg)
    estados.set(el, est)
    el.addEventListener('input', est.aoDigitar)
    el.addEventListener('keydown', est.aoTeclar)
    el.addEventListener('focus', est.aoFocar)
    el.addEventListener('click', est.aoFocar)
    if (est.ativo) {
      if (!el.placeholder || /^R?\$?\s*0,00$/.test(el.placeholder)) el.placeholder = est.prefixo ? 'R$ 0,00' : '0,00'
      escrever(el, est, formatarValor(el.value, est.casas))
    }
  },
  updated(el, b) {
    const est = estados.get(el)
    if (!est) return
    const estavaAtivo = est.ativo
    configurar(el, est, b.value, b.arg)
    if (!est.ativo) return
    // valor posto pelo código (ex.: "Valor exato", "Restante", "Igual ao esperado"), ou o campo acabou de ser ligado
    if (document.activeElement !== el || !estavaAtivo) escrever(el, est, formatarValor(el.value, est.casas))
  },
  beforeUnmount(el) {
    const est = estados.get(el)
    if (!est) return
    el.removeEventListener('input', est.aoDigitar)
    el.removeEventListener('keydown', est.aoTeclar)
    el.removeEventListener('focus', est.aoFocar)
    el.removeEventListener('click', est.aoFocar)
    estados.delete(el)
  },
}

declare module 'vue' {
  interface GlobalDirectives {
    vDinheiro: typeof vDinheiro
  }
}
