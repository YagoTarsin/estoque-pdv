<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { mensagemDeErro } from '@/api/http'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { contasApi, type ContaResumo } from '@/services/contas/contas'
import { financeiroApi, type TurnoCaixa } from '@/services/financeiro/financeiro'
import { useAvisoStore } from '@/stores/aviso'
import { moeda } from '@/utils/formatacao'
import Kpi from '../Kpi.vue'
import type { Intervalo } from '../periodo'

/** Caixa: a conferência de cada turno (sobras e faltas), sangrias e o que está em aberto nas contas. */
const props = defineProps<{ intervalo: Intervalo }>()
const aviso = useAvisoStore()
const router = useRouter()
const { pode } = usePermissao()

const turnos = ref<TurnoCaixa[]>([])
const contas = ref<ContaResumo[]>([])
const carregando = ref(false)
const todos = ref(false)
const celular = useCelular()
const LIMITE = 8

async function carregar() {
  carregando.value = true
  try {
    ;[turnos.value, contas.value] = await Promise.all([
      financeiroApi.caixas(props.intervalo.atual),
      pode('CONTAS_VER') ? contasApi.abertas() : Promise.resolve([]),
    ])
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregando.value = false
  }
}
watch(() => props.intervalo, carregar, { immediate: true })

const fechados = computed(() => turnos.value.filter((t) => t.diferenca !== null))
const saldo = computed(() => fechados.value.reduce((s, t) => s + (t.diferenca ?? 0), 0))
const comDiferenca = computed(() => fechados.value.filter((t) => Math.abs(t.diferenca ?? 0) >= 0.01))
const faltas = computed(() => comDiferenca.value.filter((t) => (t.diferenca ?? 0) < 0).reduce((s, t) => s + (t.diferenca ?? 0), 0))
const sangrias = computed(() => turnos.value.reduce((s, t) => s + t.sangrias, 0))
const aReceber = computed(() => contas.value.reduce((s, c) => s + c.total, 0))
const maiorDif = computed(() => Math.max(1, ...fechados.value.map((t) => Math.abs(t.diferenca ?? 0))))

/** Barras de diferença por turno (mais antigo à esquerda): para cima = sobra, para baixo = falta. */
const serie = computed(() => [...fechados.value].reverse())

const dia = (iso: string) => new Date(iso).toLocaleDateString('pt-BR', { weekday: 'short', day: '2-digit', month: '2-digit' }).replace('.', '')
const hora = (iso: string | null) => (iso ? new Date(iso).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }) : '…')
function textoDif(v: number | null) {
  if (v === null) return 'em aberto'
  if (Math.abs(v) < 0.01) return 'conferido'
  return `${v > 0 ? 'sobra' : 'falta'} ${moeda(Math.abs(v))}`
}
</script>

<template>
  <div class="secao" :class="{ carregando }">
    <div class="fin-kpis quatro">
      <Kpi rotulo="Saldo da conferência" :valor="moeda(saldo)" :tom="saldo < -0.009 ? 'neg' : undefined" :detalhe="`${fechados.length} ${fechados.length === 1 ? 'caixa fechado' : 'caixas fechados'}`" />
      <Kpi rotulo="Caixas com diferença" :valor="String(comDiferenca.length)" :detalhe="faltas ? `faltas somam ${moeda(Math.abs(faltas))}` : 'nenhuma falta ✓'" />
      <Kpi rotulo="Sangrias" :valor="moeda(sangrias)" :detalhe="'retiradas do caixa no período'" />
      <Kpi rotulo="A receber em contas" :valor="moeda(aReceber)" :detalhe="`${contas.length} ${contas.length === 1 ? 'conta aberta agora' : 'contas abertas agora'}`" />
    </div>

    <section data-tutorial="fin-caixa" class="fin-cartao">
      <header class="fin-cab">
        <div>
          <h2>Diferença por caixa</h2>
          <p>Declarado no fechamento − esperado (dinheiro, cartão e Pix). Para cima sobrou, para baixo faltou.</p>
        </div>
      </header>
      <div v-if="serie.length" class="diferencas" role="img" :aria-label="`Diferença de ${serie.length} caixas`">
        <div class="zero" />
        <span v-for="(t, i) in serie" :key="t.id" class="coluna" :title="`${dia(t.abertoEm)}: ${textoDif(t.diferenca)}`">
          <small v-if="serie.length <= 16 || i % Math.ceil(serie.length / 12) === 0" class="rot">{{ new Date(t.abertoEm).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' }) }}</small>
          <i v-if="(t.diferenca ?? 0) > 0.009" class="sobra" :style="{ height: `${((t.diferenca ?? 0) / maiorDif) * 50}%` }" />
          <i v-else-if="(t.diferenca ?? 0) < -0.009" class="falta" :style="{ height: `${(Math.abs(t.diferenca ?? 0) / maiorDif) * 50}%` }" />
          <i v-else class="ok" />
        </span>
      </div>
      <div v-if="serie.length" class="legenda">
        <span><i class="sobra" /> Sobra</span>
        <span><i class="falta" /> Falta</span>
        <span><i class="ok" /> Conferido</span>
      </div>
      <p v-else class="fin-vazio">Nenhum caixa fechado no período.</p>
    </section>

    <div class="fin-meio">
      <section class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Caixas do período</h2>
            <p>{{ turnos.length }} {{ turnos.length === 1 ? 'turno' : 'turnos' }}</p>
          </div>
        </header>
        <ul v-if="turnos.length" class="turnos">
          <li v-for="t in celular && !todos ? turnos.slice(0, LIMITE) : turnos" :key="t.id">
            <span class="quando">
              <strong>{{ dia(t.abertoEm) }}</strong>
              <small>{{ hora(t.abertoEm) }} → {{ hora(t.fechadoEm) }} · {{ t.operador }}</small>
            </span>
            <span class="vendas">
              <b>{{ moeda(t.totalVendas) }}</b>
              <small>{{ t.vendas }} {{ t.vendas === 1 ? 'venda' : 'vendas' }}<template v-if="t.sangrias"> · sangria {{ moeda(t.sangrias) }}</template></small>
            </span>
            <span class="dif" :class="t.diferenca === null ? 'aberto' : Math.abs(t.diferenca) < 0.01 ? 'ok' : t.diferenca > 0 ? 'sobra' : 'falta'" :title="t.observacao ?? undefined">
              {{ textoDif(t.diferenca) }}
            </span>
          </li>
        </ul>
        <button v-if="celular && turnos.length > LIMITE" type="button" class="ver-todos" @click="todos = !todos">{{ todos ? 'Mostrar menos' : `Ver todos os ${turnos.length} caixas` }}</button>
        <p v-if="!turnos.length" class="fin-vazio">Nenhum caixa no período.</p>
      </section>

      <section class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Contas em aberto</h2>
            <p>Consumo lançado que ainda não foi pago</p>
          </div>
          <button v-if="contas.length" type="button" class="bt pequeno" @click="router.push({ name: 'contas' })">Abrir Contas</button>
        </header>
        <ul v-if="contas.length" class="contas">
          <li v-for="c in [...contas].sort((a, b) => b.total - a.total)" :key="c.id">
            <span>{{ c.clienteNome }} <small>#{{ c.numero }}</small></span>
            <b>{{ moeda(c.total) }}</b>
          </li>
        </ul>
        <p v-else class="fin-vazio">Nenhuma conta em aberto. ✓</p>
      </section>
    </div>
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
.diferencas {
  position: relative;
  display: flex;
  align-items: stretch;
  justify-content: center;
  gap: 2px;
  height: 150px;
  margin-bottom: 18px;
}
.zero {
  position: absolute;
  left: 0;
  right: 0;
  top: 50%;
  height: 1px;
  background: color-mix(in srgb, var(--cor-texto) 30%, transparent);
}
.coluna {
  position: relative;
  flex: 1 1 0;
  min-width: 3px;
  max-width: 44px;
}
.coluna .rot {
  position: absolute;
  left: 50%;
  bottom: -18px;
  transform: translateX(-50%);
  font-size: 10px;
  color: var(--cor-texto-apagado);
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
}
.coluna i {
  position: absolute;
  left: 0;
  right: 0;
}
.coluna .sobra {
  bottom: 50%;
  min-height: 3px;
  border-radius: 4px 4px 0 0;
  background: var(--viz-1);
}
.coluna .falta {
  top: calc(50% + 1px);
  min-height: 3px;
  border-radius: 0 0 4px 4px;
  background: var(--cor-perigo);
}
.coluna .ok {
  top: calc(50% - 2px);
  height: 5px;
  border-radius: 3px;
  background: color-mix(in srgb, var(--cor-texto) 22%, transparent);
}
.legenda {
  display: flex;
  gap: 16px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.legenda span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.legenda i {
  width: 10px;
  height: 10px;
  border-radius: 3px;
}
.legenda .sobra {
  background: var(--viz-1);
}
.legenda .falta {
  background: var(--cor-perigo);
}
.legenda .ok {
  background: color-mix(in srgb, var(--cor-texto) 22%, transparent);
}
.turnos,
.contas {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
}
.turnos {
  max-height: 520px;
  overflow-y: auto;
}
.turnos li {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto 120px;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  border-top: 1px solid var(--cor-linha);
}
.turnos li:first-child,
.contas li:first-child {
  border-top: 0;
}
.quando,
.vendas {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.quando strong {
  font-size: 14px;
  text-transform: capitalize;
}
.quando small,
.vendas small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.vendas {
  text-align: right;
}
.vendas b {
  font-variant-numeric: tabular-nums;
}
.dif {
  justify-self: end;
  padding: 4px 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
  background: var(--cor-painel-2);
  color: var(--cor-texto-apagado);
}
.dif.sobra {
  color: var(--viz-1);
  background: color-mix(in srgb, var(--viz-1) 14%, transparent);
}
.dif.falta {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
}
.dif.ok::before {
  content: '✓ ';
}
.contas li {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 0;
  border-top: 1px solid var(--cor-linha);
  font-size: 14px;
}
.contas small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.contas b {
  font-variant-numeric: tabular-nums;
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
@media (max-width: 700px) {
  .turnos {
    max-height: none;
  }
  .turnos li {
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas: 'quando vendas' 'dif dif';
    gap: 6px 12px;
  }
  .quando {
    grid-area: quando;
  }
  .vendas {
    grid-area: vendas;
  }
  .dif {
    grid-area: dif;
    justify-self: start;
  }
  .diferencas {
    height: 110px;
  }
}
</style>
