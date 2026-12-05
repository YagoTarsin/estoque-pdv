<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { estoqueApi, type Chopp } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import { fila, litros, litrosCurto, torneira } from './chopp'

/** Lançar barris que chegaram (no padrão do chopp) e tirar da fila um barril lançado por engano. */
const props = defineProps<{ chopp: Chopp }>()
const emit = defineEmits<{ fechar: []; feito: [] }>()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()

const quantidade = ref(1)
const volume = ref(litrosCurto(props.chopp.barrilVolumeMl))
const custo = ref(paraCampo(props.chopp.barrilCusto))
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const vaiParaTorneira = computed(() => !torneira(props.chopp))
const total = computed(() => {
  const v = lerNumero(volume.value) ?? 0
  const c = lerNumero(custo.value) ?? 0
  return { litros: v * quantidade.value, custo: c * quantidade.value, porLitro: v ? c / v : 0 }
})
const removiveis = computed(() => fila(props.chopp).filter((b) => b.situacao === 'CHEIO' && b.vendidoMl === 0))

async function salvar() {
  erros.value = {}
  const v = lerNumero(volume.value)
  if (!v || v <= 0) erros.value.volumeMl = 'Informe os litros do barril.'
  if (lerNumero(custo.value) === null) erros.value.custo = 'Informe quanto custou cada barril.'
  if (Object.keys(erros.value).length) return
  salvando.value = true
  try {
    await estoqueApi.adicionarBarris(props.chopp.id, { quantidade: quantidade.value, volumeMl: Math.round(v! * 1000), custo: lerNumero(custo.value) })
    aviso.sucesso(quantidade.value === 1 ? 'Barril lançado' : `${quantidade.value} barris lançados`)
    emit('feito')
    emit('fechar')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function remover(id: string, numero: number, volumeMl: number) {
  if (!(await dialogo.confirmar('Remover barril', `Tirar o barril nº ${numero} da fila? Os ${litrosCurto(volumeMl)} L saem do estoque. Use só para barril lançado por engano.`))) return
  try {
    await estoqueApi.removerBarril(id)
    aviso.sucesso(`Barril nº ${numero} removido`)
    emit('feito')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
</script>

<template>
  <ModalBase titulo="Lançar barris" :subtitulo="chopp.nome" largura="460px" @fechar="emit('fechar')">
    <form class="form-aj numeros" @submit.prevent="salvar">
      <div class="campo">
        <span class="campo-rotulo">Quantos barris chegaram</span>
        <div class="passo">
          <button type="button" aria-label="Menos um" :disabled="quantidade <= 1" @click="quantidade--">−</button>
          <output aria-live="polite">{{ quantidade }}</output>
          <button type="button" aria-label="Mais um" :disabled="quantidade >= 20" @click="quantidade++">+</button>
        </div>
      </div>
      <div class="duas-aj">
        <label class="campo">
          <span class="campo-rotulo">Litros de cada</span>
          <input v-model="volume" class="entrada grande" inputmode="decimal" :aria-invalid="!!erros.volumeMl" />
          <span v-if="erros.volumeMl" class="campo-erro">{{ erros.volumeMl }}</span>
        </label>
        <label class="campo">
          <span class="campo-rotulo">Custo de cada</span>
          <input v-model="custo" v-dinheiro class="entrada grande" :aria-invalid="!!erros.custo" />
          <span v-if="erros.custo" class="campo-erro">{{ erros.custo }}</span>
        </label>
      </div>
      <p class="explica">
        {{ litros(total.litros * 1000) }} L entram no estoque por {{ moeda(total.custo) }} ({{ moeda(total.porLitro) }} o litro).
        {{ vaiParaTorneira ? 'O primeiro já vai para a torneira; os outros entram na fila.' : 'Eles entram no fim da fila.' }}
      </p>
      <span v-if="erros.numero || erros.quantidade" class="campo-erro">{{ erros.numero || erros.quantidade }}</span>

      <div v-if="removiveis.length" class="bloco">
        <h3>Na fila</h3>
        <ul class="lista-aj">
          <li v-for="b in removiveis" :key="b.id" class="linha-aj">
            <span class="texto-aj"><strong>Barril nº {{ b.numero }}</strong><small>cheio, {{ litrosCurto(b.volumeMl) }} L · {{ moeda(b.custo) }}</small></span>
            <button type="button" class="icone-aj perigo" :aria-label="`Remover o barril nº ${b.numero}`" title="Lançado por engano" @click="remover(b.id, b.numero, b.volumeMl)">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
            </button>
          </li>
        </ul>
      </div>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">{{ quantidade === 1 ? 'Lançar barril' : `Lançar ${quantidade} barris` }}</button>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="./dialogos.css"></style>
