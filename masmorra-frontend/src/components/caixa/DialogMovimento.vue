<script setup lang="ts">
import { computed, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { caixaApi, type CaixaDetalhe } from '@/services/caixa/caixa'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import { centavos } from './conferencia'

/**
 * Sangria (tirar dinheiro da gaveta) ou reforço (colocar). Mostra quanto fica na gaveta depois,
 * com valores rápidos para o operador não precisar digitar.
 */
const props = defineProps<{ caixa: CaixaDetalhe }>()
const emit = defineEmits<{ fechar: []; concluido: [mensagem: string] }>()

type Tipo = 'SANGRIA' | 'REFORCO'
const tipo = ref<Tipo>('SANGRIA')
const valor = ref('')
const motivo = ref('')
const enviando = ref(false)
const erro = ref('')

const VALORES = [20, 50, 100, 200]

const naGaveta = computed(() => props.caixa.resumo.dinheiro.esperado)
const valorNum = computed(() => lerNumero(valor.value) ?? 0)
const depois = computed(() => centavos(naGaveta.value + (tipo.value === 'SANGRIA' ? -valorNum.value : valorNum.value)))
const valido = computed(() => valorNum.value > 0)

function trocarTipo(t: Tipo) {
  tipo.value = t
}

function usarValor(v: number) {
  valor.value = paraCampo(v)
}

async function registrar() {
  if (!valido.value) {
    erro.value = 'Informe o valor.'
    return
  }
  enviando.value = true
  erro.value = ''
  try {
    await caixaApi.movimentar(props.caixa.turno.id, tipo.value, valorNum.value, motivo.value.trim() || undefined)
    emit('concluido', `${tipo.value === 'SANGRIA' ? 'Sangria' : 'Reforço'} de ${moeda(valorNum.value)} registrado${tipo.value === 'SANGRIA' ? 'a' : ''}`)
  } catch (e) {
    erro.value = mensagemDeErro(e)
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <ModalBase titulo="Sangria / reforço" subtitulo="Retirar ou colocar dinheiro na gaveta" largura="580px" @fechar="emit('fechar')">
    <form class="mov numeros" @submit.prevent="registrar">
      <div class="tipos" role="radiogroup" aria-label="Tipo de movimento">
        <button type="button" role="radio" class="tipo" :class="{ ativa: tipo === 'SANGRIA' }" :aria-checked="tipo === 'SANGRIA'" @click="trocarTipo('SANGRIA')">
          <span class="ic sangria" aria-hidden="true"><svg viewBox="0 0 24 24"><path d="M12 19V5M6 11l6-6 6 6" /></svg></span>
          <span><strong>Sangria</strong><small>Tirar da gaveta</small></span>
        </button>
        <button type="button" role="radio" class="tipo" :class="{ ativa: tipo === 'REFORCO' }" :aria-checked="tipo === 'REFORCO'" @click="trocarTipo('REFORCO')">
          <span class="ic reforco" aria-hidden="true"><svg viewBox="0 0 24 24"><path d="M12 5v14M6 13l6 6 6-6" /></svg></span>
          <span><strong>Reforço</strong><small>Colocar na gaveta</small></span>
        </button>
      </div>

      <label class="rotulo" for="mov-valor">Valor</label>
      <div class="campo-valor">
        <span>R$</span>
        <input id="mov-valor" v-model="valor" v-dinheiro:numero inputmode="decimal" placeholder="0,00" autocomplete="off" autofocus />
      </div>
      <div class="chips valores">
        <button v-for="v in VALORES" :key="v" type="button" class="chip" :class="{ ativa: valorNum === v }" @click="usarValor(v)">{{ moeda(v).replace(',00', '') }}</button>
      </div>

      <div class="gaveta" :class="{ negativa: depois < 0 }">
        <div>
          <small>Na gaveta agora</small>
          <b>{{ moeda(naGaveta) }}</b>
        </div>
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M5 12h14M13 6l6 6-6 6" /></svg>
        <div class="dir">
          <small>Fica na gaveta</small>
          <b>{{ moeda(depois) }}</b>
        </div>
      </div>
      <p v-if="depois < 0" class="alerta">O valor é maior que o dinheiro esperado na gaveta. Confira antes de registrar.</p>

      <label class="rotulo" for="mov-motivo">Motivo <span class="opc">(opcional)</span></label>
      <input id="mov-motivo" v-model="motivo" class="entrada" maxlength="200" placeholder="Ex.: depósito no banco" />

      <p v-if="erro" class="erro">{{ erro }}</p>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="!valido || enviando" @click="registrar">Registrar {{ tipo === 'SANGRIA' ? 'sangria' : 'reforço' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.mov {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.tipos {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 6px;
}
.tipo {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.tipo span:last-child {
  display: grid;
  gap: 2px;
}
.tipo strong {
  font-size: 16px;
}
.tipo small {
  font-size: 12px;
  opacity: 0.7;
}
.tipo.ativa {
  background: var(--cor-texto);
  border-color: var(--cor-texto);
  color: var(--cor-fundo);
}
.ic {
  flex: none;
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 11px;
}
.ic svg {
  width: 20px;
  height: 20px;
  fill: none;
  stroke: currentColor;
  stroke-width: 2.2;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.ic.sangria {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 16%, transparent);
}
.ic.reforco {
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 16%, transparent);
}
.rotulo {
  margin-top: 4px;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.02em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.opc {
  text-transform: none;
  font-weight: 400;
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.chip {
  height: 38px;
  padding: 0 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 999px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.chip.ativa {
  border-color: var(--cor-texto);
}
.gaveta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 18px;
  border-radius: 14px;
  background: var(--cor-carrinho);
  color: var(--cor-texto-apagado);
}
.gaveta div {
  display: grid;
  gap: 2px;
}
.gaveta .dir {
  text-align: right;
}
.gaveta small {
  font-size: 12px;
}
.gaveta b {
  font-size: 18px;
  color: var(--cor-texto);
}
.gaveta .dir b {
  color: var(--cor-sucesso);
}
.gaveta.negativa .dir b {
  color: var(--cor-perigo);
}
.alerta,
.erro {
  margin: 0;
  font-size: 13px;
  color: var(--cor-perigo);
}
.acao {
  min-width: 160px;
  height: 50px;
  border-radius: 14px;
  font-size: 15px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .tipo {
    flex-direction: column;
    align-items: flex-start;
    gap: 10px;
  }
  .valores .chip {
    flex: 1 1 0;
  }
  .acao {
    min-width: 0;
  }
}
</style>
