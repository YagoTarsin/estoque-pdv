<script setup lang="ts">
import { computed, ref } from 'vue'
import { useLargura } from '@/composables/useLargura'
import type { Dia } from '@/services/financeiro/financeiro'
import { moeda } from '@/utils/formatacao'
import { dataLocal, textoData } from './periodo'

/**
 * Receita (barras discretas) e lucro das vendas (linha) por dia — um eixo só, os dois em R$.
 * Dias sem movimento entram como zero para o tempo não "pular". Passe o mouse (ou toque) para ver o dia.
 */
const props = defineProps<{ dias: Dia[]; altura?: number }>()

const caixa = ref<HTMLElement | null>(null)
const largura = useLargura(caixa)
const A = computed(() => props.altura ?? 240)
const M = { e: 52, d: 8, t: 10, b: 26 }
const foco = ref<number | null>(null)

const serie = computed(() => {
  if (!props.dias.length) return []
  const mapa = new Map(props.dias.map((d) => [d.dia, d]))
  const out: Dia[] = []
  const fim = dataLocal(props.dias[props.dias.length - 1].dia)
  for (let d = dataLocal(props.dias[0].dia); d <= fim; d.setDate(d.getDate() + 1)) {
    const k = textoData(d)
    out.push(mapa.get(k) ?? { dia: k, receita: 0, custos: 0, lucro: 0 })
  }
  return out
})

function redondo(v: number) {
  const p = Math.pow(10, Math.floor(Math.log10(Math.max(v, 1))))
  return Math.ceil(v / p) * p
}
const escala = computed(() => {
  const max = redondo(Math.max(1, ...serie.value.map((d) => Math.max(d.receita, d.lucro))))
  const minLucro = Math.min(0, ...serie.value.map((d) => d.lucro))
  const min = minLucro < 0 ? -redondo(-minLucro) : 0
  const h = A.value - M.t - M.b
  return { max, min, y: (v: number) => M.t + h * (1 - (v - min) / (max - min)) }
})
const passo = computed(() => (largura.value - M.e - M.d) / Math.max(serie.value.length, 1))
const x = (i: number) => M.e + passo.value * (i + 0.5)
const larguraBarra = computed(() => Math.max(2, Math.min(28, passo.value - 2)))
const marcas = computed(() => {
  const { min, max } = escala.value
  const n = 4
  return Array.from({ length: n + 1 }, (_, i) => min + ((max - min) * i) / n)
})
const linha = computed(() => serie.value.map((d, i) => `${x(i).toFixed(1)},${escala.value.y(d.lucro).toFixed(1)}`).join(' '))
const cadaQuantos = computed(() => Math.max(1, Math.ceil(serie.value.length / Math.max(2, Math.floor(largura.value / 64)))))

const curto = (v: number) => (Math.abs(v) >= 1000 ? `${(v / 1000).toLocaleString('pt-BR', { maximumFractionDigits: 1 })} mil` : v.toLocaleString('pt-BR', { maximumFractionDigits: 0 }))
const rotulo = (dia: string) => `${dia.slice(8, 10)}/${dia.slice(5, 7)}`
const SEMANA = ['dom', 'seg', 'ter', 'qua', 'qui', 'sex', 'sáb']
const diaSemana = (dia: string) => SEMANA[dataLocal(dia).getDay()]

const dica = computed(() => {
  if (foco.value === null) return null
  const d = serie.value[foco.value]
  if (!d) return null
  const esquerda = Math.min(Math.max(x(foco.value), 90), largura.value - 90)
  return { d, esquerda }
})
</script>

<template>
  <div ref="caixa" class="grafico-dias" @mouseleave="foco = null">
    <div class="legenda" aria-hidden="true">
      <span><i class="ch receita" />Receita</span>
      <span><i class="ch lucro" />Lucro das vendas</span>
    </div>
    <svg v-if="serie.length" :width="largura" :height="A" role="img" :aria-label="`Receita e lucro por dia, ${serie.length} dias`">
      <g v-for="m in marcas" :key="m">
        <line :x1="M.e" :x2="largura - M.d" :y1="escala.y(m)" :y2="escala.y(m)" :class="m === 0 ? 'base' : 'grade'" />
        <text :x="M.e - 8" :y="escala.y(m) + 4" text-anchor="end" class="eixo">{{ curto(m) }}</text>
      </g>
      <g v-for="(d, i) in serie" :key="d.dia">
        <path
          v-if="d.receita > 0"
          :d="`M${x(i) - larguraBarra / 2},${escala.y(0)} V${escala.y(d.receita) + 3} q0,-3 3,-3 H${x(i) + larguraBarra / 2 - 3} q3,0 3,3 V${escala.y(0)} Z`"
          class="barra"
          :class="{ ativa: foco === i }"
        />
        <text v-if="i % cadaQuantos === 0" :x="x(i)" :y="A - 8" text-anchor="middle" class="eixo">{{ rotulo(d.dia) }}</text>
      </g>
      <polyline :points="linha" class="linha" />
      <circle v-if="foco !== null" :cx="x(foco)" :cy="escala.y(serie[foco].lucro)" r="5" class="ponto" />
      <line v-if="foco !== null" :x1="x(foco)" :x2="x(foco)" :y1="M.t" :y2="A - M.b" class="mira" />
      <!-- área de toque maior que a marca -->
      <rect
        v-for="(d, i) in serie"
        :key="`h${d.dia}`"
        :x="M.e + passo * i"
        :y="M.t"
        :width="passo"
        :height="A - M.t - M.b"
        class="alvo"
        tabindex="0"
        :aria-label="`${rotulo(d.dia)}: receita ${moeda(d.receita)}, lucro ${moeda(d.lucro)}`"
        @mouseenter="foco = i"
        @focus="foco = i"
        @touchstart.passive="foco = i"
      />
    </svg>
    <p v-else class="sem-dados">Sem vendas no período.</p>
    <div v-if="dica" class="dica" :style="{ left: `${dica.esquerda}px` }" role="status">
      <strong>{{ diaSemana(dica.d.dia) }}, {{ rotulo(dica.d.dia) }}</strong>
      <span><i class="ch receita" />Receita <b>{{ moeda(dica.d.receita) }}</b></span>
      <span><i class="ch custos" />Custo das vendas <b>{{ moeda(dica.d.custos) }}</b></span>
      <span><i class="ch lucro" />Lucro <b :class="{ neg: dica.d.lucro < 0 }">{{ moeda(dica.d.lucro) }}</b></span>
    </div>
  </div>
</template>

<style scoped>
.grafico-dias {
  position: relative;
  min-width: 0;
}
.legenda {
  display: flex;
  gap: 16px;
  margin-bottom: 8px;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.legenda span,
.dica span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.dica span {
  white-space: nowrap;
}
.ch {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 3px;
}
.ch.receita {
  background: color-mix(in srgb, var(--cor-texto) 28%, transparent);
}
.ch.custos {
  background: color-mix(in srgb, var(--cor-texto) 10%, transparent);
  outline: 1px solid var(--cor-linha);
}
.ch.lucro {
  height: 3px;
  border-radius: 2px;
  background: var(--viz-1);
}
svg {
  display: block;
  overflow: visible;
}
.grade {
  stroke: var(--cor-linha);
  stroke-width: 1;
}
.base {
  stroke: color-mix(in srgb, var(--cor-texto) 30%, transparent);
  stroke-width: 1;
}
.eixo {
  fill: var(--cor-texto-apagado);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}
.barra {
  fill: color-mix(in srgb, var(--cor-texto) 22%, transparent);
  transition: fill var(--transicao);
}
.barra.ativa {
  fill: color-mix(in srgb, var(--cor-texto) 42%, transparent);
}
.linha {
  fill: none;
  stroke: var(--viz-1);
  stroke-width: 2;
  stroke-linejoin: round;
  stroke-linecap: round;
}
.ponto {
  fill: var(--viz-1);
  stroke: var(--cor-painel);
  stroke-width: 2;
}
.mira {
  stroke: var(--cor-texto-apagado);
  stroke-width: 1;
  opacity: 0.5;
}
.alvo {
  fill: transparent;
  outline: none;
  cursor: crosshair;
}
.dica {
  position: absolute;
  top: 28px;
  transform: translateX(-50%);
  z-index: 3;
  display: grid;
  gap: 4px;
  min-width: 170px;
  padding: 10px 12px;
  border: 1px solid var(--cor-linha);
  border-radius: 10px;
  background: var(--cor-painel-2);
  box-shadow: 0 10px 24px var(--cor-sombra);
  font-size: 12px;
  color: var(--cor-texto-apagado);
  pointer-events: none;
}
.dica strong {
  color: var(--cor-texto);
  font-size: 13px;
}
.dica b {
  margin-left: auto;
  padding-left: 12px;
  color: var(--cor-texto);
}
.dica b.neg {
  color: var(--cor-perigo);
}
.sem-dados {
  margin: 0;
  padding: 48px 0;
  text-align: center;
  color: var(--cor-texto-apagado);
}
</style>
