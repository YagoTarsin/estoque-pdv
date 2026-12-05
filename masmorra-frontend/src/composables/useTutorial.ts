import { nextTick, ref } from 'vue'
import type { Destaque } from '@/components/comum/JanelaTutorial.vue'

/**
 * Estado de um tutorial numa tela: aberto, passo atual e o "Mostrar na tela". Enquanto o destaque aponta o elemento de
 * verdade, o tutorial fica fechado e guarda o passo; "Voltar ao tutorial" reabre no mesmo lugar.
 * `antesDeMostrar` deixa a tela preparar o que o destaque precisa (trocar de aba, por exemplo).
 */
export function useTutorial(antesDeMostrar?: (d: Destaque) => void | Promise<void>) {
  const aberto = ref(false)
  const passo = ref(0)
  const destaque = ref<Destaque | null>(null)

  function abrir() {
    aberto.value = true
  }
  async function mostrar(d: Destaque) {
    aberto.value = false
    await antesDeMostrar?.(d)
    await nextTick()
    destaque.value = d
  }
  function voltar() {
    destaque.value = null
    aberto.value = true
  }
  return { aberto, passo, destaque, abrir, mostrar, voltar }
}
