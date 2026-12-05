<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import FolhaAcoes, { type AcaoFolha } from '@/components/comum/FolhaAcoes.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { financeiroApi, NOMES_DESPESA, type ContasPagar, type Despesa } from '@/services/financeiro/financeiro'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { moeda } from '@/utils/formatacao'
import DialogDespesa from '../DialogDespesa.vue'
import Kpi from '../Kpi.vue'
import { dataLocal, textoData, type Intervalo } from '../periodo'

/** Contas a pagar: o que venceu, o que vence logo, o que já foi pago no período. */
const props = defineProps<{ intervalo: Intervalo }>()
const emit = defineEmits<{ mudou: [dados: ContasPagar] }>()
const { pode } = usePermissao()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()
const celular = useCelular()

const dados = ref<ContasPagar | null>(null)
const carregando = ref(false)
const formulario = ref<{ despesa: Despesa | null } | null>(null)
const pagando = ref<{ despesa: Despesa; data: string } | null>(null)
const opcoesDe = ref<Despesa | null>(null)
const enviando = ref(false)
const todasPagas = ref(false)
const LIMITE = 8

async function carregar() {
  carregando.value = true
  try {
    dados.value = await financeiroApi.contasPagar(props.intervalo.atual)
    emit('mudou', dados.value)
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregando.value = false
  }
}
watch(() => props.intervalo, carregar, { immediate: true })

const hoje = textoData(new Date())
function diasAte(venc: string) {
  return Math.round((dataLocal(venc).getTime() - dataLocal(hoje).getTime()) / 86_400_000)
}
function quando(d: Despesa) {
  const n = diasAte(d.vencimento)
  if (n === 0) return 'vence hoje'
  if (n === 1) return 'vence amanhã'
  if (n > 1) return `vence em ${n} dias`
  return n === -1 ? 'venceu ontem' : `venceu há ${-n} dias`
}
const MESES = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez']
const diaMes = (iso: string) => {
  const d = dataLocal(iso.slice(0, 10))
  return { dia: String(d.getDate()).padStart(2, '0'), mes: MESES[d.getMonth()] }
}
const pagoEmCurto = (iso: string) => new Date(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: 'short' }).replace('.', '')

const grupos = computed(() => {
  const l = dados.value?.pendentes ?? []
  const g = [
    { id: 'vencidas', nome: 'Vencidas', itens: l.filter((d) => diasAte(d.vencimento) < 0) },
    { id: 'semana', nome: 'Próximos 7 dias', itens: l.filter((d) => diasAte(d.vencimento) >= 0 && diasAte(d.vencimento) <= 7) },
    { id: 'depois', nome: 'Mais adiante', itens: l.filter((d) => diasAte(d.vencimento) > 7) },
  ]
  return g.filter((x) => x.itens.length).map((x) => ({ ...x, total: x.itens.reduce((s, d) => s + d.valor, 0) }))
})
const maxCategoria = computed(() => Math.max(1, ...(dados.value?.porCategoria ?? []).map((c) => c.valor)))

function acoes(d: Despesa): AcaoFolha[] {
  const a: AcaoFolha[] = []
  if (pode('FINANCEIRO_CRIAR')) {
    if (d.situacao === 'PAGA') a.push({ id: 'desfazer', rotulo: 'Desfazer pagamento', descricao: 'Volta para a lista a pagar', icone: 'desfazer' })
    else a.push({ id: 'pagar', rotulo: `Pagar ${moeda(d.valor)}`, descricao: 'Marca como paga', icone: 'pagar', destaque: true })
    a.push({ id: 'editar', rotulo: 'Editar', descricao: 'Descrição, valor, vencimento', icone: 'editar' })
  }
  if (pode('FINANCEIRO_EXCLUIR')) a.push({ id: 'excluir', rotulo: 'Excluir', descricao: 'Remove a conta', icone: 'excluir', perigo: true })
  return a
}
async function escolher(id: string) {
  const d = opcoesDe.value!
  opcoesDe.value = null
  if (id === 'pagar') pagar(d)
  else if (id === 'editar') formulario.value = { despesa: d }
  else if (id === 'desfazer') await desfazer(d)
  else if (id === 'excluir') await excluir(d)
}

function pagar(d: Despesa) {
  pagando.value = { despesa: d, data: hoje }
}
async function confirmarPagamento() {
  const p = pagando.value!
  enviando.value = true
  try {
    let quando: string | undefined
    if (p.data !== hoje) {
      const x = dataLocal(p.data)
      x.setHours(12)
      quando = x.toISOString()
    }
    await financeiroApi.pagarDespesa(p.despesa.id, quando)
    aviso.sucesso(p.despesa.recorrente ? 'Paga · a do mês que vem já está na lista' : 'Conta paga')
    pagando.value = null
    await carregar()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    enviando.value = false
  }
}
async function desfazer(d: Despesa) {
  try {
    await financeiroApi.desfazerPagamento(d.id)
    aviso.sucesso('Pagamento desfeito')
    await carregar()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
async function excluir(d: Despesa) {
  if (!(await dialogo.confirmar('Excluir conta', `Excluir "${d.descricao}" (${moeda(d.valor)})?`))) return
  try {
    await financeiroApi.excluirDespesa(d.id)
    aviso.sucesso('Conta excluída')
    await carregar()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
async function depoisDeSalvar() {
  formulario.value = null
  await carregar()
}
</script>

<template>
  <div class="secao" :class="{ carregando }">
    <div data-tutorial="fin-contas" class="fin-kpis quatro">
      <Kpi rotulo="Vencidas" :valor="moeda(dados?.vencido)" :tom="dados?.qtdVencidas ? 'alerta' : undefined" :detalhe="dados ? (dados.qtdVencidas ? `${dados.qtdVencidas} ${dados.qtdVencidas === 1 ? 'conta' : 'contas'} — pague ou renegocie` : 'Nenhuma conta vencida ✓') : ''" />
      <Kpi rotulo="Vencem em 7 dias" :valor="moeda(dados?.proximos7)" :detalhe="dados?.venceHoje ? `${moeda(dados.venceHoje)} vence hoje` : 'de hoje até daqui a uma semana'" />
      <Kpi rotulo="Total a pagar" :valor="moeda(dados?.pendenteTotal)" :detalhe="`${dados?.pendentes.length ?? 0} ${dados?.pendentes.length === 1 ? 'conta pendente' : 'contas pendentes'}`" />
      <Kpi rotulo="Pago no período" :valor="moeda(dados?.pagoNoPeriodo)" :detalhe="`${dados?.pagas.length ?? 0} ${dados?.pagas.length === 1 ? 'pagamento' : 'pagamentos'}`" />
    </div>

    <div class="fin-meio listas">
      <section class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>A pagar</h2>
            <p>Todas as contas pendentes, da que vence primeiro</p>
          </div>
          <button v-if="pode('FINANCEIRO_CRIAR')" type="button" data-tutorial="fin-nova-conta" class="bt bt-primario pequeno nova" @click="formulario = { despesa: null }">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
            Nova conta
          </button>
        </header>

        <div v-if="grupos.length" class="grupos">
          <section v-for="g in grupos" :key="g.id" class="grupo" :class="g.id">
            <h3><span>{{ g.nome }}</span><b>{{ moeda(g.total) }}</b></h3>
            <ul>
              <li v-for="d in g.itens" :key="d.id" class="conta" :class="d.situacao.toLowerCase()">
                <button v-if="celular" type="button" class="tocar" :aria-label="`Opções de ${d.descricao}`" @click="opcoesDe = d" />
                <span class="data">
                  <b>{{ diaMes(d.vencimento).dia }}</b>
                  <small>{{ diaMes(d.vencimento).mes }}</small>
                </span>
                <span class="info">
                  <strong>{{ d.descricao }}</strong>
                  <small>
                    <span class="quando">{{ quando(d) }}</span> · {{ NOMES_DESPESA[d.categoria] }}
                    <template v-if="d.recorrente"> · <span class="mensal" title="Repete todo mês">↻ mensal</span></template>
                    <template v-if="d.observacao && !celular"> · {{ d.observacao }}</template>
                  </small>
                </span>
                <b class="valor">{{ moeda(d.valor) }}</b>
                <svg v-if="celular" class="seta" width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
                <span v-if="!celular" class="acoes">
                  <button v-if="pode('FINANCEIRO_CRIAR')" type="button" class="bt pequeno pagar" @click="pagar(d)">Pagar</button>
                  <button v-if="pode('FINANCEIRO_CRIAR')" type="button" class="icone" :aria-label="`Editar ${d.descricao}`" title="Editar" @click="formulario = { despesa: d }">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" aria-hidden="true"><path d="M4 20h4L19 9l-4-4L4 16z" /><path d="M13.5 6.5l4 4" /></svg>
                  </button>
                  <button v-if="pode('FINANCEIRO_EXCLUIR')" type="button" class="icone perigo" :aria-label="`Excluir ${d.descricao}`" title="Excluir" @click="excluir(d)">
                    <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
                  </button>
                </span>
              </li>
            </ul>
          </section>
        </div>
        <div v-else-if="dados" class="fin-vazio">
          <strong>Nada a pagar ✓</strong>
          <span>Cadastre aluguel, salários e boletos para não perder nenhum vencimento.</span>
        </div>
      </section>

      <div class="fin-coluna">
        <section class="fin-cartao">
          <header class="fin-cab">
            <div>
              <h2>Pagas no período</h2>
              <p>{{ moeda(dados?.pagoNoPeriodo) }} em {{ dados?.pagas.length ?? 0 }} {{ dados?.pagas.length === 1 ? 'pagamento' : 'pagamentos' }}</p>
            </div>
          </header>
          <ul v-if="dados?.porCategoria.length" class="barras">
            <li v-for="c in dados.porCategoria" :key="c.categoria">
              <span class="nome">{{ NOMES_DESPESA[c.categoria] }}</span>
              <span class="trilho"><i :style="{ width: `${(c.valor / maxCategoria) * 100}%` }" /></span>
              <b>{{ moeda(c.valor) }}</b>
            </li>
          </ul>
          <ul v-if="dados?.pagas.length" class="pagas">
            <li v-for="d in celular && !todasPagas ? dados.pagas.slice(0, LIMITE) : dados.pagas" :key="d.id">
              <button v-if="celular" type="button" class="tocar" :aria-label="`Opções de ${d.descricao}`" @click="opcoesDe = d" />
              <span class="info">
                <strong>{{ d.descricao }}</strong>
                <small>{{ pagoEmCurto(d.pagoEm!) }} · {{ NOMES_DESPESA[d.categoria] }}</small>
              </span>
              <b>{{ moeda(d.valor) }}</b>
              <button v-if="!celular && pode('FINANCEIRO_CRIAR')" type="button" class="icone" :aria-label="`Desfazer pagamento de ${d.descricao}`" title="Desfazer pagamento" @click="desfazer(d)">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 14L4 9l5-5" /><path d="M4 9h10a6 6 0 0 1 0 12h-3" /></svg>
              </button>
            </li>
          </ul>
          <button v-if="celular && (dados?.pagas.length ?? 0) > LIMITE" type="button" class="ver-todos" @click="todasPagas = !todasPagas">{{ todasPagas ? 'Mostrar menos' : `Ver todos os ${dados?.pagas.length} pagamentos` }}</button>
          <p v-if="dados && !dados.pagas.length" class="fin-vazio">Nenhum pagamento no período.</p>
        </section>
      </div>
    </div>

    <DialogDespesa v-if="formulario" :despesa="formulario.despesa" @fechar="formulario = null" @salvo="depoisDeSalvar" />

    <ModalBase v-if="pagando" titulo="Pagar conta" largura="440px" @fechar="pagando = null">
      <div class="pagar-conta">
        <div class="resumo-pagar">
          <span>
            <strong>{{ pagando.despesa.descricao }}</strong>
            <small>{{ quando(pagando.despesa) }} · {{ NOMES_DESPESA[pagando.despesa.categoria] }}</small>
          </span>
          <b>{{ moeda(pagando.despesa.valor) }}</b>
        </div>
        <label class="campo">
          <span class="campo-rotulo">Data do pagamento</span>
          <input v-model="pagando.data" type="date" class="entrada" :max="hoje" />
        </label>
        <p v-if="pagando.despesa.recorrente" class="nota">↻ Conta mensal: ao confirmar, a do mês seguinte já entra na lista.</p>
      </div>
      <template #rodape>
        <button type="button" class="bt acao" @click="pagando = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="enviando || !pagando.data" @click="confirmarPagamento">Confirmar pagamento</button>
      </template>
    </ModalBase>

    <FolhaAcoes v-if="opcoesDe" :titulo="opcoesDe.descricao" :subtitulo="`${moeda(opcoesDe.valor)} · ${opcoesDe.situacao === 'PAGA' ? 'paga' : quando(opcoesDe)}`" :acoes="acoes(opcoesDe)" @fechar="opcoesDe = null" @escolher="escolher" />
  </div>
</template>

<style scoped>
.secao {
  display: grid;
  gap: 16px;
  transition: opacity var(--transicao);
}
.secao.carregando {
  opacity: 0.6;
}
.nova {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.grupos {
  display: grid;
  gap: 18px;
}
.grupo h3 {
  display: flex;
  justify-content: space-between;
  margin: 0 0 6px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.grupo.vencidas h3 {
  color: var(--cor-perigo);
}
.grupo ul,
.pagas,
.barras {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
}
.conta {
  position: relative;
  display: grid;
  grid-template-columns: 44px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-top: 1px solid var(--cor-linha);
}
.conta:first-child {
  border-top: 0;
}
.tocar {
  position: absolute;
  inset: 0;
  z-index: 1;
  border: 0;
  background: none;
  cursor: pointer;
}
.data {
  display: grid;
  place-items: center;
  height: 44px;
  border-radius: 12px;
  background: var(--cor-painel-2);
  line-height: 1.05;
}
.data b {
  font-size: 16px;
}
.data small {
  font-size: 10px;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.vencida .data {
  background: color-mix(in srgb, var(--cor-perigo) 16%, var(--cor-painel-2));
  color: var(--cor-perigo);
}
.info {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.info strong {
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.info small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.vencida .quando {
  color: var(--cor-perigo);
  font-weight: 600;
}
.valor {
  font-variant-numeric: tabular-nums;
}
.mensal {
  white-space: nowrap;
}
.acoes {
  display: flex;
  align-items: center;
  gap: 4px;
}
.pagar {
  height: 32px;
  padding: 0 14px;
}
.icone {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 9px;
  background: none;
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.icone:hover {
  background: var(--cor-painel-2);
  color: var(--cor-texto);
}
.icone.perigo:hover {
  color: var(--cor-perigo);
}
.barras {
  gap: 4px;
  margin-bottom: 12px;
}
.barras li {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr) 96px;
  align-items: center;
  gap: 10px;
  font-size: 13px;
}
.barras .nome {
  color: var(--cor-texto-apagado);
}
.barras .trilho {
  height: 10px;
}
.barras .trilho i {
  display: block;
  height: 100%;
  min-width: 3px;
  border-radius: 0 4px 4px 0;
  background: var(--viz-1);
}
.barras b {
  text-align: right;
  font-variant-numeric: tabular-nums;
}
/*
 * PC: "A pagar" e "Pagas no período" com a mesma altura (cabe na tela); a lista rola por dentro quando passa disso.
 */
@media (min-width: 701px) {
  .listas > .fin-cartao,
  .listas > .fin-coluna {
    height: clamp(460px, calc(100vh - 300px), 760px);
  }
  .listas .fin-cartao {
    min-height: 0;
  }
  .grupos,
  .pagas {
    flex: 1;
    min-height: 0;
    overflow-y: auto;
    margin-right: -10px;
    padding-right: 10px;
    scrollbar-width: thin;
    scrollbar-color: var(--cor-linha) transparent;
  }
  .grupo h3 {
    position: sticky;
    top: 0;
    z-index: 1;
    padding: 4px 0;
    background: var(--cor-painel);
  }
}
.pagas li {
  position: relative;
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  border-top: 1px solid var(--cor-linha);
}
.pagas b {
  font-variant-numeric: tabular-nums;
}
.pagar-conta {
  display: grid;
  gap: 14px;
}
.resumo-pagar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 16px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.resumo-pagar span {
  display: grid;
  gap: 2px;
}
.resumo-pagar small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.resumo-pagar b {
  font-size: 22px;
}
.nota {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .conta {
    grid-template-columns: 44px minmax(0, 1fr) auto 14px;
    gap: 10px;
  }
  .seta {
    color: var(--cor-texto-apagado);
  }
  .info strong,
  .info small {
    white-space: normal;
  }
  .pagas {
    max-height: none;
  }
  .ver-todos {
    align-self: center;
    height: 40px;
    padding: 0 16px;
    border: 1px solid var(--cor-linha);
    border-radius: 12px;
    background: none;
    color: var(--cor-texto);
    font-family: inherit;
    font-size: 13px;
    font-weight: 600;
  }
  .nova {
    padding: 0 12px;
  }
  .acao {
    min-width: 0;
  }
}
</style>
