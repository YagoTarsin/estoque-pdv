<script setup lang="ts">
import { computed, ref } from 'vue'
import { useLargura } from '@/composables/useLargura'
import type { PorProduto } from '@/services/financeiro/financeiro'
import { moeda } from '@/utils/formatacao'

/**
 * Engenharia de cardápio: cruza quanto cada item vende (popularidade) com quanto ele deixa por unidade (lucro unitário).
 * Popular = vende pelo menos 70% da média de unidades; lucro alto = acima do lucro médio por unidade (ponderado).
 */
const props = defineProps<{ produtos: PorProduto[] }>()

type Grupo = 'destaque' | 'giro' | 'oportunidade' | 'rever'
const GRUPOS: { id: Grupo; nome: string; dica: string }[] = [
  { id: 'destaque', nome: 'Destaques', dica: 'Vendem muito e lucram bem: mantenha em evidência.' },
  { id: 'oportunidade', nome: 'Oportunidades', dica: 'Lucram bem mas vendem pouco: divulgue, ofereça.' },
  { id: 'giro', nome: 'Giro', dica: 'Vendem muito mas lucram pouco: reveja preço ou custo.' },
  { id: 'rever', nome: 'Rever', dica: 'Vendem pouco e lucram pouco: repense ou tire.' },
]

const caixa = ref<HTMLElement | null>(null)
const largura = useLargura(caixa)
const A = computed(() => (largura.value < 520 ? 230 : 280))
const M = { e: 56, d: 12, t: 14, b: 32 }
const foco = ref<number | null>(null)

const itens = computed(() => {
  const lista = props.produtos.filter((p) => p.quantidade > 0).map((p) => ({ ...p, lucroUn: (p.receita - p.custo) / p.quantidade }))
  if (!lista.length) return { lista: [], corteQtd: 0, corteLucro: 0 }
  const totalQtd = lista.reduce((s, p) => s + p.quantidade, 0)
  const corteQtd = (totalQtd / lista.length) * 0.7
  const corteLucro = lista.reduce((s, p) => s + (p.receita - p.custo), 0) / totalQtd
  return {
    lista: lista.map((p) => {
      const popular = p.quantidade >= corteQtd
      const lucra = p.lucroUn >= corteLucro
      const grupo: Grupo = popular && lucra ? 'destaque' : popular ? 'giro' : lucra ? 'oportunidade' : 'rever'
      return { ...p, grupo }
    }),
    corteQtd,
    corteLucro,
  }
})

const escala = computed(() => {
  const l = itens.value.lista
  const maxQ = Math.max(1, ...l.map((p) => p.quantidade))
  const bruto = Math.max(1, ...l.map((p) => p.lucroUn)) * 1.05
  const passo = bruto > 50 ? 20 : bruto > 20 ? 10 : 5
  const maxL = Math.ceil(bruto / passo) * passo
  const minL = Math.min(0, ...l.map((p) => p.lucroUn))
  const w = largura.value - M.e - M.d
  const h = A.value - M.t - M.b
  return {
    x: (q: number) => M.e + w * Math.sqrt(q / maxQ),
    y: (v: number) => M.t + h * (1 - (v - minL) / (maxL - minL)),
    maxQ,
    maxL,
    minL,
  }
})
const marcasY = computed(() => {
  const { minL, maxL } = escala.value
  return [0, 0.5, 1].map((f) => minL + (maxL - minL) * f)
})
const marcasX = computed(() => {
  const m = escala.value.maxQ
  const p = Math.pow(10, Math.floor(Math.log10(Math.max(m / 4, 1))))
  const quarto = Math.max(1, Math.round(m / 4 / p) * p)
  return quarto < m ? [0, quarto, m] : [0, m]
})

const porGrupo = computed(() =>
  GRUPOS.map((g) => {
    const l = itens.value.lista.filter((p) => p.grupo === g.id).sort((a, b) => b.receita - a.receita)
    return { ...g, itens: l, receita: l.reduce((s, p) => s + p.receita, 0) }
  }),
)
const dica = computed(() => (foco.value === null ? null : itens.value.lista[foco.value]))
const nomeGrupo = (g: Grupo) => GRUPOS.find((x) => x.id === g)!.nome
</script>

<template>
  <div class="matriz">
    <div ref="caixa" class="plano" @mouseleave="foco = null">
      <svg v-if="itens.lista.length" :width="largura" :height="A" :class="{ estreito: largura < 520 }" role="img" aria-label="Itens por unidades vendidas e lucro por unidade">
        <g v-for="m in marcasY" :key="`y${m}`">
          <line :x1="M.e" :x2="largura - M.d" :y1="escala.y(m)" :y2="escala.y(m)" class="grade" />
          <text :x="M.e - 8" :y="escala.y(m) + 4" text-anchor="end" class="eixo">{{ moeda(m).replace(',00', '') }}</text>
        </g>
        <text v-for="q in marcasX" :key="`x${q}`" :x="escala.x(q)" :y="A - 12" text-anchor="middle" class="eixo">{{ q }}</text>
        <text :x="largura - M.d" :y="A - 0" text-anchor="end" class="eixo titulo-eixo">unidades vendidas →</text>
        <!-- cortes que separam os quatro grupos -->
        <line :x1="escala.x(itens.corteQtd)" :x2="escala.x(itens.corteQtd)" :y1="M.t" :y2="A - M.b" class="corte" />
        <line :x1="M.e" :x2="largura - M.d" :y1="escala.y(itens.corteLucro)" :y2="escala.y(itens.corteLucro)" class="corte" />
        <text :x="largura - M.d - 4" :y="M.t + 12" text-anchor="end" class="quadrante">Destaques</text>
        <text :x="M.e + 6" :y="M.t + 12" class="quadrante">Oportunidades</text>
        <text :x="largura - M.d - 4" :y="A - M.b - 8" text-anchor="end" class="quadrante">Giro</text>
        <text :x="M.e + 6" :y="A - M.b - 8" class="quadrante">Rever</text>
        <g v-for="(p, i) in itens.lista" :key="p.nome">
          <circle :cx="escala.x(p.quantidade)" :cy="escala.y(p.lucroUn)" r="5" class="ponto" :class="{ ativo: foco === i }" />
          <circle
            :cx="escala.x(p.quantidade)"
            :cy="escala.y(p.lucroUn)"
            r="13"
            class="alvo"
            tabindex="0"
            :aria-label="`${p.nome}: ${p.quantidade} vendidos, ${moeda(p.lucroUn)} de lucro por unidade, ${nomeGrupo(p.grupo)}`"
            @mouseenter="foco = i"
            @focus="foco = i"
            @touchstart.passive="foco = i"
          />
        </g>
      </svg>
      <p v-else class="sem-dados">Sem vendas no período.</p>
      <div v-if="dica" class="dica" :style="{ left: `${Math.min(Math.max(escala.x(dica.quantidade), 100), largura - 100)}px`, top: `${Math.max(escala.y(dica.lucroUn) - 92, 0)}px` }" role="status">
        <strong>{{ dica.nome }}</strong>
        <span>{{ dica.quantidade }} vendidos · {{ moeda(dica.lucroUn) }} por unidade</span>
        <span>Margem {{ dica.margem.toLocaleString('pt-BR') }}% · {{ nomeGrupo(dica.grupo) }}</span>
      </div>
    </div>

    <div class="grupos">
      <section v-for="g in porGrupo" :key="g.id" class="grupo" :class="g.id">
        <header>
          <strong>{{ g.nome }}</strong>
          <span>{{ g.itens.length }} {{ g.itens.length === 1 ? 'item' : 'itens' }}</span>
          <b>{{ moeda(g.receita) }}</b>
        </header>
        <p>{{ g.dica }}</p>
        <ul>
          <li v-for="p in g.itens.slice(0, 5)" :key="p.nome">{{ p.nome }}</li>
          <li v-if="g.itens.length > 5" class="mais">+ {{ g.itens.length - 5 }}</li>
          <li v-if="!g.itens.length" class="mais">Nenhum</li>
        </ul>
      </section>
    </div>
  </div>
</template>

<style scoped>
.matriz {
  display: grid;
  gap: 16px;
  min-width: 0;
}
.plano {
  position: relative;
  min-width: 0;
}
svg {
  display: block;
  overflow: visible;
}
.grade {
  stroke: var(--cor-linha);
}
.corte {
  stroke: color-mix(in srgb, var(--cor-texto) 35%, transparent);
  stroke-width: 1;
}
.eixo {
  fill: var(--cor-texto-apagado);
  font-size: 11px;
  font-variant-numeric: tabular-nums;
}
.quadrante {
  fill: var(--cor-texto-apagado);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  opacity: 0.8;
}
.ponto {
  fill: var(--viz-1);
  stroke: var(--cor-painel);
  stroke-width: 2;
  transition: r var(--transicao);
}
.ponto.ativo {
  r: 7;
}
.alvo {
  fill: transparent;
  outline: none;
  cursor: pointer;
}
.dica {
  position: absolute;
  transform: translateX(-50%);
  z-index: 3;
  display: grid;
  gap: 3px;
  min-width: 190px;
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
.grupos {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 10px;
}
.grupo {
  display: grid;
  align-content: start;
  gap: 6px;
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--cor-carrinho);
}
.grupo header {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 2px 8px;
}
.grupo header b {
  flex-basis: 100%;
  font-size: 13px;
  font-weight: 600;
}
.grupo header strong {
  font-size: 14px;
}
.grupo header span,
.grupo p {
  margin: 0;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.grupo ul {
  margin: 4px 0 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 3px;
  font-size: 13px;
}
.grupo li {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.grupo .mais {
  color: var(--cor-texto-apagado);
}
.sem-dados {
  margin: 0;
  padding: 32px 0;
  text-align: center;
  color: var(--cor-texto-apagado);
}
@media (max-width: 1100px) {
  .grupos {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
.estreito .quadrante {
  font-size: 9px;
}
.estreito .eixo {
  font-size: 10px;
}
@media (max-width: 700px) {
  .grupos {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
  }
  .grupo header b {
    flex-basis: auto;
    margin-left: auto;
  }
  .grupo ul {
    display: block;
    font-size: 13px;
    line-height: 1.45;
  }
  .grupo li {
    display: inline;
    white-space: normal;
  }
  .grupo li:not(:last-child)::after {
    content: ' · ';
    color: var(--cor-texto-apagado);
  }
}
</style>
