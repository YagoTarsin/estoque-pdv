<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { ehCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { NOMES_METODO, vendasApi, type VendaDetalhe, type VendaResumo } from '@/services/vendas/vendas'
import { useAvisoStore } from '@/stores/aviso'
import { useCaixaStore } from '@/stores/caixa'
import { diaCurto, hora, moeda } from '@/utils/formatacao'
import { prenderVoltar } from '@/utils/voltar'

/**
 * Últimas 30 vendas, agrupadas por dia, em cartões (número, hora, itens, formas de pagamento, total).
 * Tocar numa venda abre o detalhe (itens, pagamentos, troco, quem vendeu) com o cancelamento.
 */
const emit = defineEmits<{ fechar: []; cancelada: [] }>()
const { pode } = usePermissao()
const aviso = useAvisoStore()
const caixa = useCaixaStore()

const vendas = ref<VendaResumo[]>([])
const carregando = ref(true)
const erro = ref('')
const aberta = ref<VendaDetalhe | null>(null)
const carregandoDetalhe = ref(false)
const confirmando = ref(false)
const motivo = ref('')
const cancelandoAgora = ref(false)

const FUSO = 'America/Sao_Paulo'
const chaveDia = (iso: string) => new Date(iso).toLocaleDateString('en-CA', { timeZone: FUSO })
function nomeDia(iso: string) {
  const hoje = chaveDia(new Date().toISOString())
  const ontem = chaveDia(new Date(Date.now() - 86_400_000).toISOString())
  const d = chaveDia(iso)
  return d === hoje ? 'Hoje' : d === ontem ? 'Ontem' : diaCurto(iso)
}

const grupos = computed(() => {
  const mapa = new Map<string, { nome: string; vendas: VendaResumo[]; total: number }>()
  for (const v of vendas.value) {
    const k = chaveDia(v.realizadaEm)
    if (!mapa.has(k)) mapa.set(k, { nome: nomeDia(v.realizadaEm), vendas: [], total: 0 })
    const g = mapa.get(k)!
    g.vendas.push(v)
    if (v.situacao !== 'CANCELADA') g.total += v.total
  }
  return [...mapa.values()]
})
const concluidas = computed(() => vendas.value.filter((v) => v.situacao !== 'CANCELADA'))
const totalConcluidas = computed(() => concluidas.value.reduce((s, v) => s + v.total, 0))

const metodosDe = (texto: string | null) => (texto ?? '').split(' + ').filter(Boolean)
const nomeMetodo = (m: string) => NOMES_METODO[m] ?? m
const titulo = computed(() => (aberta.value ? `Venda nº ${aberta.value.numero}` : 'Últimas vendas'))
const subtitulo = computed(() => {
  const v = aberta.value
  if (!v) return 'As 30 vendas mais recentes'
  return `${nomeDia(v.realizadaEm)}, ${hora(v.realizadaEm)} · ${v.origem === 'CONTA' ? 'fechamento de conta' : 'balcão'} · ${v.usuario}`
})
const qtdItens = computed(() => (aberta.value?.itens ?? []).reduce((s, i) => s + i.quantidade, 0))

async function carregar() {
  try {
    vendas.value = await vendasApi.ultimas(30)
    erro.value = ''
  } catch (e) {
    erro.value = mensagemDeErro(e)
  } finally {
    carregando.value = false
  }
}

async function abrir(v: VendaResumo) {
  carregandoDetalhe.value = true
  try {
    aberta.value = await vendasApi.detalhe(v.id)
    confirmando.value = false
    motivo.value = ''
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregandoDetalhe.value = false
  }
}

async function cancelar() {
  const v = aberta.value
  if (!v) return
  cancelandoAgora.value = true
  try {
    aberta.value = await vendasApi.cancelar(v.id, motivo.value.trim() || undefined)
    aviso.sucesso(`Venda ${v.numero} cancelada e estoque devolvido`)
    confirmando.value = false
    await Promise.all([carregar(), caixa.recarregar()])
    emit('cancelada')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    cancelandoAgora.value = false
  }
}

function voltarOuFechar() {
  if (aberta.value) aberta.value = null
  else emit('fechar')
}

// no celular o "voltar" do aparelho sai do detalhe e volta para a lista
let soltarDetalhe: (() => void) | null = null
watch(aberta, (atual, antes) => {
  if (atual && !antes && ehCelular()) {
    soltarDetalhe = prenderVoltar(() => {
      soltarDetalhe = null
      aberta.value = null
    })
  }
  if (!atual && soltarDetalhe) {
    soltarDetalhe()
    soltarDetalhe = null
  }
})
onBeforeUnmount(() => soltarDetalhe?.())
onMounted(carregar)
</script>

<template>
  <ModalBase :titulo="titulo" :subtitulo="subtitulo" largura="760px" @fechar="voltarOuFechar">
    <!-- ========== detalhe ========== -->
    <div v-if="aberta" class="detalhe numeros">
      <div v-if="aberta.situacao === 'CANCELADA'" class="faixa-cancelada">
        <strong>Venda cancelada</strong>
        <span>{{ aberta.motivoCancelamento || 'Sem motivo informado' }} · o estoque foi devolvido</span>
      </div>

      <section class="bloco">
        <p class="rotulo">{{ qtdItens }} {{ qtdItens === 1 ? 'item' : 'itens' }}</p>
        <div v-for="(i, n) in aberta.itens" :key="n" class="linha-item">
          <span class="qtd">{{ i.quantidade }}×</span>
          <span class="nome-item">{{ i.nome }}<small>{{ moeda(i.precoUnitario) }} cada</small></span>
          <b>{{ moeda(i.subtotal) }}</b>
        </div>
        <div class="contas">
          <div v-if="aberta.desconto > 0" class="linha"><span>Subtotal</span><span>{{ moeda(aberta.subtotal) }}</span></div>
          <div v-if="aberta.desconto > 0" class="linha desconto"><span>Desconto</span><span>− {{ moeda(aberta.desconto) }}</span></div>
          <div class="linha total"><span>Total</span><strong>{{ moeda(aberta.total) }}</strong></div>
        </div>
      </section>

      <section class="bloco">
        <p class="rotulo">Pagamento</p>
        <div v-for="(p, n) in aberta.pagamentos" :key="n" class="linha-pag">
          <span class="selo-metodo" :class="p.metodo.toLowerCase()">{{ nomeMetodo(p.metodo) }}<template v-if="p.tipoCartao"> · {{ p.tipoCartao === 'DEBITO' ? 'débito' : 'crédito' }}</template></span>
          <span class="pag-extra">
            <template v-if="p.metodo === 'DINHEIRO' && p.valorRecebido">recebido {{ moeda(p.valorRecebido) }}<template v-if="p.troco"> · troco {{ moeda(p.troco) }}</template></template>
          </span>
          <b>{{ moeda(p.valor) }}</b>
        </div>
      </section>

      <p class="rodape-info">Terminal {{ aberta.terminal ?? '—' }} · vendida por {{ aberta.usuario }}</p>

      <section v-if="confirmando" class="confirmar">
        <strong>Cancelar a venda nº {{ aberta.numero }} ({{ moeda(aberta.total) }})?</strong>
        <span>O estoque volta (insumos da ficha e chopp do barril na torneira) e a venda sai do caixa.</span>
        <label class="campo">
          <span class="campo-rotulo">Motivo <i>(opcional)</i></span>
          <input v-model="motivo" class="entrada" maxlength="200" placeholder="Ex.: lançada errado" autofocus />
        </label>
      </section>
    </div>

    <!-- ========== lista ========== -->
    <template v-else>
      <p v-if="carregando" class="apagado">Carregando…</p>
      <p v-else-if="erro" class="erro">{{ erro }}</p>
      <div v-else-if="!vendas.length" class="vazio">
        <strong>Nenhuma venda ainda</strong>
        <span>As vendas do Caixa e os fechamentos de conta aparecem aqui.</span>
      </div>
      <div v-else class="lista numeros">
        <p class="resumo">{{ concluidas.length }} {{ concluidas.length === 1 ? 'venda' : 'vendas' }} · <b>{{ moeda(totalConcluidas) }}</b><template v-if="concluidas.length < vendas.length"> · {{ vendas.length - concluidas.length }} cancelada{{ vendas.length - concluidas.length === 1 ? '' : 's' }}</template></p>
        <section v-for="g in grupos" :key="g.nome" class="dia">
          <div class="cab-dia">
            <h3>{{ g.nome }}</h3>
            <span>{{ moeda(g.total) }}</span>
          </div>
          <button v-for="v in g.vendas" :key="v.id" type="button" class="venda" :class="{ cancelada: v.situacao === 'CANCELADA' }" :disabled="carregandoDetalhe" @click="abrir(v)">
            <span class="num">
              <strong>Nº {{ v.numero }}</strong>
              <small>{{ hora(v.realizadaEm) }}</small>
            </span>
            <span class="meio">
              <span class="itens-txt">{{ v.itens ?? '—' }}</span>
              <span class="metodos">
                <span v-if="v.situacao === 'CANCELADA'" class="selo-metodo cancelada">Cancelada</span>
                <template v-else>
                  <span v-for="m in metodosDe(v.metodos)" :key="m" class="selo-metodo" :class="m.toLowerCase()">{{ nomeMetodo(m) }}</span>
                </template>
                <span v-if="v.origem === 'CONTA'" class="selo-metodo conta">Conta</span>
              </span>
            </span>
            <span class="valor">{{ moeda(v.total) }}</span>
            <svg class="seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
          </button>
        </section>
      </div>
    </template>

    <template #rodape>
      <template v-if="aberta">
        <template v-if="confirmando">
          <button type="button" class="bt acao" @click="confirmando = false">Não cancelar</button>
          <button type="button" class="bt bt-perigo acao" :disabled="cancelandoAgora" @click="cancelar">Cancelar venda</button>
        </template>
        <template v-else>
          <button type="button" class="bt acao" @click="aberta = null">Voltar à lista</button>
          <button v-if="aberta.situacao !== 'CANCELADA' && pode('VENDAS_CANCELAR')" type="button" class="bt acao perigo-contorno" @click="confirmando = true">Cancelar venda</button>
        </template>
      </template>
      <button v-else type="button" class="bt bt-primario acao" @click="emit('fechar')">Fechar</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.apagado {
  margin: 0;
  color: var(--cor-texto-apagado);
}
.erro {
  margin: 0;
  color: var(--cor-perigo);
}
.vazio {
  display: grid;
  gap: 6px;
  padding: 40px 16px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  text-align: center;
  color: var(--cor-texto-apagado);
}
.vazio strong {
  color: var(--cor-texto);
}

/* lista */
.lista {
  display: grid;
  gap: 18px;
}
.resumo {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.resumo b {
  color: var(--cor-texto);
}
.dia {
  display: grid;
  gap: 8px;
}
.cab-dia {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  padding: 0 4px;
}
.cab-dia h3 {
  margin: 0;
  font-size: 13px;
  font-weight: 700;
  text-transform: capitalize;
}
.cab-dia span {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.venda {
  display: grid;
  grid-template-columns: 70px minmax(0, 1fr) auto 18px;
  align-items: center;
  gap: 14px;
  padding: 12px 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--transicao);
}
.venda:hover:not(:disabled) {
  border-color: var(--cor-texto-apagado);
}
.venda:disabled {
  cursor: progress;
}
.num {
  display: grid;
  gap: 2px;
}
.num strong {
  font-size: 14px;
}
.num small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.meio {
  min-width: 0;
  display: grid;
  gap: 6px;
}
.itens-txt {
  font-size: 13px;
  color: var(--cor-texto-apagado);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.metodos {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.selo-metodo {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 11px;
  font-weight: 700;
  color: var(--cor-texto-apagado);
}
.selo-metodo.dinheiro {
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 14%, transparent);
}
.selo-metodo.cartao {
  color: var(--cor-info);
  background: color-mix(in srgb, var(--cor-info) 14%, transparent);
}
.selo-metodo.pix {
  color: var(--cor-pix);
  background: color-mix(in srgb, var(--cor-pix) 16%, transparent);
}
.selo-metodo.cancelada {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
}
.valor {
  font-size: 16px;
  font-weight: 700;
}
.cancelada .valor {
  text-decoration: line-through;
  color: var(--cor-texto-apagado);
}
.cancelada .num,
.cancelada .itens-txt {
  opacity: 0.6;
}
.seta {
  color: var(--cor-texto-apagado);
}

/* detalhe */
.detalhe {
  display: grid;
  gap: 14px;
}
.faixa-cancelada {
  display: grid;
  gap: 2px;
  padding: 12px 16px;
  border-radius: 14px;
  background: color-mix(in srgb, var(--cor-perigo) 12%, var(--cor-painel));
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.faixa-cancelada strong {
  font-size: 15px;
  color: var(--cor-perigo);
}
.bloco {
  display: grid;
  gap: 10px;
  padding: 16px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.rotulo {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.02em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.linha-item {
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr) auto;
  gap: 8px;
  align-items: baseline;
  font-size: 14px;
}
.qtd {
  color: var(--cor-texto-apagado);
}
.nome-item {
  display: grid;
  gap: 1px;
}
.nome-item small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.contas {
  display: grid;
  gap: 6px;
  margin-top: 4px;
  padding-top: 12px;
  border-top: 1px dashed var(--cor-linha);
}
.linha {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.linha.desconto {
  color: var(--cor-sucesso);
}
.linha.total {
  align-items: baseline;
  color: var(--cor-texto);
  font-weight: 600;
}
.linha.total strong {
  font-size: 26px;
  letter-spacing: -0.02em;
}
.linha-pag {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 14px;
}
.pag-extra {
  flex: 1;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.rodape-info {
  margin: 0;
  font-size: 12px;
  color: var(--cor-texto-apagado);
  text-align: center;
}
.confirmar {
  display: grid;
  gap: 8px;
  padding: 16px;
  border: 1px solid color-mix(in srgb, var(--cor-perigo) 50%, var(--cor-linha));
  border-radius: var(--raio-l);
  background: color-mix(in srgb, var(--cor-perigo) 6%, var(--cor-painel));
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.confirmar strong {
  font-size: 15px;
  color: var(--cor-texto);
}
.campo-rotulo i {
  font-style: normal;
  font-weight: 400;
  text-transform: none;
}
.acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
.perigo-contorno {
  color: var(--cor-perigo);
  border-color: color-mix(in srgb, var(--cor-perigo) 55%, var(--cor-linha));
}

/* celular: cartão em duas linhas — nº/hora e valor em cima; itens e selos embaixo */
@media (max-width: 700px) {
  .venda {
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas:
      'num valor'
      'meio meio';
    gap: 8px 12px;
    padding: 12px;
  }
  .num {
    grid-area: num;
    display: flex;
    align-items: baseline;
    gap: 8px;
  }
  .num strong {
    font-size: 15px;
  }
  .meio {
    grid-area: meio;
  }
  .itens-txt {
    white-space: normal;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
  }
  .valor {
    grid-area: valor;
    font-size: 17px;
  }
  .seta {
    display: none;
  }
  .venda:active:not(:disabled) {
    background: var(--cor-painel-2);
  }
  .acao {
    min-width: 0;
  }
}
</style>
