<script setup lang="ts">
import { computed, ref } from 'vue'
import { useCelular } from '@/composables/useCelular'
import type { Calor } from '@/services/financeiro/financeiro'
import { moeda } from '@/utils/formatacao'
import { DIAS_SEMANA, DIAS_SEMANA_LONGO } from './periodo'

/**
 * Receita por dia da semana × hora (no fuso do bar). Uma cor só, do claro (pouco) ao forte (muito).
 * As horas seguem a noite do bar: 17h ... 23h, 0h, 1h ... (a madrugada fica depois da meia-noite).
 */
const props = defineProps<{ dados: Calor[] }>()
const foco = ref<{ dia: number; hora: number } | null>(null)
const celular = useCelular()

const ordem = (h: number) => (h < 12 ? h + 24 : h)
const horas = computed(() => {
  if (!props.dados.length) return []
  const os = props.dados.map((c) => ordem(c.hora))
  const ini = Math.min(...os)
  const fim = Math.max(...os)
  return Array.from({ length: fim - ini + 1 }, (_, i) => (ini + i) % 24)
})
const mapa = computed(() => new Map(props.dados.map((c) => [`${c.diaSemana}-${c.hora}`, c])))
const max = computed(() => Math.max(1, ...props.dados.map((c) => c.receita)))
const total = computed(() => props.dados.reduce((s, c) => s + c.receita, 0))

function cor(dia: number, hora: number) {
  const c = mapa.value.get(`${dia}-${hora}`)
  if (!c) return undefined
  const p = Math.round(14 + 86 * (c.receita / max.value))
  return `color-mix(in srgb, var(--viz-1) ${p}%, var(--cor-painel-2))`
}

const resumo = computed(() => {
  if (!props.dados.length) return null
  const pico = props.dados.reduce((a, c) => (c.receita > a.receita ? c : a))
  const porDia = new Map<number, number>()
  const porHora = new Map<number, number>()
  for (const c of props.dados) {
    porDia.set(c.diaSemana, (porDia.get(c.diaSemana) ?? 0) + c.receita)
    porHora.set(c.hora, (porHora.get(c.hora) ?? 0) + c.receita)
  }
  const [dia, vDia] = [...porDia].reduce((a, b) => (b[1] > a[1] ? b : a))
  const [hora] = [...porHora].reduce((a, b) => (b[1] > a[1] ? b : a))
  return { pico, dia, parteDia: Math.round((vDia / total.value) * 100), hora }
})

const dica = computed(() => {
  if (!foco.value) return null
  const c = mapa.value.get(`${foco.value.dia}-${foco.value.hora}`)
  return { ...foco.value, vendas: c?.vendas ?? 0, receita: c?.receita ?? 0 }
})
</script>

<template>
  <div class="mapa-calor">
    <div v-if="resumo" class="resumo">
      <span><small>Pico</small><b>{{ DIAS_SEMANA_LONGO[resumo.pico.diaSemana - 1] }}, {{ resumo.pico.hora }}h</b></span>
      <span><small>Dia mais forte</small><b>{{ DIAS_SEMANA_LONGO[resumo.dia - 1] }} · {{ resumo.parteDia }}%</b></span>
      <span><small>Horário mais forte</small><b>{{ resumo.hora }}h</b></span>
    </div>
    <div v-if="horas.length" class="rolagem">
      <div class="grade" :style="{ gridTemplateColumns: `36px repeat(${horas.length}, minmax(26px, 1fr))` }" role="table" aria-label="Receita por dia da semana e hora" @mouseleave="foco = null">
        <span />
        <span v-for="h in horas" :key="`h${h}`" class="cab" role="columnheader">{{ h }}h</span>
        <template v-for="(nome, i) in DIAS_SEMANA" :key="nome">
          <span class="lin" role="rowheader">{{ nome }}</span>
          <span
            v-for="h in horas"
            :key="`${i}-${h}`"
            class="celula"
            :class="{ vazia: !cor(i + 1, h), ativa: foco?.dia === i + 1 && foco?.hora === h }"
            :style="{ background: cor(i + 1, h) }"
            role="cell"
            tabindex="0"
            :aria-label="`${DIAS_SEMANA_LONGO[i]} às ${h}h: ${mapa.get(`${i + 1}-${h}`)?.vendas ?? 0} vendas, ${moeda(mapa.get(`${i + 1}-${h}`)?.receita ?? 0)}`"
            @mouseenter="foco = { dia: i + 1, hora: h }"
            @focus="foco = { dia: i + 1, hora: h }"
            @click="foco = { dia: i + 1, hora: h }"
          />
        </template>
      </div>
    </div>
    <p v-else class="sem-dados">Sem vendas no período.</p>
    <div v-if="horas.length" class="rodape">
      <span class="escala" aria-hidden="true">
        menos
        <i v-for="p in [14, 35, 57, 78, 100]" :key="p" :style="{ background: `color-mix(in srgb, var(--viz-1) ${p}%, var(--cor-painel-2))` }" />
        mais
      </span>
      <span v-if="dica" class="dica-texto" role="status">
        <b>{{ DIAS_SEMANA_LONGO[dica.dia - 1] }}, {{ dica.hora }}h–{{ (dica.hora + 1) % 24 }}h</b>: {{ dica.vendas }} {{ dica.vendas === 1 ? 'venda' : 'vendas' }} · {{ moeda(dica.receita) }} no período
      </span>
      <span v-else class="dica-texto apagado">{{ celular ? 'Toque num quadrado para ver o horário' : 'Passe o mouse num quadrado para ver o horário' }}</span>
    </div>
  </div>
</template>

<style scoped>
.mapa-calor {
  display: grid;
  gap: 12px;
  min-width: 0;
}
.resumo {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.resumo span {
  display: grid;
  gap: 2px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--cor-carrinho);
}
.resumo small {
  font-size: 11px;
  color: var(--cor-texto-apagado);
}
.resumo b {
  font-size: 14px;
  text-transform: capitalize;
}
@media (max-width: 700px) {
  .resumo {
    gap: 6px;
  }
  .resumo span {
    padding: 8px 10px;
  }
  .resumo b {
    font-size: 13px;
  }
  .celula {
    height: 26px;
  }
}
.rolagem {
  overflow-x: auto;
  padding-bottom: 2px;
}
.grade {
  display: grid;
  gap: 3px;
  min-width: max-content;
}
.cab,
.lin {
  font-size: 11px;
  color: var(--cor-texto-apagado);
  font-variant-numeric: tabular-nums;
}
.cab {
  text-align: center;
}
.lin {
  display: flex;
  align-items: center;
}
.celula {
  height: 28px;
  border-radius: 5px;
  background: color-mix(in srgb, var(--cor-texto) 4%, transparent);
  outline: none;
  cursor: pointer;
  transition: box-shadow var(--transicao);
}
.celula.ativa,
.celula:focus-visible {
  box-shadow: 0 0 0 2px var(--cor-texto);
}
.rodape {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px 16px;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.escala {
  display: inline-flex;
  align-items: center;
  gap: 3px;
}
.escala i {
  width: 16px;
  height: 10px;
  border-radius: 3px;
}
.dica-texto b {
  color: var(--cor-texto);
}
.apagado {
  opacity: 0.8;
}
.sem-dados {
  margin: 0;
  padding: 32px 0;
  text-align: center;
  color: var(--cor-texto-apagado);
}
</style>
