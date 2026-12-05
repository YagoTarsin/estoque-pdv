<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import FotoItem from '@/components/comum/FotoItem.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { estoqueApi, NOMES_UNIDADE, saldoTexto, type Movimento, type Produto, type TipoPerda } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { dataHora, lerNumero, moeda, paraCampo } from '@/utils/formatacao'

/**
 * Entrada (compra), perda ou histórico de movimentações de um produto — visual novo.
 * Perda: motivo em cartões, quantidade com −/+, e na hora quanto fica no estoque e quanto custa a perda.
 * Entrada: quantidade, custo desta compra, total da compra e o novo custo médio.
 */
const props = defineProps<{ produto: Produto; modo: 'ENTRADA' | 'PERDA' | 'KARDEX' }>()
const emit = defineEmits<{ fechar: []; salvo: [] }>()
const aviso = useAvisoStore()

const NOMES_MOV: Record<string, string> = {
  ENTRADA: 'Entrada', BARRIL: 'Barril', VENDA: 'Venda', CONTA: 'Conta', DEVOLUCAO: 'Devolução',
  CANCELAMENTO: 'Cancelamento', PERDA: 'Perda', AJUSTE: 'Ajuste', CONTAGEM: 'Contagem',
}

const quantidade = ref('')
const custo = ref(paraCampo(props.produto.custoUnitario, 4))
const texto = ref('')
const tipos = ref<TipoPerda[]>([])
const tipoId = ref('')
const movimentos = ref<Movimento[]>([])
const carregando = ref(props.modo !== 'ENTRADA')
const salvando = ref(false)
const un = NOMES_UNIDADE[props.produto.unidade]
const inteiro = props.produto.unidade === 'UN'

const titulo = computed(() => ({ ENTRADA: 'Entrada de estoque', PERDA: 'Registrar perda', KARDEX: 'Movimentações' })[props.modo])
const qtd = computed(() => Math.max(lerNumero(quantidade.value) ?? 0, 0))
const custoCompra = computed(() => lerNumero(custo.value) ?? props.produto.custoUnitario)
const saldoDepois = computed(() => props.produto.quantidade + (props.modo === 'ENTRADA' ? qtd.value : -qtd.value))
const custoPerda = computed(() => qtd.value * props.produto.custoUnitario)
const novoMedio = computed(() => {
  const saldo = Math.max(props.produto.quantidade, 0)
  return saldo + qtd.value > 0 ? (saldo * props.produto.custoUnitario + qtd.value * custoCompra.value) / (saldo + qtd.value) : custoCompra.value
})
const tipoEscolhido = computed(() => tipos.value.find((t) => t.id === tipoId.value))

onMounted(async () => {
  try {
    if (props.modo === 'PERDA') {
      tipos.value = (await estoqueApi.tiposPerda()).filter((t) => !t.codigoSistema)
      tipoId.value = tipos.value[0]?.id ?? ''
    } else if (props.modo === 'KARDEX') {
      movimentos.value = await estoqueApi.movimentos(props.produto.id)
    }
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregando.value = false
  }
})

function passo(delta: number) {
  const novo = Math.max(0, Math.round(qtd.value) + delta)
  quantidade.value = novo ? String(novo) : ''
}

async function salvar() {
  if (!qtd.value) return aviso.erro('Informe uma quantidade maior que zero')
  if (props.modo === 'PERDA' && !tipoId.value) return aviso.erro('Escolha o motivo da perda')
  salvando.value = true
  try {
    if (props.modo === 'ENTRADA') await estoqueApi.entrada(props.produto.id, qtd.value, lerNumero(custo.value), texto.value.trim() || undefined)
    else await estoqueApi.perda(props.produto.id, tipoId.value, qtd.value, texto.value.trim() || undefined)
    aviso.sucesso(props.modo === 'ENTRADA' ? 'Entrada registrada' : 'Perda registrada')
    emit('salvo')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase :titulo="titulo" :largura="modo === 'KARDEX' ? '720px' : '580px'" @fechar="emit('fechar')">
    <div class="mov-estoque numeros">
      <!-- produto -->
      <div class="produto">
        <span class="mini"><FotoItem :chave="produto.fotoKey" :alt="produto.nome" /></span>
        <span class="info">
          <strong>{{ produto.nome }}</strong>
          <small>{{ produto.categoriaNome ?? 'Sem categoria' }} · custo {{ moeda(produto.custoUnitario) }}/{{ un }}</small>
        </span>
        <span class="saldo" :class="{ baixo: produto.estoqueBaixo }">
          <small>Em estoque</small>
          <b>{{ saldoTexto(produto.quantidade, produto.unidade) }}</b>
        </span>
      </div>

      <!-- histórico -->
      <template v-if="modo === 'KARDEX'">
        <p v-if="carregando" class="apagado">Carregando…</p>
        <p v-else-if="!movimentos.length" class="vazio">Nenhuma movimentação ainda.</p>
        <div v-else class="lista">
          <div v-for="m in movimentos" :key="m.id" class="mov">
            <span class="selo" :class="m.quantidade < 0 ? 'saida' : 'entrada'">{{ NOMES_MOV[m.tipo] ?? m.tipo }}</span>
            <span class="mov-info">
              <strong :class="m.quantidade < 0 ? 'neg' : 'pos'">{{ m.quantidade > 0 ? '+' : '−' }}{{ saldoTexto(Math.abs(m.quantidade), produto.unidade) }}</strong>
              <small>{{ dataHora(m.ocorridoEm) }}<template v-if="m.usuarioNome"> · {{ m.usuarioNome }}</template><template v-if="m.observacao"> · {{ m.observacao }}</template></small>
            </span>
            <span class="mov-saldo"><small>Saldo</small>{{ saldoTexto(m.saldoApos, produto.unidade) }}</span>
          </div>
        </div>
      </template>

      <form v-else class="form" @submit.prevent="salvar">
        <!-- motivo da perda -->
        <section v-if="modo === 'PERDA'" class="bloco">
          <p class="rotulo">Motivo</p>
          <p v-if="carregando" class="apagado">Carregando…</p>
          <div v-else class="motivos" role="radiogroup" aria-label="Motivo da perda">
            <button v-for="t in tipos" :key="t.id" type="button" role="radio" class="motivo" :class="{ ativa: tipoId === t.id }" :aria-checked="tipoId === t.id" @click="tipoId = t.id">
              <strong>{{ t.nome }}</strong>
              <small v-if="t.consumoProprio">Consumo da casa</small>
            </button>
          </div>
        </section>

        <!-- quantidade -->
        <section class="bloco">
          <p class="rotulo">{{ modo === 'PERDA' ? 'Quantidade perdida' : 'Quantidade que chegou' }}</p>
          <div class="qtd">
            <button v-if="inteiro" type="button" class="passo" aria-label="Diminuir" :disabled="!qtd" @click="passo(-1)">−</button>
            <label class="campo-qtd">
              <input v-model="quantidade" :inputmode="inteiro ? 'numeric' : 'decimal'" placeholder="0" autocomplete="off" :aria-label="`Quantidade em ${un}`" autofocus />
              <i>{{ un }}</i>
            </label>
            <button v-if="inteiro" type="button" class="passo" aria-label="Aumentar" @click="passo(1)">+</button>
          </div>
        </section>

        <!-- custo desta compra -->
        <label v-if="modo === 'ENTRADA'" class="bloco">
          <span class="rotulo">Custo por {{ un }} nesta compra</span>
          <input v-model="custo" v-dinheiro="produto.unidade === 'UN' ? 2 : 4" class="entrada" />
        </label>

        <!-- resumo na hora -->
        <div class="resumo" :class="{ perda: modo === 'PERDA' }">
          <div>
            <small>Fica no estoque</small>
            <b :class="{ neg: saldoDepois < 0 }">{{ saldoTexto(saldoDepois, produto.unidade) }}</b>
          </div>
          <div v-if="modo === 'PERDA'">
            <small>{{ tipoEscolhido?.consumoProprio ? 'Custo do consumo' : 'Custo da perda' }}</small>
            <b class="neg">{{ moeda(custoPerda) }}</b>
          </div>
          <template v-else>
            <div>
              <small>Total da compra</small>
              <b>{{ moeda(qtd * custoCompra) }}</b>
            </div>
            <div>
              <small>Novo custo médio</small>
              <b>{{ moeda(novoMedio) }}</b>
            </div>
          </template>
        </div>
        <p v-if="modo === 'PERDA' && saldoDepois < 0" class="alerta">A perda é maior que o estoque atual. Confira a quantidade.</p>

        <label class="bloco">
          <span class="rotulo">{{ modo === 'ENTRADA' ? 'Observação / nota fiscal' : 'Descrição' }} <em>(opcional)</em></span>
          <input v-model="texto" class="entrada" maxlength="200" :placeholder="modo === 'ENTRADA' ? 'Ex.: NF 1234, distribuidora' : 'Ex.: garrafa quebrou na reposição'" />
        </label>
        <button type="submit" hidden></button>
      </form>
    </div>

    <template #rodape>
      <template v-if="modo !== 'KARDEX'">
        <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
        <button type="button" class="bt acao" :class="modo === 'PERDA' ? 'bt-perigo' : 'bt-primario'" :disabled="salvando || !qtd" @click="salvar">{{ modo === 'ENTRADA' ? 'Registrar entrada' : 'Registrar perda' }}</button>
      </template>
      <button v-else type="button" class="bt bt-primario acao" @click="emit('fechar')">Fechar</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.mov-estoque {
  display: grid;
  gap: 16px;
}
.produto {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px 10px 10px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.mini {
  flex: none;
  width: 52px;
  height: 52px;
  padding: 4px;
  border-radius: 12px;
  background: var(--cor-painel-2);
}
.info {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.info strong {
  font-size: 15px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.info small,
.saldo small,
.resumo small,
.mov-saldo small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.saldo {
  display: grid;
  gap: 2px;
  text-align: right;
}
.saldo b {
  font-size: 17px;
}
.saldo.baixo b {
  color: var(--cor-perigo);
}
.form {
  display: grid;
  gap: 16px;
}
.bloco {
  display: grid;
  gap: 8px;
}
.rotulo {
  margin: 0;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.rotulo em {
  font-style: normal;
  font-weight: 400;
  text-transform: none;
}
.motivos {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}
.motivo {
  display: grid;
  gap: 2px;
  min-height: 52px;
  padding: 10px 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.motivo strong {
  font-size: 14px;
}
.motivo small {
  font-size: 12px;
  opacity: 0.7;
}
.motivo.ativa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.qtd {
  display: flex;
  gap: 8px;
}
.passo {
  flex: none;
  width: 64px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-size: 26px;
  cursor: pointer;
}
.passo:disabled {
  opacity: 0.4;
  cursor: default;
}
.campo-qtd {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 10px;
  height: 64px;
  padding: 0 18px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-carrinho);
}
.campo-qtd:focus-within {
  border-color: var(--cor-texto-apagado);
}
.campo-qtd input {
  flex: 1;
  width: 0;
  min-width: 0;
  border: 0;
  background: none;
  color: var(--cor-texto);
  font: inherit;
  font-size: 28px;
  font-weight: 700;
  text-align: center;
  outline: none;
}
.campo-qtd i {
  font-style: normal;
  font-size: 16px;
  color: var(--cor-texto-apagado);
}
.resumo {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: minmax(0, 1fr);
  gap: 12px;
  padding: 14px 18px;
  border-radius: 14px;
  background: var(--cor-carrinho);
}
.resumo div {
  display: grid;
  gap: 2px;
}
.resumo b {
  font-size: 18px;
}
.resumo.perda {
  background: color-mix(in srgb, var(--cor-perigo) 8%, var(--cor-carrinho));
}
.neg {
  color: var(--cor-perigo);
}
.pos {
  color: var(--cor-sucesso);
}
.alerta {
  margin: -8px 0 0;
  font-size: 13px;
  color: var(--cor-perigo);
}
.apagado {
  margin: 0;
  color: var(--cor-texto-apagado);
}
.vazio {
  margin: 0;
  padding: 32px 16px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  text-align: center;
  color: var(--cor-texto-apagado);
}
.lista {
  display: grid;
  gap: 6px;
}
.mov {
  display: grid;
  grid-template-columns: 110px minmax(0, 1fr) auto;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  border-radius: 12px;
  background: var(--cor-carrinho);
}
.selo {
  justify-self: start;
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}
.selo.entrada {
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 14%, transparent);
}
.selo.saida {
  color: var(--cor-texto-apagado);
  background: var(--cor-painel-2);
}
.mov-info {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.mov-info strong {
  font-size: 15px;
}
.mov-info small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mov-saldo {
  display: grid;
  gap: 2px;
  text-align: right;
  font-size: 14px;
  font-weight: 600;
}
.acao {
  min-width: 160px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .motivos {
    grid-template-columns: minmax(0, 1fr);
  }
  .resumo {
    grid-auto-flow: row;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .mov {
    grid-template-columns: minmax(0, 1fr) auto;
  }
  .mov .selo {
    grid-column: 1 / -1;
  }
  .acao {
    min-width: 0;
  }
}
</style>
