<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import { financeiroApi, type Fechamento, type RelatorioPerdas } from '@/services/financeiro/financeiro'
import { useAvisoStore } from '@/stores/aviso'
import { moeda, numero } from '@/utils/formatacao'
import Kpi from '../Kpi.vue'
import { variacao, type Intervalo } from '../periodo'

/** Perdas: quanto custaram, quanto deixou de faturar, por motivo e por produto. Consumo da casa fica à parte. */
const props = defineProps<{ intervalo: Intervalo }>()
const aviso = useAvisoStore()

const atual = ref<RelatorioPerdas | null>(null)
const anterior = ref<RelatorioPerdas | null>(null)
const fechamento = ref<Fechamento | null>(null)
const carregando = ref(false)

async function carregar() {
  carregando.value = true
  try {
    const i = props.intervalo
    ;[atual.value, anterior.value, fechamento.value] = await Promise.all([
      financeiroApi.perdas(i.atual),
      financeiroApi.perdas(i.anterior),
      financeiroApi.fechamento(i.atual),
    ])
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregando.value = false
  }
}
watch(() => props.intervalo, carregar, { immediate: true })

const pct = (v: number) => `${v.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%`
const sobreFaturamento = computed(() => (fechamento.value?.receitaLiquida ? ((atual.value?.custoPerdas ?? 0) / fechamento.value.receitaLiquida) * 100 : null))

function agrupar(chave: (p: RelatorioPerdas['itens'][number]) => string) {
  const m = new Map<string, { nome: string; custo: number; vezes: number }>()
  for (const p of atual.value?.itens ?? []) {
    if (p.consumoProprio) continue
    const k = chave(p)
    const x = m.get(k) ?? { nome: k, custo: 0, vezes: 0 }
    x.custo += p.custo
    x.vezes++
    m.set(k, x)
  }
  return [...m.values()].sort((a, b) => b.custo - a.custo)
}
const porMotivo = computed(() => agrupar((p) => p.tipo))
const porProduto = computed(() => agrupar((p) => p.produto ?? p.descricao).slice(0, 8))
const maxMotivo = computed(() => Math.max(1, ...porMotivo.value.map((x) => x.custo)))
const maxProduto = computed(() => Math.max(1, ...porProduto.value.map((x) => x.custo)))
const quando = (iso: string) => new Date(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' })
const unidade = (u: string) => (u === 'UN' ? 'un' : u.toLowerCase())
</script>

<template>
  <div class="secao" :class="{ carregando }">
    <div data-tutorial="fin-perdas" class="fin-kpis quatro">
      <Kpi rotulo="Custo das perdas" :valor="moeda(atual?.custoPerdas)" inverso :variacao="atual && anterior ? variacao(atual.custoPerdas, anterior.custoPerdas) : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Deixou de faturar" :valor="moeda(atual?.receitaPotencial)" :detalhe="'se esses itens tivessem sido vendidos'" />
      <Kpi rotulo="Sobre o faturamento" :valor="sobreFaturamento === null ? '—' : pct(sobreFaturamento)" :detalhe="`${atual?.ocorrencias ?? 0} ${atual?.ocorrencias === 1 ? 'ocorrência' : 'ocorrências'}`" />
      <Kpi rotulo="Consumo da casa" :valor="moeda(atual?.consumoProprio)" :detalhe="'custo do que a equipe consumiu'" />
    </div>

    <div class="fin-meio">
      <section class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Por motivo</h2>
            <p>Custo de cada tipo de perda</p>
          </div>
        </header>
        <ul v-if="porMotivo.length" class="barras">
          <li v-for="m in porMotivo" :key="m.nome">
            <span class="nome">{{ m.nome }}</span>
            <span class="trilho"><i :style="{ width: `${(m.custo / maxMotivo) * 100}%` }" /></span>
            <b>{{ moeda(m.custo) }}</b>
            <span class="parte">{{ m.vezes }}×</span>
          </li>
        </ul>
        <p v-else class="fin-vazio">Nenhuma perda no período. ✓</p>
      </section>

      <section class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Produtos que mais perdem</h2>
            <p>Os que mais custaram em perdas</p>
          </div>
        </header>
        <ul v-if="porProduto.length" class="barras">
          <li v-for="m in porProduto" :key="m.nome">
            <span class="nome">{{ m.nome }}</span>
            <span class="trilho"><i :style="{ width: `${(m.custo / maxProduto) * 100}%` }" /></span>
            <b>{{ moeda(m.custo) }}</b>
            <span class="parte">{{ m.vezes }}×</span>
          </li>
        </ul>
        <p v-else class="fin-vazio">Nenhuma perda no período. ✓</p>
      </section>
    </div>

    <section class="fin-cartao">
      <header class="fin-cab">
        <div>
          <h2>Ocorrências</h2>
          <p>Tudo o que foi registrado como perda ou consumo no período</p>
        </div>
      </header>
      <ul v-if="atual?.itens.length" class="ocorrencias">
        <li v-for="p in atual.itens" :key="p.id">
          <span class="dia">{{ quando(p.ocorridaEm) }}</span>
          <span class="info">
            <strong>{{ p.produto ?? p.descricao }}</strong>
            <small>{{ numero(p.quantidade) }} {{ unidade(p.unidade) }} · {{ p.tipo }}<template v-if="p.usuario"> · {{ p.usuario }}</template><template v-if="p.produto && p.descricao && p.descricao !== p.produto"> · {{ p.descricao }}</template></small>
          </span>
          <span v-if="p.consumoProprio" class="selo">Consumo</span>
          <b>{{ moeda(p.custo) }}</b>
        </li>
      </ul>
      <p v-else class="fin-vazio">Nenhuma perda no período. ✓</p>
    </section>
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
.barras,
.ocorrencias {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
}
.barras {
  gap: 4px;
}
.barras li {
  display: grid;
  grid-template-columns: minmax(100px, 150px) minmax(0, 1fr) 90px 34px;
  align-items: center;
  gap: 10px;
  padding: 5px 0;
  font-size: 13px;
}
.barras .nome {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--cor-texto-apagado);
}
.barras .trilho {
  height: 12px;
}
.barras .trilho i {
  display: block;
  height: 100%;
  min-width: 3px;
  border-radius: 0 4px 4px 0;
  background: var(--viz-2);
}
.barras b {
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.barras .parte {
  text-align: right;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.ocorrencias {
  max-height: 480px;
  overflow-y: auto;
}
.ocorrencias li {
  display: grid;
  grid-template-columns: 54px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 12px;
  padding: 9px 0;
  border-top: 1px solid var(--cor-linha);
}
.ocorrencias li:first-child {
  border-top: 0;
}
.dia {
  font-size: 12px;
  color: var(--cor-texto-apagado);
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
.selo {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 11px;
  color: var(--cor-texto-apagado);
}
.ocorrencias b {
  font-variant-numeric: tabular-nums;
}
@media (max-width: 700px) {
  .barras li {
    grid-template-columns: minmax(0, 1fr) 84px 30px;
    grid-template-areas: 'nome valor parte' 'trilho trilho trilho';
    gap: 4px 8px;
  }
  .barras .nome {
    grid-area: nome;
  }
  .barras .trilho {
    grid-area: trilho;
    height: 8px;
  }
  .barras b {
    grid-area: valor;
  }
  .barras .parte {
    grid-area: parte;
  }
  .ocorrencias {
    max-height: none;
  }
  .ocorrencias li {
    grid-template-columns: 46px minmax(0, 1fr) auto;
  }
  .selo {
    display: none;
  }
}
</style>
