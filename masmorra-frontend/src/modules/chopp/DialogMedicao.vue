<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { estoqueApi, type Barril, type Chopp } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { lerNumero } from '@/utils/formatacao'
import { litros, litrosCurto, pct } from './chopp'

/**
 * Medir o barril no meio: quantos litros restam (de olho, pela régua) ou o peso na balança (com o peso do barril
 * vazio cadastrado). Mostra na hora o desperdício até ali: o que saiu de verdade contra os copos vendidos.
 */
const props = defineProps<{ chopp: Chopp; barril: Barril }>()
const emit = defineEmits<{ fechar: []; feito: [] }>()
const aviso = useAvisoStore()

const por = ref<'litros' | 'peso'>(props.chopp.taraKg !== null ? 'peso' : 'litros')
const valor = ref('')
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

/** Litros que restam pelo que foi digitado (peso: tira o barril vazio e divide pela densidade do chopp, 1,01). */
const restanteMl = computed(() => {
  const n = lerNumero(valor.value)
  if (n === null || n < 0) return null
  if (por.value === 'litros') return n * 1000
  return Math.max(0, n - (props.chopp.taraKg ?? 0)) / 1.01 * 1000
})
const parcial = computed(() => {
  const r = restanteMl.value
  if (r === null || r > props.barril.volumeMl) return null
  const consumido = props.barril.volumeMl - r
  const desperdicio = consumido - props.barril.vendidoMl
  return { consumido, desperdicio, rendimento: consumido > 0 ? (props.barril.vendidoMl / consumido) * 100 : null }
})

async function salvar() {
  erros.value = {}
  const n = lerNumero(valor.value)
  if (n === null || n < 0) {
    erros.value.valor = por.value === 'peso' ? 'Informe o peso na balança.' : 'Informe quantos litros restam.'
    return
  }
  salvando.value = true
  try {
    await estoqueApi.medir(props.barril.id, por.value === 'peso' ? { pesoKg: n } : { restanteMl: Math.round(n * 1000) })
    aviso.sucesso('Medição registrada')
    emit('feito')
    emit('fechar')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase titulo="Medir o barril" :subtitulo="`${chopp.nome} · barril nº ${barril.numero} (${litrosCurto(barril.volumeMl)} L)`" largura="460px" @fechar="emit('fechar')">
    <form class="form-aj numeros" @submit.prevent="salvar">
      <div v-if="chopp.taraKg !== null" class="seg largo" role="radiogroup" aria-label="Medir por">
        <button type="button" :class="{ ativa: por === 'peso' }" @click="por = 'peso'">Pesar na balança</button>
        <button type="button" :class="{ ativa: por === 'litros' }" @click="por = 'litros'">Informar litros</button>
      </div>
      <label class="campo">
        <span class="campo-rotulo">{{ por === 'peso' ? 'Peso do barril (kg)' : 'Litros que restam' }}</span>
        <input v-model="valor" class="entrada grande" inputmode="decimal" autofocus :placeholder="por === 'peso' ? 'Ex.: 38,5' : 'Ex.: 22'" :aria-invalid="!!(erros.valor || erros.restanteMl || erros.pesoKg)" />
        <span v-if="erros.valor || erros.restanteMl || erros.pesoKg" class="campo-erro">{{ erros.valor || erros.restanteMl || erros.pesoKg }}</span>
      </label>
      <p v-if="por === 'peso'" class="explica">O barril vazio pesa {{ String(chopp.taraKg).replace('.', ',') }} kg; o resto é chopp.</p>
      <p v-else-if="chopp.taraKg === null" class="explica">Para medir pesando, cadastre o peso do barril vazio no chopp.</p>

      <div v-if="parcial" class="previa">
        <p><b>{{ litros(restanteMl) }} L</b> no barril</p>
        <p>Saíram {{ litros(parcial.consumido) }} L e os copos vendidos somam {{ litros(barril.vendidoMl) }} L.</p>
        <p v-if="parcial.desperdicio > 0">Até aqui, <b>{{ litros(parcial.desperdicio) }} L</b> não viraram copo ({{ pct(parcial.rendimento) }} de rendimento; o normal é {{ pct(100 - chopp.perdaPct) }}).</p>
        <p v-else>Até aqui, nada além dos copos vendidos.</p>
      </div>
      <p v-else-if="restanteMl !== null" class="campo-erro">Dá mais do que cabe no barril ({{ litrosCurto(barril.volumeMl) }} L).</p>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">Registrar medição</button>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="./dialogos.css"></style>
<style scoped>
.previa {
  display: grid;
  gap: 4px;
  padding: 14px;
  border-radius: var(--raio-m);
  background: var(--cor-carrinho);
  font-size: 13.5px;
  color: var(--cor-texto-apagado);
}
.previa p {
  margin: 0;
  line-height: 1.45;
}
.previa b {
  color: var(--cor-texto);
}
</style>
