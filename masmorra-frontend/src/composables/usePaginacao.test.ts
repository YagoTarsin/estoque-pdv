import { describe, expect, it } from 'vitest'
import { nextTick, ref } from 'vue'
import { usePaginacao } from './usePaginacao'

describe('paginação de 20', () => {
  it('fatia a lista e volta à página 1 quando o filtro muda', async () => {
    const lista = ref(Array.from({ length: 45 }, (_, i) => i + 1))
    const busca = ref('')
    const p = usePaginacao(lista, [busca])
    expect(p.paginas.value).toBe(3)
    expect(p.itens.value).toHaveLength(20)
    p.pagina.value = 3
    expect(p.itens.value).toEqual([41, 42, 43, 44, 45])
    expect([p.de.value, p.ate.value]).toEqual([41, 45])
    busca.value = 'x'
    await nextTick()
    expect(p.pagina.value).toBe(1)
  })

  it('mantém a página quando a lista recarrega e corrige se ela sumir', async () => {
    const lista = ref(Array.from({ length: 45 }, (_, i) => i))
    const p = usePaginacao(lista)
    p.pagina.value = 2
    lista.value = [...lista.value]
    await nextTick()
    expect(p.pagina.value).toBe(2)
    lista.value = lista.value.slice(0, 10)
    await nextTick()
    expect(p.pagina.value).toBe(1)
  })
})
