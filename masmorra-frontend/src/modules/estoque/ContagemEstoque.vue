<script setup lang="ts">
import { computed, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { estoqueApi, NOMES_UNIDADE, saldoTexto, type Produto, type ResultadoContagem } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { lerNumero, moeda } from '@/utils/formatacao'

/** Inventário: digita o que contou; só os preenchidos e diferentes viram ajuste (CONTAGEM). */
const props = defineProps<{ produtos: Produto[] }>()
const emit = defineEmits<{ fechar: []; salvo: [] }>()
const aviso = useAvisoStore()

const contados = ref<Record<string, string>>({})
const busca = ref('')
const resultado = ref<ResultadoContagem | null>(null)
const salvando = ref(false)

const lista = computed(() => {
  const t = busca.value.trim().toLowerCase()
  return props.produtos.filter((p) => p.tipo !== 'COMPOSTO' && (!t || p.nome.toLowerCase().includes(t)))
})
const diferencas = computed(() =>
  props.produtos.flatMap((p) => {
    const c = lerNumero(contados.value[p.id])
    return c === null || c === p.quantidade ? [] : [{ produtoId: p.id, contado: c }]
  }),
)

async function salvar() {
  if (!diferencas.value.length) return aviso.info('Nenhuma diferença para ajustar')
  salvando.value = true
  try {
    resultado.value = await estoqueApi.contagem(diferencas.value)
    emit('salvo')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase titulo="Contagem de estoque" largura="760px" @fechar="emit('fechar')">
    <div v-if="resultado" class="resultado">
      <p><strong>Contagem registrada.</strong> {{ resultado.itens }} itens ajustados · {{ resultado.faltas }} faltas · {{ resultado.sobras }} sobras.</p>
      <p>Custo das faltas (vai para Perdas como “Inventário”): <strong>{{ moeda(resultado.custoFaltas) }}</strong></p>
    </div>
    <template v-else>
      <input v-model="busca" class="entrada" placeholder="Filtrar produtos" />
      <table class="tabela contagem">
        <thead><tr><th>Produto</th><th>No sistema</th><th>Contado</th><th>Diferença</th></tr></thead>
        <tbody>
          <tr v-for="p in lista" :key="p.id">
            <td class="nome">{{ p.nome }}</td>
            <td class="apagado" data-rotulo="No sistema">{{ saldoTexto(p.quantidade, p.unidade) }}</td>
            <td data-rotulo="Contado"><input v-model="contados[p.id]" class="entrada pequena" inputmode="decimal" :placeholder="NOMES_UNIDADE[p.unidade]" :aria-label="`Quantidade contada de ${p.nome}`" /></td>
            <td data-rotulo="Diferença" class="dif">
              <template v-if="lerNumero(contados[p.id]) !== null">
                <span :class="lerNumero(contados[p.id])! < p.quantidade ? 'neg' : 'pos'">{{ saldoTexto(lerNumero(contados[p.id])! - p.quantidade, p.unidade) }}</span>
              </template>
            </td>
          </tr>
        </tbody>
      </table>
    </template>
    <template #rodape>
      <button type="button" class="btn" @click="emit('fechar')">{{ resultado ? 'Fechar' : 'Cancelar' }}</button>
      <button v-if="!resultado" type="button" class="btn btn-primario" :disabled="salvando" @click="salvar">Ajustar {{ diferencas.length }} item(ns)</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.pequena {
  width: 110px;
  min-height: 34px;
}
.neg {
  color: var(--cor-perigo);
}
.pos {
  color: var(--cor-sucesso);
}
.resultado {
  display: grid;
  gap: 6px;
}
.contagem tbody tr {
  cursor: default;
}
/* celular: cada produto vira um cartão — nome em cima; no sistema, contado e diferença lado a lado */
@media (max-width: 700px) {
  .contagem thead {
    display: none;
  }
  .contagem tr {
    display: grid;
    grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.2fr) minmax(0, 0.9fr);
    gap: 8px 10px;
    align-items: start;
    padding: 12px 2px;
    border-bottom: 1px solid var(--cor-linha);
  }
  .contagem td {
    padding: 0;
    border: 0;
  }
  .contagem .nome {
    grid-column: 1 / -1;
    font-size: 15px;
    font-weight: 600;
  }
  /* rótulo em cima, valor numa linha da altura do campo: tudo alinhado entre as três colunas */
  .contagem td[data-rotulo] {
    display: grid;
    grid-template-rows: auto 44px;
    align-items: center;
    gap: 4px;
  }
  .contagem td[data-rotulo]::before {
    content: attr(data-rotulo);
    font-size: 11px;
    font-weight: 600;
    text-transform: uppercase;
    color: var(--cor-texto-apagado);
  }
  .contagem .dif {
    justify-items: end;
  }

  .pequena {
    width: 100%;
    min-height: 44px;
    font-size: 16px;
  }
}
</style>
