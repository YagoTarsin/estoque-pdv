<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { financeiroApi, NOMES_DESPESA, type Despesa } from '@/services/financeiro/financeiro'
import { useAvisoStore } from '@/stores/aviso'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import { dataLocal, textoData } from './periodo'

/** Nova conta a pagar / despesa, ou editar uma. Compra de mercadoria não entra aqui: vai pela entrada de estoque. */
const props = defineProps<{ despesa?: Despesa | null }>()
const emit = defineEmits<{ fechar: []; salvo: [] }>()
const aviso = useAvisoStore()

const CATEGORIAS = [
  { id: 'FIXO', dica: 'Aluguel, luz, internet' },
  { id: 'SALARIO', dica: 'Folha, diárias, comissões' },
  { id: 'VARIAVEL', dica: 'Gelo, limpeza, taxas' },
  { id: 'OUTRO', dica: 'Manutenção, música' },
] as const

const hoje = textoData(new Date())
const editando = !!props.despesa
const f = ref({
  descricao: props.despesa?.descricao ?? '',
  categoria: props.despesa?.categoria ?? 'FIXO',
  valor: props.despesa ? paraCampo(props.despesa.valor) : '',
  pago: props.despesa ? props.despesa.situacao === 'PAGA' : false,
  data: props.despesa?.vencimento ?? hoje,
  recorrente: props.despesa?.recorrente ?? false,
  observacao: props.despesa?.observacao ?? '',
})
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const rotuloData = computed(() => (f.value.pago && !editando ? 'Pago em' : 'Vencimento'))
const dataTexto = computed(() => {
  if (!f.value.data) return ''
  const d = dataLocal(f.value.data)
  const dias = Math.round((d.getTime() - dataLocal(hoje).getTime()) / 86_400_000)
  if (dias === 0) return 'hoje'
  if (dias === 1) return 'amanhã'
  if (dias === -1) return 'ontem'
  return dias > 0 ? `daqui a ${dias} dias` : `há ${-dias} dias`
})

async function salvar() {
  erros.value = {}
  const valor = lerNumero(f.value.valor) ?? 0
  if (!f.value.descricao.trim()) erros.value.descricao = 'Informe a descrição.'
  if (!valor) erros.value.valor = 'Informe o valor.'
  if (!f.value.data) erros.value.data = 'Informe a data.'
  if (Object.keys(erros.value).length) return
  salvando.value = true
  try {
    if (editando) {
      await financeiroApi.editarDespesa(props.despesa!.id, {
        descricao: f.value.descricao, categoria: f.value.categoria, valor, vencimento: f.value.data,
        recorrente: f.value.recorrente, observacao: f.value.observacao || null, version: props.despesa!.version,
      })
      aviso.sucesso('Conta atualizada')
    } else {
      const quando = dataLocal(f.value.data)
      quando.setHours(12)
      await financeiroApi.criarDespesa({
        descricao: f.value.descricao, categoria: f.value.categoria, valor, vencimento: f.value.data, pago: f.value.pago,
        ocorridaEm: f.value.pago ? (f.value.data === hoje ? new Date().toISOString() : quando.toISOString()) : undefined,
        recorrente: f.value.recorrente, observacao: f.value.observacao || null,
      })
      aviso.sucesso(f.value.pago ? 'Despesa lançada' : 'Conta a pagar cadastrada')
    }
    emit('salvo')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (erros.value.vencimento) erros.value.data = erros.value.vencimento
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase :titulo="editando ? 'Editar conta' : 'Nova conta a pagar'" largura="560px" @fechar="emit('fechar')">
    <form class="form-despesa" @submit.prevent="salvar">
      <div v-if="!editando" class="situacao" role="radiogroup" aria-label="Situação">
        <button type="button" role="radio" :aria-checked="!f.pago" :class="{ ativa: !f.pago }" @click="f.pago = false">
          <strong>A pagar</strong><small>Fica na lista até você pagar</small>
        </button>
        <button type="button" role="radio" :aria-checked="f.pago" :class="{ ativa: f.pago }" @click="f.pago = true; f.data = f.data > hoje ? hoje : f.data">
          <strong>Já paguei</strong><small>Entra direto no resultado</small>
        </button>
      </div>

      <label class="campo">
        <span class="campo-rotulo">Descrição</span>
        <input v-model="f.descricao" class="entrada grande" maxlength="200" placeholder="Ex.: Aluguel do salão" autocomplete="off" :aria-invalid="!!erros.descricao" autofocus />
        <span class="campo-erro">{{ erros.descricao }}</span>
      </label>

      <div class="duas">
        <label class="campo">
          <span class="campo-rotulo">Valor</span>
          <input v-model="f.valor" v-dinheiro class="entrada grande" :aria-invalid="!!erros.valor" />
          <span class="campo-erro">{{ erros.valor }}</span>
        </label>
        <label class="campo">
          <span class="campo-rotulo">{{ rotuloData }} <i v-if="dataTexto">· {{ dataTexto }}</i></span>
          <input v-model="f.data" type="date" class="entrada grande" :max="f.pago && !editando ? hoje : undefined" :aria-invalid="!!erros.data" />
          <span class="campo-erro">{{ erros.data }}</span>
        </label>
      </div>

      <div class="campo">
        <span class="campo-rotulo">Tipo</span>
        <div class="categorias" role="radiogroup" aria-label="Tipo de despesa">
          <button v-for="c in CATEGORIAS" :key="c.id" type="button" role="radio" :aria-checked="f.categoria === c.id" :class="{ ativa: f.categoria === c.id }" @click="f.categoria = c.id">
            <strong>{{ NOMES_DESPESA[c.id] }}</strong>
            <small>{{ c.dica }}</small>
          </button>
        </div>
      </div>

      <label class="repetir">
        <input v-model="f.recorrente" type="checkbox" />
        <span class="chave" aria-hidden="true"><i /></span>
        <span>
          <strong>Repetir todo mês</strong>
          <small>Ao pagar, a do mês seguinte já fica na lista (aluguel, salário, internet)</small>
        </span>
      </label>

      <label class="campo">
        <span class="campo-rotulo">Observação <i>(opcional)</i></span>
        <input v-model="f.observacao" class="entrada" maxlength="200" placeholder="Ex.: boleto, nota fiscal, fornecedor" autocomplete="off" />
      </label>

      <p class="nota">Compra de bebida e mercadoria não é despesa: lance pela <b>entrada de estoque</b> — ela vira custo quando o item é vendido.</p>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">{{ editando ? 'Salvar' : f.pago ? `Lançar ${f.valor ? moeda(lerNumero(f.valor)) : ''}` : 'Cadastrar conta' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.form-despesa {
  display: grid;
  gap: 16px;
}
.situacao,
.categorias {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}
.categorias {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}
.situacao button,
.categorias button {
  display: grid;
  gap: 2px;
  padding: 10px 12px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.situacao strong,
.categorias strong {
  font-size: 14px;
}
.situacao small,
.categorias small {
  font-size: 11px;
  line-height: 1.3;
  opacity: 0.7;
}
.situacao .ativa,
.categorias .ativa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.campo {
  display: grid;
  align-content: start;
  gap: 6px;
}
.campo-rotulo i {
  font-style: normal;
  font-weight: 400;
  text-transform: none;
}
.entrada.grande {
  height: 48px;
  font-size: 16px;
  font-weight: 600;
}
.duas {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.repetir {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 14px;
  border-radius: var(--raio-m);
  background: var(--cor-carrinho);
  cursor: pointer;
}
.repetir input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}
.repetir > span:last-child {
  display: grid;
  gap: 2px;
}
.repetir strong {
  font-size: 14px;
}
.repetir small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.chave {
  flex: none;
  position: relative;
  width: 40px;
  height: 24px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  border: 1px solid var(--cor-linha);
  transition: background var(--transicao);
}
.chave i {
  position: absolute;
  top: 3px;
  left: 3px;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: var(--cor-texto-apagado);
  transition: transform var(--transicao), background var(--transicao);
}
.repetir input:checked + .chave {
  background: var(--cor-texto);
  border-color: var(--cor-texto);
}
.repetir input:checked + .chave i {
  transform: translateX(16px);
  background: var(--cor-fundo);
}
.repetir input:focus-visible + .chave {
  outline: 2px solid var(--cor-texto);
  outline-offset: 2px;
}
.nota {
  margin: 0;
  font-size: 12px;
  line-height: 1.45;
  color: var(--cor-texto-apagado);
}
.nota b {
  color: var(--cor-texto);
  font-weight: 600;
}
.acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .categorias {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .acao {
    min-width: 0;
  }
}
</style>
