import { onBeforeUnmount, onMounted, ref, type Ref } from 'vue'

/** Largura do elemento em px, atualizada quando ele muda de tamanho (gráficos desenham no tamanho real, sem esticar o texto). */
export function useLargura(el: Ref<HTMLElement | null>, inicial = 600) {
  const largura = ref(inicial)
  let obs: ResizeObserver | undefined
  onMounted(() => {
    if (!el.value) return
    largura.value = el.value.clientWidth || inicial
    obs = new ResizeObserver(([e]) => {
      largura.value = Math.round(e.contentRect.width) || largura.value
    })
    obs.observe(el.value)
  })
  onBeforeUnmount(() => obs?.disconnect())
  return largura
}
