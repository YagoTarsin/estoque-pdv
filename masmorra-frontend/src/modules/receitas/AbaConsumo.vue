<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import { pct, qtd, receitasApi, type RelatorioConsumo } from '@/services/estoque/receitas'
import { moeda } from '@/utils/formatacao'

/**
 * Teórico x real por ingrediente: o que as vendas (pela ficha) e a produção dizem que saiu, as perdas lançadas e o
 * que a contagem achou a menos. O desvio é o desperdício que ninguém registrou (porção maior, sobra jogada fora...).
 */
const PERIODOS = [
  { dias: 7, rotulo: '7 dias' },
  { dias: 30, rotulo: '30 dias' },
  { dias: 90, rotulo: '90 dias' },
]
const dias = ref(30)
const dados = ref<RelatorioConsumo | null>(null)
const erro = ref('')

async function carregar() {
  try {
    const ate = new Date(Date.now() + 86400_000).toISOString()
    const de = new Date(Date.now() - dias.value * 86400_000).toISOString()
    dados.value = await receitasApi.consumo(de, ate)
    erro.value = ''
  } catch (e) {
    erro.value = mensagemDeErro(e)
  }
}
watch(dias, carregar, { immediate: true })
defineExpose({ carregar })

const comDesvio = computed(() => dados.value?.itens.filter((i) => i.desvio !== 0).length ?? 0)
const pctGeral = computed(() => (dados.value && dados.value.custoTeorico > 0 ? (dados.value.custoDesvio / dados.value.custoTeorico) * 100 : null))
</script>

<template>
  <section class="consumo numeros">
    <div class="seg" role="radiogroup" aria-label="Período">
      <button v-for="p in PERIODOS" :key="p.dias" type="button" role="radio" :aria-checked="dias === p.dias" :class="{ ativa: dias === p.dias }" @click="dias = p.dias">{{ p.rotulo }}</button>
    </div>
    <p v-if="erro" class="campo-erro">{{ erro }}</p>
    <template v-else-if="dados">
      <div class="kpis">
        <div><small>Consumo pelas fichas</small><b>{{ moeda(dados.custoTeorico) }}</b><span>vendas, contas e produção</span></div>
        <div><small>Desvio na contagem</small><b :class="{ ruim: dados.custoDesvio > 0 }">{{ moeda(dados.custoDesvio) }}</b><span>{{ pctGeral === null ? 'sem consumo no período' : `${pct(pctGeral)} do consumo · ${comDesvio} ${comDesvio === 1 ? 'ingrediente' : 'ingredientes'}` }}</span></div>
        <div><small>Perdas lançadas</small><b>{{ moeda(dados.custoPerdas) }}</b><span>quebra, vencido, estragado</span></div>
      </div>
      <p class="explica">O desvio aparece quando você faz a contagem do estoque: é o que faltou além do que as fichas e as perdas explicam.</p>

      <div v-if="dados.itens.length" class="tabela">
        <div class="linha cab" aria-hidden="true">
          <span>Ingrediente</span><span>Pelas fichas</span><span>Perdas</span><span>Desvio</span><span>Custo do desvio</span>
        </div>
        <div v-for="i in dados.itens" :key="i.produtoId" class="linha">
          <span class="nome"><strong>{{ i.nome }}</strong><small>entrou {{ qtd(i.entradas + i.produzido, i.unidade) }} · tem {{ qtd(i.saldo, i.unidade) }}</small></span>
          <span><b>{{ qtd(i.vendas + i.usoPreparo, i.unidade) }}</b><small v-if="i.usoPreparo > 0">{{ qtd(i.usoPreparo, i.unidade) }} em produção</small></span>
          <span>{{ i.perdas ? qtd(i.perdas, i.unidade) : '—' }}</span>
          <span class="desvio" :class="{ ruim: i.desvio > 0, sobra: i.desvio < 0, zero: !i.desvio }">
            <template v-if="i.desvio">
              <svg v-if="i.desvio > 0" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
              {{ i.desvio > 0 ? 'faltou' : 'sobrou' }} {{ qtd(Math.abs(i.desvio), i.unidade) }}<small v-if="i.desvioPct !== null">{{ pct(Math.abs(i.desvioPct)) }}</small>
            </template>
            <template v-else>—</template>
          </span>
          <span class="custo">{{ i.custoDesvio ? moeda(i.custoDesvio) : '—' }}</span>
        </div>
      </div>
      <p v-else class="vazio-aj"><strong>Sem movimento no período.</strong>As vendas e a produção dos últimos {{ dias }} dias aparecem aqui.</p>
    </template>
    <p v-else class="explica">Carregando…</p>
  </section>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="../chopp/dialogos.css"></style>
<style scoped>
.consumo {
  display: grid;
  gap: 14px;
}
.consumo > .seg {
  justify-self: start;
}
.kpis {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.kpis > div {
  display: grid;
  gap: 4px;
  padding: 14px 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}
.kpis small,
.kpis span {
  font-size: 12.5px;
  color: var(--cor-texto-apagado);
}
.kpis b {
  font-size: 24px;
  font-weight: 700;
}
.kpis b.ruim {
  color: var(--cor-alerta);
}
.tabela {
  display: grid;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  overflow: hidden;
}
.linha {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr) minmax(0, 0.8fr) minmax(0, 1.1fr) minmax(0, 0.9fr);
  align-items: center;
  gap: 12px;
  padding: 10px 16px;
  font-size: 13.5px;
}
.linha + .linha {
  border-top: 1px solid var(--cor-linha);
}
.linha.cab {
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.linha > span {
  display: grid;
  gap: 1px;
  min-width: 0;
}
.linha small {
  font-size: 11.5px;
  color: var(--cor-texto-apagado);
}
.desvio {
  display: flex !important;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 6px !important;
  font-weight: 600;
}
.desvio.ruim {
  color: var(--cor-alerta);
}
.desvio.sobra {
  color: var(--cor-texto-apagado);
}
.custo {
  font-weight: 700;
  text-align: right;
}
@media (max-width: 800px) {
  .kpis {
    grid-template-columns: minmax(0, 1fr);
    gap: 8px;
  }
  .linha.cab {
    display: none;
  }
  .linha {
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 4px 12px;
  }
  .linha > span:nth-child(2),
  .linha > span:nth-child(3) {
    display: none;
  }
  .linha > .nome {
    grid-column: 1;
    grid-row: 1;
  }
  .linha > .custo {
    grid-column: 2;
    grid-row: 1;
  }
  .linha > .desvio.zero {
    display: none !important;
  }
  .linha > .desvio {
    grid-column: 1 / -1;
    grid-row: 2;
  }
}
</style>
