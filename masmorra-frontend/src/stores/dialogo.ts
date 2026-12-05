import { defineStore } from 'pinia'
import { ref } from 'vue'

/** Caixas de mensagem do app antigo (confirmar / informar / pedir texto), com Promise. Desenhadas por DialogoGlobal.vue. */
export interface Dialogo {
  tipo: 'confirmar' | 'informar' | 'texto'
  titulo: string
  mensagem: string
  rotulo?: string
  placeholder?: string
  textoOk?: string
  responder: (valor: boolean | string | null) => void
}

export const useDialogoStore = defineStore('dialogo', () => {
  const fila = ref<Dialogo[]>([])

  function abrir(d: Omit<Dialogo, 'responder'>) {
    return new Promise<boolean | string | null>((resolve) => {
      const item: Dialogo = {
        ...d,
        responder: (v) => {
          fila.value = fila.value.filter((x) => x !== item)
          resolve(v)
        },
      }
      fila.value = [...fila.value, item]
    })
  }

  return {
    fila,
    /** "Não" / "Sim". */
    confirmar: (titulo: string, mensagem: string) => abrir({ tipo: 'confirmar', titulo, mensagem }).then((v) => v === true),
    /** Só "OK". */
    informar: (titulo: string, mensagem: string) => abrir({ tipo: 'informar', titulo, mensagem }).then(() => undefined),
    /** Campo de texto; null se cancelar. */
    pedirTexto: (titulo: string, rotulo: string, placeholder = '', textoOk = 'Salvar') =>
      abrir({ tipo: 'texto', titulo, mensagem: '', rotulo, placeholder, textoOk }).then((v) => (typeof v === 'string' ? v : null)),
  }
})
