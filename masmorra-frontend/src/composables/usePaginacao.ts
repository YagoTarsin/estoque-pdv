import { computed, ref, watch, type Ref, type WatchSource } from 'vue'

export const POR_PAGINA = 20

/**
 * Paginação no cliente: devolve só a página atual da lista. Volta à página 1 quando um dos `reiniciarCom` muda (busca,
 * filtro, categoria); quando a lista só é recarregada (ex.: depois de uma venda) mantém a página, só corrigindo se ela sumiu.
 */
export function usePaginacao<T>(lista: Ref<T[]>, reiniciarCom: WatchSource[] = [], tamanho = POR_PAGINA) {
  const pagina = ref(1)
  const paginas = computed(() => Math.max(1, Math.ceil(lista.value.length / tamanho)))
  const itens = computed(() => lista.value.slice((pagina.value - 1) * tamanho, pagina.value * tamanho))
  const de = computed(() => (lista.value.length ? (pagina.value - 1) * tamanho + 1 : 0))
  const ate = computed(() => Math.min(pagina.value * tamanho, lista.value.length))
  const total = computed(() => lista.value.length)
  if (reiniciarCom.length) watch(reiniciarCom, () => (pagina.value = 1))
  watch(paginas, (n) => {
    if (pagina.value > n) pagina.value = n
  })
  return { pagina, paginas, itens, de, ate, total }
}
