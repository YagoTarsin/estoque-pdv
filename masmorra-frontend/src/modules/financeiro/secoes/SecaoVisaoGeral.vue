<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { financeiroApi, type ContasPagar, type Dia, type Fechamento, type ResumoMes } from '@/services/financeiro/financeiro'
import { useAvisoStore } from '@/stores/aviso'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import GraficoDias from '../GraficoDias.vue'
import Kpi from '../Kpi.vue'
import { nomeMes, variacao, type Intervalo } from '../periodo'

/** Visão geral: os números do período comparados ao anterior, o dia a dia, a meta do mês e para onde foi o dinheiro. */
const props = defineProps<{ intervalo: Intervalo; contas: ContasPagar | null }>()
const emit = defineEmits<{ ir: [secao: string] }>()
const { pode } = usePermissao()
const aviso = useAvisoStore()
const celular = useCelular()

const atual = ref<Fechamento | null>(null)
const anterior = ref<Fechamento | null>(null)
const dias = ref<Dia[]>([])
const mes = ref<ResumoMes | null>(null)
const carregando = ref(false)
const editandoMeta = ref<string | null>(null)
const salvandoMeta = ref(false)

async function carregar() {
  carregando.value = true
  try {
    const i = props.intervalo
    ;[atual.value, anterior.value, dias.value, mes.value] = await Promise.all([
      financeiroApi.fechamento(i.atual),
      financeiroApi.fechamento(i.anterior),
      financeiroApi.dias(i.atual),
      financeiroApi.mes(i.mes),
    ])
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregando.value = false
  }
}
watch(() => props.intervalo, carregar, { immediate: true })

const pct = (v: number | null | undefined) => `${(v ?? 0).toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%`

// ---------- formas de pagamento (cor fixa por forma, nunca pela posição)
const FORMAS = [
  { id: 'DINHEIRO', nome: 'Dinheiro', cor: 'var(--viz-1)' },
  { id: 'CARTAO', nome: 'Cartão', cor: 'var(--viz-2)' },
  { id: 'PIX', nome: 'Pix', cor: 'var(--viz-3)' },
]
const formas = computed(() => {
  const lista = atual.value?.porMetodo ?? []
  const total = lista.reduce((s, m) => s + m.valor, 0)
  return FORMAS.map((f) => {
    const m = lista.find((x) => x.metodo === f.id)
    return { ...f, valor: m?.valor ?? 0, vendas: m?.vendas ?? 0, parte: total ? ((m?.valor ?? 0) / total) * 100 : 0 }
  })
})

// ---------- para onde foi o dinheiro (cascata horizontal)
const cascata = computed(() => {
  const f = atual.value
  if (!f || !f.receitaBruta) return []
  const base = f.receitaBruta
  const passos = [
    { nome: 'Descontos', valor: f.descontos },
    { nome: 'Custo do que foi vendido', valor: f.cmv },
    { nome: 'Perdas', valor: f.perdas },
    { nome: 'Consumo da casa', valor: f.consumoProprio },
    { nome: 'Despesas pagas', valor: f.despesas },
  ]
  let resto = base
  const linhas: { nome: string; valor: number; ini: number; fim: number; tipo: 'base' | 'saida' | 'resultado' }[] = [
    { nome: 'Faturamento bruto', valor: base, ini: 0, fim: 1, tipo: 'base' },
  ]
  for (const p of passos) {
    const de = resto
    resto -= p.valor
    linhas.push({ nome: p.nome, valor: -p.valor, ini: Math.max(resto, 0) / base, fim: Math.max(de, 0) / base, tipo: 'saida' })
  }
  linhas.push({ nome: 'Resultado', valor: f.resultado, ini: 0, fim: Math.max(f.resultado, 0) / base, tipo: 'resultado' })
  return linhas
})

// ---------- meta do mês
const progresso = computed(() => {
  const r = mes.value
  if (!r?.meta) return null
  const feito = Math.min(r.realizado / r.meta, 1)
  const esperado = r.diasDecorridos / r.diasNoMes
  const ritmo = r.diasDecorridos && r.diasDecorridos < r.diasNoMes ? r.realizado >= r.meta * esperado : r.realizado >= r.meta
  return { feito: feito * 100, esperado: esperado * 100, ritmo }
})
const equilibrio = computed(() => {
  const r = mes.value
  if (!r?.pontoEquilibrio) return null
  return { coberto: r.realizado >= r.pontoEquilibrio, falta: Math.max(r.pontoEquilibrio - r.realizado, 0), parte: Math.min(r.realizado / r.pontoEquilibrio, 1) * 100 }
})

function abrirMeta() {
  editandoMeta.value = mes.value?.meta ? paraCampo(mes.value.meta) : ''
}
async function salvarMeta() {
  salvandoMeta.value = true
  try {
    mes.value = await financeiroApi.salvarMeta(props.intervalo.mes, lerNumero(editandoMeta.value ?? '') || null)
    aviso.sucesso(mes.value.meta ? 'Meta salva' : 'Meta removida')
    editandoMeta.value = null
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    salvandoMeta.value = false
  }
}
</script>

<template>
  <div class="secao" :class="{ carregando }">
    <!-- contas vencidas / vencendo -->
    <button v-if="contas && (contas.qtdVencidas || contas.proximos7)" type="button" class="faixa-alerta" :class="{ grave: contas.qtdVencidas }" @click="emit('ir', 'contas')">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
      <span>
        <template v-if="contas.qtdVencidas"><b>{{ contas.qtdVencidas }} {{ contas.qtdVencidas === 1 ? 'conta vencida' : 'contas vencidas' }}</b> · {{ moeda(contas.vencido) }}</template>
        <template v-if="contas.qtdVencidas && contas.proximos7"> — </template>
        <template v-if="contas.proximos7">{{ moeda(contas.proximos7) }} vencem nos próximos 7 dias</template>
      </span>
      <span class="ver"><template v-if="!celular">Ver contas a pagar </template>→</span>
    </button>

    <div data-tutorial="fin-kpis" class="fin-kpis">
      <Kpi rotulo="Faturamento" :valor="moeda(atual?.receitaLiquida)" :variacao="atual && anterior ? variacao(atual.receitaLiquida, anterior.receitaLiquida) : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Lucro líquido" :valor="moeda(atual?.resultado)" :tom="(atual?.resultado ?? 0) < 0 ? 'neg' : undefined" :variacao="atual && anterior ? variacao(atual.resultado, anterior.resultado) : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Margem líquida" :valor="pct(atual?.margemLiquida)" pp :variacao="atual && anterior && anterior.receitaLiquida ? atual.margemLiquida - anterior.margemLiquida : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Ticket médio" :valor="moeda(atual?.ticketMedio)" :variacao="atual && anterior ? variacao(atual.ticketMedio, anterior.ticketMedio) : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Vendas" :valor="String(atual?.vendas ?? 0)" :variacao="atual && anterior ? variacao(atual.vendas, anterior.vendas) : null" :comparacao="intervalo.comparacao" />
    </div>

    <div class="fin-duas">
      <section data-tutorial="fin-dias" class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Receita e lucro por dia</h2>
            <p>Lucro das vendas = receita − custo do que foi vendido − perdas. Despesas entram no resultado do período.</p>
          </div>
        </header>
        <GraficoDias :dias="dias" :altura="celular ? 190 : 240" />
      </section>

      <section data-tutorial="fin-meta" class="fin-cartao meta">
        <header class="fin-cab">
          <div>
            <h2>Meta de {{ nomeMes(intervalo.mes).split(' de ')[0] }}</h2>
            <p>{{ mes ? `${mes.diasDecorridos} de ${mes.diasNoMes} dias` : '' }}</p>
          </div>
          <button v-if="pode('FINANCEIRO_CRIAR')" type="button" class="bt pequeno" @click="abrirMeta">{{ mes?.meta ? 'Editar' : 'Definir meta' }}</button>
        </header>

        <template v-if="mes">
          <div v-if="mes.meta && progresso" class="meta-numeros">
            <strong>{{ moeda(mes.realizado) }}</strong>
            <span>de {{ moeda(mes.meta) }} · {{ pct(mes.percentualMeta) }}</span>
            <div class="trilho" role="img" :aria-label="`${pct(mes.percentualMeta)} da meta; o esperado até hoje era ${Math.round(progresso.esperado)}%`">
              <i class="feito" :style="{ width: `${progresso.feito}%` }" />
              <i v-if="progresso.esperado > 0 && progresso.esperado < 100" class="esperado" :style="{ left: `${progresso.esperado}%` }" />
            </div>
            <p class="ritmo" :class="progresso.ritmo ? 'bom' : 'ruim'">
              <template v-if="progresso.ritmo">✓ No ritmo da meta</template>
              <template v-else>▼ Abaixo do ritmo<template v-if="mes.necessarioPorDia"> · precisa de {{ moeda(mes.necessarioPorDia) }} por dia</template></template>
            </p>
          </div>
          <div v-else class="meta-vazia">
            <strong>{{ moeda(mes.realizado) }}</strong>
            <span>faturado no mês até agora</span>
            <p>Defina uma meta para acompanhar o ritmo do mês dia a dia.</p>
          </div>

          <dl class="meta-lista">
            <div>
              <dt>Previsão do mês</dt>
              <dd>{{ moeda(mes.previsao) }}</dd>
            </div>
            <div>
              <dt>Média por dia</dt>
              <dd>{{ moeda(mes.mediaDiaria) }}</dd>
            </div>
            <div>
              <dt>Ponto de equilíbrio</dt>
              <dd>{{ mes.pontoEquilibrio ? moeda(mes.pontoEquilibrio) : '—' }}</dd>
            </div>
          </dl>
          <p v-if="equilibrio" class="equilibrio" :class="equilibrio.coberto ? 'bom' : ''">
            <template v-if="equilibrio.coberto">✓ Os custos fixos do mês ({{ moeda(mes.custosFixos) }}) já estão cobertos.</template>
            <template v-else>Faltam {{ moeda(equilibrio.falta) }} de faturamento para cobrir os custos fixos ({{ moeda(mes.custosFixos) }}) com a margem de {{ pct(mes.margemContribuicao) }}.</template>
          </p>
          <p v-else class="equilibrio">Cadastre aluguel, salários e outras contas fixas em Contas a pagar para calcular o ponto de equilíbrio.</p>
        </template>
      </section>
    </div>

    <div class="fin-duas">
      <section data-tutorial="fin-cascata" class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Para onde foi o dinheiro</h2>
            <p>De cada R$ 100 faturados no período</p>
          </div>
        </header>
        <ol v-if="cascata.length" class="cascata">
          <li v-for="l in cascata" :key="l.nome" :class="l.tipo">
            <span class="nome">{{ l.nome }}</span>
            <span class="trilho"><i :class="{ neg: l.tipo === 'resultado' && l.valor < 0 }" :style="{ left: `${l.ini * 100}%`, width: `${Math.max((l.fim - l.ini) * 100, l.valor ? 0.6 : 0)}%` }" /></span>
            <span class="valor" :class="{ neg: l.tipo === 'resultado' && l.valor < 0 }">{{ moeda(l.valor) }}</span>
            <span class="parte">{{ atual ? pct((Math.abs(l.valor) / atual.receitaBruta) * 100) : '' }}</span>
          </li>
        </ol>
        <p v-else class="fin-vazio">Sem vendas no período.</p>
      </section>

      <section data-tutorial="fin-formas" class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Formas de pagamento</h2>
            <p>Quanto entrou por cada forma</p>
          </div>
        </header>
        <template v-if="formas.some((f) => f.valor)">
          <div class="segmentos" role="img" :aria-label="formas.map((f) => `${f.nome} ${pct(f.parte)}`).join(', ')">
            <i v-for="f in formas.filter((x) => x.parte > 0)" :key="f.id" :style="{ flexGrow: f.parte, background: f.cor }" />
          </div>
          <ul class="formas">
            <li v-for="f in formas" :key="f.id">
              <i :style="{ background: f.cor }" />
              <span class="nome">{{ f.nome }}</span>
              <span class="qtd">{{ f.vendas }} {{ f.vendas === 1 ? 'venda' : 'vendas' }}</span>
              <span class="parte">{{ pct(f.parte) }}</span>
              <b>{{ moeda(f.valor) }}</b>
            </li>
          </ul>
        </template>
        <p v-else class="fin-vazio">Sem vendas no período.</p>
      </section>
    </div>

    <ModalBase v-if="editandoMeta !== null" titulo="Meta do mês" :subtitulo="`Faturamento que você quer alcançar em ${nomeMes(intervalo.mes)}`" largura="440px" @fechar="editandoMeta = null">
      <form class="form-meta" @submit.prevent="salvarMeta">
        <label class="campo">
          <span class="campo-rotulo">Meta de faturamento</span>
          <input v-model="editandoMeta" v-dinheiro class="entrada grande" aria-label="Meta de faturamento" />
        </label>
        <p v-if="mes" class="apagado">Até agora: {{ moeda(mes.realizado) }} · no ritmo atual o mês fecha em {{ moeda(mes.previsao) }}. Deixe em branco para remover a meta.</p>
        <button type="submit" hidden></button>
      </form>
      <template #rodape>
        <button type="button" class="bt acao" @click="editandoMeta = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvandoMeta" @click="salvarMeta">Salvar meta</button>
      </template>
    </ModalBase>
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
.faixa-alerta {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 12px 16px;
  border: 1px solid color-mix(in srgb, var(--cor-alerta) 45%, var(--cor-linha));
  border-radius: var(--raio-m);
  background: color-mix(in srgb, var(--cor-alerta) 8%, var(--cor-painel));
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 14px;
  text-align: left;
  cursor: pointer;
}
.faixa-alerta svg {
  flex: none;
  color: var(--cor-alerta);
}
.faixa-alerta.grave {
  border-color: color-mix(in srgb, var(--cor-perigo) 45%, var(--cor-linha));
  background: color-mix(in srgb, var(--cor-perigo) 8%, var(--cor-painel));
}
.faixa-alerta.grave svg,
.faixa-alerta.grave b {
  color: var(--cor-perigo);
}
.faixa-alerta .ver {
  margin-left: auto;
  font-weight: 600;
  white-space: nowrap;
}

/* meta */
.meta-numeros,
.meta-vazia {
  display: grid;
  gap: 4px;
}
.meta-numeros strong,
.meta-vazia strong {
  font-size: 28px;
  letter-spacing: -0.01em;
}
.meta-numeros > span,
.meta-vazia span,
.meta-vazia p {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.meta-vazia p {
  margin: 6px 0 0;
}
.meta .trilho {
  position: relative;
  height: 10px;
  margin: 8px 0 2px;
  border-radius: 999px;
  background: var(--cor-painel-2);
}
.meta .trilho .feito {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: 999px;
  background: var(--viz-1);
}
.meta .trilho .esperado {
  position: absolute;
  top: -4px;
  bottom: -4px;
  width: 2px;
  margin-left: -1px;
  border-radius: 1px;
  background: var(--cor-texto);
}
.ritmo {
  margin: 4px 0 0;
  font-size: 13px;
  font-weight: 600;
}
.bom {
  color: var(--cor-sucesso);
}
.ruim {
  color: var(--cor-alerta);
}
.meta-lista {
  display: grid;
  gap: 0;
  margin: 8px 0 0;
}
.meta-lista div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 9px 0;
  border-top: 1px solid var(--cor-linha);
  font-size: 14px;
}
.meta-lista dt {
  color: var(--cor-texto-apagado);
}
.meta-lista dd {
  margin: 0;
  font-weight: 600;
}
.equilibrio {
  margin: 0;
  font-size: 12px;
  line-height: 1.45;
  color: var(--cor-texto-apagado);
}
.equilibrio.bom {
  color: var(--cor-sucesso);
}

/* cascata */
.cascata {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 2px;
}
.cascata li {
  display: grid;
  grid-template-columns: minmax(120px, 170px) minmax(0, 1fr) 104px 52px;
  align-items: center;
  gap: 12px;
  padding: 6px 0;
  font-size: 13px;
}
.cascata .nome {
  color: var(--cor-texto-apagado);
}
.cascata .base .nome,
.cascata .resultado .nome {
  color: var(--cor-texto);
  font-weight: 600;
}
.cascata .resultado {
  margin-top: 4px;
  padding-top: 10px;
  border-top: 1px solid var(--cor-linha);
}
.cascata .trilho {
  position: relative;
  height: 14px;
}
.cascata .trilho i {
  position: absolute;
  top: 0;
  bottom: 0;
  border-radius: 4px;
  background: color-mix(in srgb, var(--cor-texto) 18%, transparent);
}
.cascata .base .trilho i {
  background: color-mix(in srgb, var(--cor-texto) 38%, transparent);
}
.cascata .resultado .trilho i {
  background: var(--viz-1);
}
.cascata .trilho i.neg {
  background: var(--cor-perigo);
}
.cascata .valor {
  text-align: right;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}
.cascata .valor.neg {
  color: var(--cor-perigo);
}
.cascata .parte {
  text-align: right;
  font-size: 12px;
  color: var(--cor-texto-apagado);
  font-variant-numeric: tabular-nums;
}

/* formas de pagamento */
.segmentos {
  display: flex;
  gap: 2px;
  height: 14px;
  margin: 4px 0 14px;
}
.segmentos i {
  min-width: 4px;
  border-radius: 4px;
}
.formas {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
}
.formas li {
  display: grid;
  grid-template-columns: 12px minmax(0, 1fr) auto 52px 110px;
  align-items: center;
  gap: 10px;
  padding: 10px 0;
  border-top: 1px solid var(--cor-linha);
  font-size: 14px;
}
.formas li i {
  width: 12px;
  height: 12px;
  border-radius: 4px;
}
.formas .qtd,
.formas .parte {
  font-size: 12px;
  color: var(--cor-texto-apagado);
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.formas b {
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.form-meta {
  display: grid;
  gap: 12px;
}
.form-meta .apagado {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
@media (max-width: 700px) {
  .faixa-alerta {
    align-items: flex-start;
    padding: 12px 14px;
    font-size: 13px;
    line-height: 1.4;
  }
  .faixa-alerta svg {
    margin-top: 1px;
  }
  .faixa-alerta .ver {
    align-self: center;
    font-size: 18px;
  }
  .meta-numeros strong,
  .meta-vazia strong {
    font-size: 24px;
  }
  .cascata li {
    grid-template-columns: minmax(0, 1fr) 96px 44px;
    grid-template-areas: 'nome valor parte' 'trilho trilho trilho';
    gap: 4px 8px;
  }
  .cascata .nome {
    grid-area: nome;
  }
  .cascata .trilho {
    grid-area: trilho;
    height: 10px;
  }
  .cascata .valor {
    grid-area: valor;
  }
  .cascata .parte {
    grid-area: parte;
  }
  .formas li {
    grid-template-columns: 12px minmax(0, 1fr) 44px auto;
  }
  .formas .qtd {
    display: none;
  }
}
</style>
