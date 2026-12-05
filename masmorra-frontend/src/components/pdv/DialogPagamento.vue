<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { ehCelular } from '@/composables/useCelular'
import type { Metodo, PagamentoEntrada, TipoCartao } from '@/services/vendas/vendas'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'

/**
 * Tela de pagamento padrão do sistema (Caixa e fechamento de Contas): resumo do pedido à esquerda,
 * como o cliente paga à direita. Dinheiro (troco), cartão (débito/crédito), Pix e dividido em várias formas.
 */
type Modo = Metodo | 'DIVIDIR'
export interface ItemResumo {
  nome: string
  quantidade: number
  valor: number
}

/** `abrirDesconto`: chega com o campo de desconto aberto (o "Adicionar" do desconto no pedido). */
const props = defineProps<{ subtotal: number; modo: Modo; podeDesconto: boolean; titulo?: string; subtitulo?: string; enviando?: boolean; itens?: ItemResumo[]; abrirDesconto?: boolean }>()
const emit = defineEmits<{ fechar: []; confirmar: [dados: { desconto: number; pagamentos: PagamentoEntrada[] }] }>()

const MODOS: { id: Modo; nome: string; tecla: string }[] = [
  { id: 'DINHEIRO', nome: 'Dinheiro', tecla: 'F5' },
  { id: 'CARTAO', nome: 'Cartão', tecla: 'F6' },
  { id: 'PIX', nome: 'Pix', tecla: 'F7' },
  { id: 'DIVIDIR', nome: 'Dividir', tecla: 'F8' },
]
const NOMES: Record<Metodo, string> = { DINHEIRO: 'Dinheiro', CARTAO: 'Cartão', PIX: 'Pix' }

const modo = ref<Modo>(props.modo)
const editandoDesconto = ref(!!props.abrirDesconto && props.podeDesconto)
const tipoDesconto = ref<'PERCENTUAL' | 'VALOR'>('PERCENTUAL')
const descontoDigitado = ref('')
const campoDesconto = ref<HTMLInputElement | null>(null)
const ATALHOS_DESCONTO = [5, 10, 15, 20]
const recebido = ref('')
const tipoCartao = ref<TipoCartao>('DEBITO')
const partes = ref<{ metodo: Metodo; tipoCartao: TipoCartao; valor: string }[]>([])
const campoRecebido = ref<HTMLInputElement | null>(null)

const centavos = (v: number) => Math.round(v * 100) / 100
/** Desconto aplicado na hora, enquanto digita: % do subtotal ou valor em R$ (nunca mais que o subtotal). */
const desconto = computed(() => {
  if (!props.podeDesconto) return 0
  const n = Math.max(lerNumero(descontoDigitado.value) ?? 0, 0)
  const valor = tipoDesconto.value === 'PERCENTUAL' ? (props.subtotal * Math.min(n, 100)) / 100 : n
  return centavos(Math.min(valor, props.subtotal))
})
const percentualDesconto = computed(() => (props.subtotal > 0 ? Math.round((desconto.value / props.subtotal) * 1000) / 10 : 0))
const total = computed(() => centavos(Math.max(0, props.subtotal - desconto.value)))
const valorRecebido = computed(() => lerNumero(recebido.value))
const troco = computed(() => (valorRecebido.value === null ? 0 : centavos(valorRecebido.value - total.value)))
const somaPartes = computed(() => centavos(partes.value.reduce((s, p) => s + (lerNumero(p.valor) ?? 0), 0)))
const falta = computed(() => centavos(total.value - somaPartes.value))
const parteVazia = computed(() => partes.value.some((p) => !((lerNumero(p.valor) ?? 0) > 0)))
const progresso = computed(() => (total.value > 0 ? Math.min(100, Math.round((somaPartes.value / total.value) * 100)) : 0))
const quantidadeItens = computed(() => (props.itens ?? []).reduce((s, i) => s + i.quantidade, 0))

/** Notas que o cliente costuma entregar: o próximo valor redondo acima do total. */
const sugestoes = computed(() => {
  const t = total.value
  const vals = [5, 10, 20, 50, 100, 200].map((n) => Math.ceil(t / n) * n).filter((v) => v > t)
  return [...new Set(vals)].slice(0, 3)
})

const valido = computed(() => {
  if (total.value <= 0) return false
  if (modo.value === 'DINHEIRO') return valorRecebido.value === null || valorRecebido.value >= total.value
  if (modo.value === 'DIVIDIR') return partes.value.length > 0 && falta.value === 0 && partes.value.every((p) => (lerNumero(p.valor) ?? 0) > 0)
  return true
})

const subtituloCabecalho = computed(() => props.subtitulo ?? 'Escolha como o cliente vai pagar')

function trocarModo(m: Modo) {
  modo.value = m
  if (m === 'DIVIDIR' && partes.value.length === 0) {
    partes.value = [
      { metodo: 'DINHEIRO', tipoCartao: 'DEBITO', valor: '' },
      { metodo: 'CARTAO', tipoCartao: 'DEBITO', valor: '' },
    ]
  }
}

watch(modo, async (m) => {
  // no celular o teclado virtual cobriria a tela: o operador toca no campo quando precisar
  if (m === 'DINHEIRO' && !ehCelular()) {
    await nextTick()
    campoRecebido.value?.focus()
  }
})

function usarValor(v: number) {
  recebido.value = paraCampo(v)
}

async function abrirEditorDesconto() {
  editandoDesconto.value = true
  await nextTick()
  campoDesconto.value?.focus()
}

function trocarTipoDesconto(t: 'PERCENTUAL' | 'VALOR') {
  if (tipoDesconto.value === t) return
  tipoDesconto.value = t
  descontoDigitado.value = ''
  campoDesconto.value?.focus()
}

function usarPercentual(p: number) {
  tipoDesconto.value = 'PERCENTUAL'
  descontoDigitado.value = String(p)
}

function removerDesconto() {
  descontoDigitado.value = ''
  editandoDesconto.value = false
}

function completarParte(i: number) {
  const outras = partes.value.reduce((s, p, j) => (j === i ? s : s + (lerNumero(p.valor) ?? 0)), 0)
  partes.value[i].valor = paraCampo(centavos(Math.max(0, total.value - outras)))
}

function confirmar() {
  if (!valido.value || props.enviando) return
  let pagamentos: PagamentoEntrada[]
  if (modo.value === 'DIVIDIR') {
    pagamentos = partes.value.map((p) => ({ metodo: p.metodo, tipoCartao: p.metodo === 'CARTAO' ? p.tipoCartao : null, valor: lerNumero(p.valor)! }))
  } else if (modo.value === 'DINHEIRO') {
    pagamentos = [{ metodo: 'DINHEIRO', valor: total.value, valorRecebido: valorRecebido.value ?? total.value }]
  } else {
    pagamentos = [{ metodo: modo.value, tipoCartao: modo.value === 'CARTAO' ? tipoCartao.value : null, valor: total.value }]
  }
  emit('confirmar', { desconto: desconto.value, pagamentos })
}

function tecla(e: KeyboardEvent) {
  const m = MODOS.find((x) => x.tecla === e.key)
  if (m) {
    e.preventDefault()
    trocarModo(m.id)
  }
}

onMounted(() => {
  trocarModo(props.modo)
  window.addEventListener('keydown', tecla)
  if (editandoDesconto.value) void abrirEditorDesconto()
  else if (modo.value === 'DINHEIRO' && !ehCelular()) void nextTick(() => campoRecebido.value?.focus())
})
onBeforeUnmount(() => window.removeEventListener('keydown', tecla))
</script>

<template>
  <ModalBase :titulo="titulo ?? 'Pagamento'" :subtitulo="subtituloCabecalho" largura="940px" @fechar="emit('fechar')">
    <form class="pagamento numeros" @submit.prevent="confirmar">
      <!-- resumo do pedido -->
      <section class="resumo" aria-label="Resumo">
        <div v-if="itens?.length" class="itens">
          <p class="rotulo">{{ quantidadeItens }} {{ quantidadeItens === 1 ? 'item' : 'itens' }}</p>
          <div v-for="(i, n) in itens" :key="n" class="item">
            <span class="qtd">{{ i.quantidade }}×</span>
            <span class="nome">{{ i.nome }}</span>
            <span>{{ moeda(i.valor * i.quantidade) }}</span>
          </div>
        </div>

        <div class="contas">
          <div class="linha apagado"><span>Subtotal</span><span>{{ moeda(subtotal) }}</span></div>
          <div class="linha apagado">
            <span>Desconto</span>
            <span v-if="desconto > 0" class="com-desconto">
              − {{ moeda(desconto) }}<small v-if="tipoDesconto === 'VALOR' || !editandoDesconto"> ({{ percentualDesconto.toLocaleString('pt-BR') }}%)</small>
              <template v-if="!editandoDesconto">
                <button type="button" class="link" @click="abrirEditorDesconto">alterar</button>
                <button type="button" class="link" @click="removerDesconto">remover</button>
              </template>
            </span>
            <button v-else-if="podeDesconto && !editandoDesconto" type="button" class="link forte" @click="abrirEditorDesconto">Adicionar</button>
            <span v-else-if="!podeDesconto">—</span>
          </div>
          <!-- desconto: aplica enquanto digita; % do subtotal ou valor em R$ -->
          <div v-if="editandoDesconto" class="desconto">
            <div class="linha-desconto">
              <div class="segmento-mini" role="radiogroup" aria-label="Tipo de desconto">
                <button type="button" role="radio" :aria-checked="tipoDesconto === 'PERCENTUAL'" :class="{ ativa: tipoDesconto === 'PERCENTUAL' }" @click="trocarTipoDesconto('PERCENTUAL')">%</button>
                <button type="button" role="radio" :aria-checked="tipoDesconto === 'VALOR'" :class="{ ativa: tipoDesconto === 'VALOR' }" @click="trocarTipoDesconto('VALOR')">R$</button>
              </div>
              <input
                ref="campoDesconto"
                v-model="descontoDigitado"
                v-dinheiro="tipoDesconto === 'VALOR'"
                class="campo"
                inputmode="decimal"
                :aria-label="tipoDesconto === 'PERCENTUAL' ? 'Desconto em porcentagem' : 'Desconto em reais'"
                :placeholder="tipoDesconto === 'PERCENTUAL' ? 'Ex.: 10 %' : 'R$ 0,00'"
                autocomplete="off"
                @keydown.enter.prevent="editandoDesconto = false"
              />
              <button type="button" class="bt bt-pequeno" @click="editandoDesconto = false">OK</button>
            </div>
            <div v-if="tipoDesconto === 'PERCENTUAL'" class="atalhos-desconto">
              <button v-for="p in ATALHOS_DESCONTO" :key="p" type="button" class="atalho" :class="{ ativa: descontoDigitado === String(p) }" @click="usarPercentual(p)">{{ p }}%</button>
            </div>
          </div>
          <div class="linha total"><span>Total a pagar</span><strong>{{ moeda(total) }}</strong></div>
        </div>
      </section>

      <!-- forma de pagamento -->
      <section class="forma" aria-label="Forma de pagamento">
        <div class="modos" role="radiogroup" aria-label="Como o cliente vai pagar">
          <button v-for="m in MODOS" :key="m.id" type="button" role="radio" class="modo" :class="{ ativa: modo === m.id }" :aria-checked="modo === m.id" @click="trocarModo(m.id)">
            <svg v-if="m.id === 'DINHEIRO'" viewBox="0 0 24 24" aria-hidden="true"><rect x="2" y="6" width="20" height="12" rx="2" /><circle cx="12" cy="12" r="2.6" /><path d="M6 9.5v.01M18 14.5v.01" /></svg>
            <svg v-else-if="m.id === 'CARTAO'" viewBox="0 0 24 24" aria-hidden="true"><rect x="2" y="5" width="20" height="14" rx="2" /><path d="M2 10h20M6 15h4" /></svg>
            <svg v-else-if="m.id === 'PIX'" viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="3" width="7" height="7" rx="1" /><rect x="14" y="3" width="7" height="7" rx="1" /><rect x="3" y="14" width="7" height="7" rx="1" /><path d="M14 14h3v3h-3zM20 14v.01M14 20h.01M17 20h4v-3" /></svg>
            <svg v-else viewBox="0 0 24 24" aria-hidden="true"><path d="M12 3v18M5 8h4M5 12h4M15 12h4M15 16h4" /></svg>
            <span>{{ m.nome }}</span>
            <small>{{ m.tecla }}</small>
          </button>
        </div>

        <!-- dinheiro -->
        <div v-if="modo === 'DINHEIRO'" class="painel">
          <label class="rotulo" for="pg-recebido">Valor recebido</label>
          <div class="valor-grande">
            <span>R$</span>
            <input id="pg-recebido" ref="campoRecebido" v-model="recebido" v-dinheiro:numero inputmode="decimal" placeholder="0,00" autocomplete="off" />
          </div>
          <div class="notas">
            <button type="button" class="nota" @click="usarValor(total)"><span class="so-largo">Valor exato</span><span class="so-celular">Exato</span></button>
            <button v-for="v in sugestoes" :key="v" type="button" class="nota" @click="usarValor(v)">{{ moeda(v) }}</button>
          </div>
          <div class="destaque" :class="{ ruim: troco < 0, bom: troco > 0 }">
            <span>{{ troco < 0 ? 'Faltam' : 'Troco' }}</span>
            <strong>{{ moeda(Math.abs(troco)) }}</strong>
          </div>
          <p class="dica so-largo">Deixe em branco se o cliente pagou o valor exato.</p>
        </div>

        <!-- cartão -->
        <div v-else-if="modo === 'CARTAO'" class="painel">
          <div class="opcoes">
            <button type="button" class="opcao" :class="{ ativa: tipoCartao === 'DEBITO' }" :aria-pressed="tipoCartao === 'DEBITO'" @click="tipoCartao = 'DEBITO'">Débito</button>
            <button type="button" class="opcao" :class="{ ativa: tipoCartao === 'CREDITO' }" :aria-pressed="tipoCartao === 'CREDITO'" @click="tipoCartao = 'CREDITO'">Crédito</button>
          </div>
          <div class="maquininha">
            <svg viewBox="0 0 120 170" aria-hidden="true">
              <rect x="10" y="4" width="100" height="162" rx="16" class="corpo-maq" />
              <rect x="22" y="18" width="76" height="46" rx="6" class="tela-maq" />
              <g class="teclas-maq">
                <rect v-for="k in 12" :key="k" :x="24 + ((k - 1) % 3) * 25" :y="76 + Math.floor((k - 1) / 3) * 18" width="20" height="12" rx="3" />
              </g>
              <rect x="40" y="150" width="40" height="6" rx="3" class="fenda-maq" />
            </svg>
            <div class="texto-maq">
              <span class="rotulo">Na maquininha</span>
              <strong>{{ moeda(total) }}</strong>
              <span class="apagado">{{ tipoCartao === 'DEBITO' ? 'Débito' : 'Crédito' }} · passe ou aproxime o cartão e confirme aqui quando aprovar.</span>
            </div>
          </div>
        </div>

        <!-- pix -->
        <div v-else-if="modo === 'PIX'" class="painel">
          <div class="pix">
            <span class="rotulo">Valor do Pix</span>
            <strong>{{ moeda(total) }}</strong>
          </div>
          <ol class="passos">
            <li>Mostre a chave ou o QR Code do bar ao cliente.</li>
            <li>Espere o Pix aparecer no app do banco.</li>
            <li>Confira o valor e confirme aqui.</li>
          </ol>
        </div>

        <!-- dividir -->
        <div v-else class="painel">
          <div class="barra" role="progressbar" :aria-valuenow="progresso" aria-valuemin="0" aria-valuemax="100" :aria-label="`Pago ${progresso}%`">
            <span :style="{ width: `${progresso}%` }" />
          </div>
          <p class="situacao" :class="{ ok: falta === 0 && !parteVazia, ruim: falta < 0 }">
            {{ falta === 0 ? (parteVazia ? 'Preencha ou remova a forma sem valor' : 'Valores conferem') : falta > 0 ? `Faltam ${moeda(falta)}` : `Passou ${moeda(-falta)}` }}
            <span class="apagado">de {{ moeda(total) }}</span>
          </p>
          <div v-for="(p, i) in partes" :key="i" class="parte">
            <div class="segmento-mini metodo-parte" role="radiogroup" :aria-label="`Forma ${i + 1}`">
              <button v-for="m in (['DINHEIRO', 'CARTAO', 'PIX'] as Metodo[])" :key="m" type="button" role="radio" :aria-checked="p.metodo === m" :class="{ ativa: p.metodo === m }" @click="p.metodo = m">{{ NOMES[m] }}</button>
            </div>
            <div v-if="p.metodo === 'CARTAO'" class="segmento-mini tipo-parte" role="radiogroup" aria-label="Tipo de cartão">
              <button type="button" role="radio" :aria-checked="p.tipoCartao === 'DEBITO'" :class="{ ativa: p.tipoCartao === 'DEBITO' }" @click="p.tipoCartao = 'DEBITO'"><span class="so-largo">Déb.</span><span class="so-celular">Débito</span></button>
              <button type="button" role="radio" :aria-checked="p.tipoCartao === 'CREDITO'" :class="{ ativa: p.tipoCartao === 'CREDITO' }" @click="p.tipoCartao = 'CREDITO'"><span class="so-largo">Créd.</span><span class="so-celular">Crédito</span></button>
            </div>
            <button type="button" class="remover" aria-label="Remover forma" :disabled="partes.length <= 1" @click="partes.splice(i, 1)">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
            </button>
            <div class="valor-linha">
              <div class="valor-parte">
                <span>R$</span>
                <input v-model="p.valor" v-dinheiro:numero inputmode="decimal" placeholder="0,00" :aria-label="`Valor da forma ${i + 1}`" />
              </div>
              <button type="button" class="bt bt-pequeno" @click="completarParte(i)">Restante</button>
            </div>
          </div>
          <button type="button" class="bt bt-pequeno adicionar" @click="partes.push({ metodo: 'PIX', tipoCartao: 'DEBITO', valor: '' })">+ Outra forma</button>
        </div>
      </section>
      <button type="submit" hidden></button>
    </form>

    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="!valido || enviando" @click="confirmar">Confirmar</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.pagamento {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.25fr);
  gap: 24px;
}
.rotulo {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.02em;
  color: var(--cor-texto-apagado);
}
.apagado {
  margin: 0;
  color: var(--cor-texto-apagado);
  font-size: 13px;
}

/* resumo */
.resumo {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
  padding: 20px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.itens {
  display: grid;
  gap: 8px;
  max-height: 260px;
  overflow: auto;
}
.item {
  display: grid;
  grid-template-columns: 32px 1fr auto;
  gap: 8px;
  font-size: 14px;
}
.qtd {
  color: var(--cor-texto-apagado);
}
.contas {
  margin-top: auto;
  display: grid;
  gap: 10px;
  padding-top: 16px;
  border-top: 1px dashed var(--cor-linha);
}
.linha {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: 14px;
}
.com-desconto {
  color: var(--cor-sucesso);
}
.total span {
  font-size: 15px;
  font-weight: 600;
}
.total strong {
  font-size: 34px;
  letter-spacing: -0.02em;
}
.desconto {
  display: grid;
  gap: 8px;
  padding: 10px;
  border-radius: 12px;
  background: var(--cor-painel);
}
.linha-desconto {
  display: flex;
  gap: 8px;
  align-items: center;
}
.atalhos-desconto {
  display: flex;
  gap: 6px;
}
.atalho {
  flex: 1;
  height: 32px;
  border: 1px solid var(--cor-linha);
  border-radius: 9px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.atalho.ativa {
  border-color: var(--cor-texto);
}
.com-desconto small {
  font-size: 12px;
}
.campo {
  flex: 1;
  /* width 0 + flex 1: o campo não usa a largura natural do input (que alargava a coluna do resumo) */
  width: 0;
  min-width: 0;
  height: 36px;
  font-size: 15px;
  padding: 0 10px;
  border: 1px solid var(--cor-linha);
  border-radius: 9px;
  background: var(--cor-painel);
  color: var(--cor-texto);
  outline: none;
}
.link {
  padding: 0 0 0 6px;
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
  font-size: 13px;
  cursor: pointer;
}
.link.forte {
  color: var(--cor-texto);
  font-size: 14px;
}
.link:hover {
  color: var(--cor-texto);
}

/* formas */
.forma {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.modos {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}
.modo {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 14px 6px 10px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: background var(--transicao), border-color var(--transicao);
}
.modo svg {
  width: 26px;
  height: 26px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.7;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.modo small {
  font-size: 11px;
  font-weight: 500;
  opacity: 0.6;
}
.modo:hover {
  border-color: var(--cor-texto-apagado);
}
.modo.ativa {
  background: var(--cor-texto);
  border-color: var(--cor-texto);
  color: var(--cor-fundo);
}
.painel {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-height: 300px;
}
.valor-grande {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 72px;
  padding: 0 18px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-carrinho);
}
.valor-grande:focus-within {
  border-color: var(--cor-texto-apagado);
}
.valor-grande span {
  font-size: 22px;
  color: var(--cor-texto-apagado);
}
.valor-grande input {
  flex: 1;
  min-width: 0;
  border: 0;
  background: none;
  color: var(--cor-texto);
  font-size: 34px;
  font-weight: 700;
  outline: none;
}
.notas {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
}
.nota {
  height: 44px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.nota:hover {
  border-color: var(--cor-texto-apagado);
}
.destaque {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 18px;
  border-radius: 14px;
  background: var(--cor-painel-2);
}
.destaque span {
  font-size: 15px;
  font-weight: 600;
}
.destaque strong {
  font-size: 28px;
}
.destaque.bom {
  background: color-mix(in srgb, var(--cor-sucesso) 14%, var(--cor-painel));
  color: var(--cor-sucesso);
}
.destaque.ruim {
  background: color-mix(in srgb, var(--cor-perigo) 12%, var(--cor-painel));
  color: var(--cor-perigo);
}
.dica {
  margin: 0;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.opcoes {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.opcao {
  height: 52px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
}
.opcao.ativa {
  border-color: var(--cor-texto);
  box-shadow: inset 0 0 0 1px var(--cor-texto);
}
.maquininha {
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 18px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.maquininha svg {
  flex: none;
  width: 92px;
}
.corpo-maq {
  fill: var(--cor-painel-2);
  stroke: var(--cor-linha);
}
.tela-maq {
  fill: color-mix(in srgb, var(--cor-sucesso) 22%, var(--cor-carrinho));
}
.teclas-maq rect {
  fill: var(--cor-linha);
}
.fenda-maq {
  fill: var(--cor-carrinho);
}
.texto-maq {
  display: grid;
  gap: 6px;
}
.texto-maq strong,
.pix strong {
  font-size: 30px;
  letter-spacing: -0.02em;
}
.pix {
  display: grid;
  gap: 6px;
  padding: 18px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.passos {
  margin: 0;
  padding-left: 20px;
  display: grid;
  gap: 8px;
  color: var(--cor-texto-apagado);
  font-size: 14px;
}
.barra {
  height: 8px;
  border-radius: 4px;
  background: var(--cor-linha);
  overflow: hidden;
}
.barra span {
  display: block;
  height: 100%;
  border-radius: 4px;
  background: var(--cor-sucesso);
  transition: width var(--transicao);
}
.situacao {
  margin: 0;
  display: flex;
  gap: 8px;
  align-items: baseline;
  font-size: 16px;
  font-weight: 600;
}
.situacao.ok {
  color: var(--cor-sucesso);
}
.situacao.ruim {
  color: var(--cor-perigo);
}
.parte {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  padding: 10px;
  border-radius: 14px;
  background: var(--cor-painel-2);
}
.segmento-mini {
  display: inline-flex;
  gap: 2px;
  padding: 3px;
  border-radius: 10px;
  background: var(--cor-carrinho);
}
.segmento-mini button {
  height: 30px;
  padding: 0 10px;
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto-apagado);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.segmento-mini button.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.valor-parte {
  flex: 1;
  min-width: 110px;
  display: flex;
  align-items: center;
  gap: 6px;
  height: 36px;
  padding: 0 10px;
  border: 1px solid var(--cor-linha);
  border-radius: 10px;
  background: var(--cor-carrinho);
}
.valor-parte span {
  color: var(--cor-texto-apagado);
  font-size: 13px;
}
.valor-parte input {
  flex: 1;
  min-width: 0;
  border: 0;
  background: none;
  color: var(--cor-texto);
  font-size: 15px;
  font-weight: 600;
  outline: none;
}
.valor-linha {
  flex: 1 1 100%;
  display: flex;
  gap: 8px;
}
.remover {
  margin-left: auto;
  width: 30px;
  height: 30px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.remover:disabled {
  opacity: 0.3;
  cursor: default;
}
.adicionar {
  align-self: flex-start;
}
.acao {
  width: 180px;
  height: 50px;
  border-radius: 14px;
  font-size: 15px;
  font-weight: 600;
}
.so-celular {
  display: none;
}
@media (max-width: 760px) {
  .pagamento {
    /* minmax(0, …): o campo de valor (fonte grande) não pode alargar a coluna além da tela */
    grid-template-columns: minmax(0, 1fr);
  }
  .notas {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .acao {
    width: auto;
    flex: 1;
  }
  .painel {
    min-height: 0;
  }
}
@media (max-width: 700px) {
  .pagamento {
    gap: 14px;
  }
  .so-largo {
    display: none;
  }
  .so-celular {
    display: inline;
  }
  /* no celular o resumo vira só o cartão do total; a lista de itens fica na tela do pedido */
  .resumo {
    padding: 16px 18px;
    gap: 0;
    background: var(--cor-painel);
  }
  .itens {
    display: none;
  }
  .contas {
    padding-top: 0;
    border-top: 0;
    gap: 8px;
  }
  .total strong {
    font-size: 30px;
  }
  .modos {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .modo {
    flex-direction: row;
    justify-content: center;
    gap: 10px;
    height: 60px;
    padding: 0 8px;
    border-radius: 16px;
    font-size: 15px;
  }
  .modo svg {
    width: 24px;
    height: 24px;
  }
  .modo small {
    display: none;
  }
  .valor-grande {
    height: 64px;
    padding: 0 16px;
    border-radius: 16px;
  }
  .valor-grande input {
    font-size: 30px;
  }
  .notas {
    grid-template-columns: repeat(4, minmax(0, 1fr));
    gap: 6px;
  }
  .nota {
    padding: 0 4px;
    font-size: 13px;
  }
  .destaque {
    border-radius: 16px;
  }
  .maquininha {
    gap: 16px;
    padding: 16px;
  }
  .maquininha svg {
    width: 64px;
  }
  .texto-maq strong,
  .pix strong {
    font-size: 26px;
  }
}
/* dividir no celular: forma (largura toda) + remover; débito/crédito embaixo; valor + "Restante" na última linha */
@media (max-width: 700px) {
  .parte {
    display: grid;
    grid-template-columns: minmax(0, 1fr) 40px;
    gap: 8px;
    padding: 10px;
  }
  .metodo-parte,
  .tipo-parte {
    display: flex;
    min-width: 0;
  }
  .metodo-parte button,
  .tipo-parte button {
    flex: 1 1 0;
    min-width: 0;
    height: 36px;
    padding: 0 4px;
  }
  .tipo-parte {
    grid-column: 1 / -1;
  }
  .remover {
    grid-column: 2;
    grid-row: 1;
    width: 40px;
    height: 42px;
    margin: 0;
  }
  .valor-linha {
    grid-column: 1 / -1;
    min-width: 0;
  }
  .valor-parte {
    min-width: 0;
    height: 44px;
  }
  .valor-parte input {
    font-size: 17px;
  }
  .valor-linha .bt {
    flex: none;
    height: 44px;
  }
  .situacao {
    flex-wrap: wrap;
  }
}
</style>
