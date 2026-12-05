<script setup lang="ts">
import { computed, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { caixaApi, type CaixaDetalhe } from '@/services/caixa/caixa'
import { hora, lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import { centavos, classeDiferenca, textoDiferenca } from './conferencia'

/**
 * Fechamento do caixa em três conferências: contar o dinheiro da gaveta, conferir a maquininha e o Pix.
 * Cada forma mostra o esperado e o resultado na hora (confere / falta / sobra); embaixo, a diferença total.
 */
const props = defineProps<{ caixa: CaixaDetalhe }>()
const emit = defineEmits<{ fechar: []; concluido: [mensagem: string] }>()

const r = computed(() => props.caixa.resumo)
const valorTexto = (v: number) => paraCampo(v)
const contado = ref({ DINHEIRO: '', CARTAO: valorTexto(r.value.cartao.esperado), PIX: valorTexto(r.value.pix.esperado) })
const observacao = ref('')
const enviando = ref(false)
const erro = ref('')

type Forma = 'DINHEIRO' | 'CARTAO' | 'PIX'
const formas = computed(() =>
  (
    [
      { id: 'DINHEIRO', nome: 'Dinheiro', instrucao: 'Conte as notas e moedas da gaveta', esperado: r.value.dinheiro.esperado },
      { id: 'CARTAO', nome: 'Cartão', instrucao: 'Confira o relatório da maquininha', esperado: r.value.cartao.esperado },
      { id: 'PIX', nome: 'Pix', instrucao: 'Confira o extrato do Pix no banco', esperado: r.value.pix.esperado },
    ] as { id: Forma; nome: string; instrucao: string; esperado: number }[]
  ).map((f) => {
    const n = lerNumero(contado.value[f.id])
    return { ...f, diferenca: n === null ? null : centavos(n - f.esperado) }
  }),
)
const pendentes = computed(() => formas.value.filter((f) => f.diferenca === null).length)
const diferencaTotal = computed(() => (pendentes.value ? null : centavos(formas.value.reduce((s, f) => s + (f.diferenca ?? 0), 0))))

async function fecharCaixa() {
  const v = formas.value.map((f) => lerNumero(contado.value[f.id]))
  if (v.some((x) => x === null || x < 0)) {
    erro.value = 'Preencha o valor contado de cada forma (pode ser zero).'
    return
  }
  enviando.value = true
  erro.value = ''
  try {
    await caixaApi.fechar(props.caixa.turno.id, { declaradoDinheiro: v[0]!, declaradoCartao: v[1]!, declaradoPix: v[2]!, observacao: observacao.value.trim() })
    emit('concluido', 'Caixa fechado')
  } catch (e) {
    erro.value = mensagemDeErro(e)
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <ModalBase titulo="Fechar caixa" :subtitulo="`Turno aberto às ${hora(caixa.turno.abertoEm)} por ${caixa.turno.operador}`" largura="640px" @fechar="emit('fechar')">
    <form class="fechar numeros" @submit.prevent="fecharCaixa">
      <div class="faixa">
        <div><small>Total vendido</small><b>{{ moeda(r.totalVendas) }}</b></div>
        <div><small>Vendas</small><b>{{ r.quantidadeVendas }}</b></div>
        <div><small>Troco inicial</small><b>{{ moeda(r.trocoInicial) }}</b></div>
      </div>

      <section v-for="(f, i) in formas" :key="f.id" class="forma" :class="classeDiferenca(f.diferenca)">
        <div class="topo-forma">
          <span class="passo">{{ i + 1 }}</span>
          <div class="titulos">
            <strong>{{ f.nome }}</strong>
            <small>{{ f.instrucao }}</small>
          </div>
          <div class="esperado">
            <small>Esperado</small>
            <b>{{ moeda(f.esperado) }}</b>
          </div>
        </div>
        <div class="linha-valor">
          <label class="campo-valor">
            <span>R$</span>
            <input v-model="contado[f.id]" v-dinheiro:numero inputmode="decimal" placeholder="0,00" autocomplete="off" :aria-label="`Valor contado em ${f.nome}`" :autofocus="f.id === 'DINHEIRO'" />
          </label>
          <button type="button" class="bt bt-pequeno igual" @click="contado[f.id] = valorTexto(f.esperado)">Igual ao esperado</button>
        </div>
        <p class="resultado">
          <span v-if="f.diferenca === null" class="apagado">Digite o valor {{ f.id === 'DINHEIRO' ? 'contado' : 'conferido' }}</span>
          <span v-else class="selo" :class="classeDiferenca(f.diferenca)">{{ textoDiferenca(f.diferenca) }}</span>
        </p>
      </section>

      <div class="total" :class="classeDiferenca(diferencaTotal)">
        <span>Diferença total</span>
        <strong>{{ diferencaTotal === null ? `Falta conferir ${pendentes}` : textoDiferenca(diferencaTotal) }}</strong>
      </div>

      <label class="rotulo" for="fc-obs">Observação <span class="opc">(opcional)</span></label>
      <textarea id="fc-obs" v-model="observacao" class="entrada obs" maxlength="500" rows="2" placeholder="Ex.: faltou R$ 10 de troco dado errado" />
      <p v-if="erro" class="erro">{{ erro }}</p>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-perigo acao" :disabled="pendentes > 0 || enviando" @click="fecharCaixa">Fechar caixa</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.fechar {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.faixa {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.faixa div {
  display: grid;
  gap: 2px;
  padding: 12px 14px;
  border-radius: 14px;
  background: var(--cor-carrinho);
}
.faixa small,
.esperado small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.faixa b {
  font-size: 17px;
}
.forma {
  display: grid;
  gap: 12px;
  padding: 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  transition: border-color var(--transicao);
}
.forma.ok {
  border-color: color-mix(in srgb, var(--cor-sucesso) 55%, var(--cor-linha));
}
.forma.falta {
  border-color: color-mix(in srgb, var(--cor-perigo) 55%, var(--cor-linha));
}
.forma.sobra {
  border-color: color-mix(in srgb, var(--cor-info) 55%, var(--cor-linha));
}
.topo-forma {
  display: flex;
  align-items: center;
  gap: 12px;
}
.passo {
  flex: none;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  background: var(--cor-painel-2);
  font-size: 14px;
  font-weight: 700;
}
.titulos {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.titulos strong {
  font-size: 16px;
}
.titulos small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.esperado {
  display: grid;
  gap: 2px;
  text-align: right;
}
.esperado b {
  font-size: 16px;
}
.linha-valor {
  display: flex;
  gap: 8px;
  align-items: center;
}
.linha-valor .campo-valor {
  flex: 1;
  height: 56px;
}
.linha-valor .campo-valor input {
  font-size: 24px;
}
.igual {
  height: 56px;
  white-space: normal;
  line-height: 1.2;
  max-width: 120px;
}
.resultado {
  margin: -2px 0 0;
  min-height: 24px;
  font-size: 13px;
}
.apagado {
  color: var(--cor-texto-apagado);
}
.selo {
  display: inline-block;
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 13px;
  font-weight: 700;
}
.selo.ok {
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 14%, var(--cor-painel));
}
.selo.falta {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 14%, var(--cor-painel));
}
.selo.sobra {
  color: var(--cor-info);
  background: color-mix(in srgb, var(--cor-info) 14%, var(--cor-painel));
}
.total {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 16px 18px;
  border-radius: 14px;
  background: var(--cor-carrinho);
  font-weight: 600;
}
.total strong {
  font-size: 20px;
}
.total.ok strong {
  color: var(--cor-sucesso);
}
.total.falta strong {
  color: var(--cor-perigo);
}
.total.sobra strong {
  color: var(--cor-info);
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
.obs {
  resize: vertical;
  min-height: 64px;
  font-family: inherit;
}
.erro {
  margin: 0;
  color: var(--cor-perigo);
  font-size: 13px;
}
.acao {
  min-width: 160px;
  height: 50px;
  border-radius: 14px;
  font-size: 15px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .faixa b {
    font-size: 15px;
  }
  .faixa div {
    padding: 10px 12px;
  }
  .forma {
    padding: 14px;
  }
  .acao {
    min-width: 0;
  }
}
</style>
