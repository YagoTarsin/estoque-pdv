<script setup lang="ts">
import { computed } from 'vue'

/**
 * Número de destaque com a variação sobre o período anterior.
 * {@code pp}: a variação já é a diferença em pontos percentuais (margens).
 * {@code inverso}: subir é ruim (perdas, despesas). A seta e o texto acompanham a cor: nunca só a cor.
 */
const props = defineProps<{ rotulo: string; valor: string; variacao?: number | null; comparacao?: string; inverso?: boolean; pp?: boolean; tom?: 'neg' | 'pos' | 'alerta'; detalhe?: string }>()

const sinal = computed(() => {
  const v = props.variacao
  if (v === null || v === undefined || !Number.isFinite(v)) return null
  const igual = Math.abs(v) < 0.5
  const bom = igual ? null : (v > 0) !== !!props.inverso
  return { texto: `${v > 0 ? '▲' : v < 0 ? '▼' : '•'} ${Math.abs(v).toLocaleString('pt-BR', { maximumFractionDigits: Math.abs(v) < 10 ? 1 : 0 })}${props.pp ? ' p.p.' : '%'}`, classe: igual ? 'neutro' : bom ? 'bom' : 'ruim' }
})
</script>

<template>
  <div class="kpi" :class="tom">
    <span class="rotulo">{{ rotulo }}</span>
    <strong class="valor">{{ valor }}</strong>
    <span v-if="sinal" class="variacao">
      <b :class="sinal.classe">{{ sinal.texto }}</b>
      <span v-if="comparacao" class="vs">vs {{ comparacao }}</span>
    </span>
    <span v-else-if="detalhe" class="variacao"><span>{{ detalhe }}</span></span>
    <span v-else-if="comparacao" class="variacao"><span>sem base para comparar</span></span>
  </div>
</template>

<style scoped>
.kpi {
  display: grid;
  align-content: start;
  gap: 6px;
  min-width: 0;
  padding: 16px 18px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}
.rotulo {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.valor {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.01em;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.kpi.neg .valor {
  color: var(--cor-perigo);
}
.kpi.pos .valor {
  color: var(--cor-sucesso);
}
.kpi.alerta {
  border-color: color-mix(in srgb, var(--cor-perigo) 45%, var(--cor-linha));
  background: color-mix(in srgb, var(--cor-perigo) 7%, var(--cor-painel));
}
.variacao {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.variacao b {
  font-weight: 700;
}
.bom {
  color: var(--cor-sucesso);
}
.ruim {
  color: var(--cor-perigo);
}
.neutro {
  color: var(--cor-texto-apagado);
}
@media (max-width: 700px) {
  .kpi {
    padding: 12px 14px;
    border-radius: 14px;
  }
  .kpi {
    gap: 4px;
  }
  .rotulo {
    font-size: 12px;
  }
  .valor {
    font-size: 19px;
  }
  .variacao {
    font-size: 11px;
    line-height: 1.35;
  }
  .vs {
    display: none;
  }
}
</style>
