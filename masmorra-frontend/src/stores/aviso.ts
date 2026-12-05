import { defineStore } from 'pinia'
import { ref } from 'vue'

export type TipoAviso = 'sucesso' | 'erro' | 'info'

interface Aviso {
  id: number
  texto: string
  tipo: TipoAviso
}

/** Toasts no canto da tela (ex.: "✓ Venda registrada — R$ 12,00"). Somem sozinhos. */
export const useAvisoStore = defineStore('aviso', () => {
  const avisos = ref<Aviso[]>([])
  let proximo = 1

  function mostrar(texto: string, tipo: TipoAviso = 'sucesso', duracaoMs = 2500) {
    const id = proximo++
    avisos.value.push({ id, texto, tipo })
    window.setTimeout(() => fechar(id), duracaoMs)
  }

  function fechar(id: number) {
    avisos.value = avisos.value.filter((a) => a.id !== id)
  }

  return { avisos, mostrar, fechar, sucesso: (t: string) => mostrar(t, 'sucesso'), erro: (t: string) => mostrar(t, 'erro', 4500), info: (t: string) => mostrar(t, 'info') }
})
