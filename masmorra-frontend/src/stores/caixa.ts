import { defineStore } from 'pinia'
import { ref } from 'vue'
import { caixaApi, type CaixaDetalhe } from '@/services/caixa/caixa'

/** Caixa aberto (um por bar, o mesmo para todos os terminais). Recarrega a cada 30 s e depois de cada ação. */
export const useCaixaStore = defineStore('caixa', () => {
  const atual = ref<CaixaDetalhe | null>(null)
  const carregado = ref(false)
  let timer: number | undefined

  async function recarregar() {
    try {
      atual.value = await caixaApi.atual()
    } catch {
      /* sem rede: mantém o último estado */
    } finally {
      carregado.value = true
    }
  }

  function iniciar() {
    void recarregar()
    window.clearInterval(timer)
    timer = window.setInterval(recarregar, 30_000)
  }

  function parar() {
    window.clearInterval(timer)
  }

  return { atual, carregado, recarregar, iniciar, parar }
})
