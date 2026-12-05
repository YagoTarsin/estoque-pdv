import { onBeforeUnmount, ref } from 'vue'

/** Largura em que o painel passa para o layout de celular (barra inferior, telas cheias). Igual às @media (max-width: 700px). */
export const CONSULTA_CELULAR = '(max-width: 700px)'

export function ehCelular(): boolean {
  return typeof window !== 'undefined' && !!window.matchMedia?.(CONSULTA_CELULAR).matches
}

/** `true` enquanto a tela estiver no tamanho de celular; acompanha rotação e redimensionamento. */
export function useCelular() {
  const celular = ref(ehCelular())
  const mq = typeof window !== 'undefined' ? window.matchMedia?.(CONSULTA_CELULAR) : undefined
  const mudou = (e: MediaQueryListEvent) => (celular.value = e.matches)
  mq?.addEventListener?.('change', mudou)
  onBeforeUnmount(() => mq?.removeEventListener?.('change', mudou))
  return celular
}
