import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import logoPadrao from '@/assets/img/logo.png'
import { marcaApi, type Marca } from '@/services/config/marca'
import { urlFoto } from '@/services/estoque/estoque'

/** Logotipo do bar (Configurações → Modificar logotipo). Sem logotipo enviado, usa o padrão do sistema. */
export const useMarcaStore = defineStore('marca', () => {
  const marca = ref<Marca | null>(null)
  const logo = computed(() => urlFoto(marca.value?.logoKey) ?? logoPadrao)

  async function carregar() {
    try {
      marca.value = await marcaApi.buscar()
    } catch {
      /* sem API: fica o logotipo padrão */
    }
  }

  return { marca, logo, carregar }
})
