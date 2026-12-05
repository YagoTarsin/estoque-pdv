<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import { financeiroApi, type Calor, type Fechamento, type PorCategoria, type PorProduto, type SemMovimento } from '@/services/financeiro/financeiro'
import { useAvisoStore } from '@/stores/aviso'
import { moeda, numero } from '@/utils/formatacao'
import Kpi from '../Kpi.vue'
import MapaCalor from '../MapaCalor.vue'
import MatrizCardapio from '../MatrizCardapio.vue'
import { variacao, type Intervalo } from '../periodo'

/** Vendas: quando o bar vende, o que vende, o que dá lucro (engenharia de cardápio e curva ABC). */
const props = defineProps<{ intervalo: Intervalo }>()
const aviso = useAvisoStore()

const atual = ref<Fechamento | null>(null)
const anterior = ref<Fechamento | null>(null)
const calor = ref<Calor[]>([])
const produtos = ref<PorProduto[]>([])
const categorias = ref<PorCategoria[]>([])
const parados = ref<SemMovimento[]>([])
const carregando = ref(false)
const abcTodos = ref(false)

async function carregar() {
  carregando.value = true
  try {
    const i = props.intervalo
    ;[atual.value, anterior.value, calor.value, produtos.value, categorias.value, parados.value] = await Promise.all([
      financeiroApi.fechamento(i.atual),
      financeiroApi.fechamento(i.anterior),
      financeiroApi.mapaCalor(i.atual),
      financeiroApi.produtos(i.atual),
      financeiroApi.categorias(i.atual),
      financeiroApi.semMovimento(i.atual),
    ])
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregando.value = false
  }
}
watch(() => props.intervalo, carregar, { immediate: true })

const pct = (v: number) => `${v.toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%`

/** Curva ABC: A = itens que somam os primeiros 80% da receita, B = até 95%, C = o resto. */
const abc = computed(() => {
  const total = produtos.value.reduce((s, p) => s + p.receita, 0)
  let acumulado = 0
  return [...produtos.value]
    .sort((a, b) => b.receita - a.receita)
    .map((p) => {
      const antes = acumulado
      acumulado += p.receita
      const classe = antes / total < 0.8 ? 'A' : antes / total < 0.95 ? 'B' : 'C'
      return { ...p, acumulado: total ? (acumulado / total) * 100 : 0, classe }
    })
})
const resumoAbc = computed(() => {
  const n = (c: string) => abc.value.filter((p) => p.classe === c).length
  return { a: n('A'), b: n('B'), c: n('C'), total: abc.value.length }
})
const maxCategoria = computed(() => Math.max(1, ...categorias.value.map((c) => c.receita)))
</script>

<template>
  <div class="secao" :class="{ carregando }">
    <div data-tutorial="fin-vendas-kpis" class="fin-kpis quatro">
      <Kpi rotulo="Faturamento" :valor="moeda(atual?.receitaLiquida)" :variacao="atual && anterior ? variacao(atual.receitaLiquida, anterior.receitaLiquida) : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Vendas" :valor="String(atual?.vendas ?? 0)" :variacao="atual && anterior ? variacao(atual.vendas, anterior.vendas) : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Ticket médio" :valor="moeda(atual?.ticketMedio)" :variacao="atual && anterior ? variacao(atual.ticketMedio, anterior.ticketMedio) : null" :comparacao="intervalo.comparacao" />
      <Kpi rotulo="Descontos dados" :valor="moeda(atual?.descontos)" inverso :variacao="atual && anterior ? variacao(atual.descontos, anterior.descontos) : null" :comparacao="intervalo.comparacao" />
    </div>

    <section data-tutorial="fin-calor" class="fin-cartao">
      <header class="fin-cab">
        <div>
          <h2>Quando o bar vende</h2>
          <p>Receita por dia da semana e hora — ajuda a montar a escala e as promoções</p>
        </div>
      </header>
      <MapaCalor :dados="calor" />
    </section>

    <section data-tutorial="fin-matriz" class="fin-cartao">
      <header class="fin-cab">
        <div>
          <h2>Engenharia de cardápio</h2>
          <p>Quanto cada item vende × quanto ele deixa de lucro por unidade</p>
        </div>
      </header>
      <MatrizCardapio :produtos="produtos" />
    </section>

    <div class="fin-meio">
      <section data-tutorial="fin-abc" class="fin-cartao">
        <header class="fin-cab">
          <div>
            <h2>Curva ABC</h2>
            <p v-if="resumoAbc.total">{{ resumoAbc.a }} {{ resumoAbc.a === 1 ? 'item faz' : 'itens fazem' }} 80% da receita · B: {{ resumoAbc.b }} · C: {{ resumoAbc.c }}</p>
          </div>
        </header>
        <ol v-if="abc.length" class="abc">
          <li v-for="(p, i) in abcTodos ? abc : abc.slice(0, 12)" :key="p.nome">
            <span class="pos">{{ i + 1 }}</span>
            <span class="classe" :class="`c${p.classe}`">{{ p.classe }}</span>
            <span class="nome">
              <strong>{{ p.nome }}</strong>
              <small>{{ numero(p.quantidade) }} un · margem {{ pct(p.margem) }}</small>
            </span>
            <span class="valor">
              <b>{{ moeda(p.receita) }}</b>
              <small>{{ pct(p.participacao) }}<span class="acum"> · acum. {{ pct(p.acumulado) }}</span></small>
            </span>
          </li>
        </ol>
        <p v-else class="fin-vazio">Sem vendas no período.</p>
        <button v-if="abc.length > 12" type="button" class="link-fin" @click="abcTodos = !abcTodos">{{ abcTodos ? 'Mostrar menos' : `Ver todos os ${abc.length} itens` }}</button>
      </section>

      <div class="fin-coluna">
        <section class="fin-cartao">
          <header class="fin-cab">
            <div>
              <h2>Por categoria</h2>
              <p>Receita de cada categoria no período</p>
            </div>
          </header>
          <ul v-if="categorias.length" class="barras">
            <li v-for="c in categorias" :key="c.categoria">
              <span class="nome">{{ c.categoria }}</span>
              <span class="trilho"><i :style="{ width: `${(c.receita / maxCategoria) * 100}%` }" /></span>
              <b>{{ moeda(c.receita) }}</b>
              <span class="parte">{{ pct(c.participacao) }}</span>
            </li>
          </ul>
          <p v-else class="fin-vazio">Sem vendas no período.</p>
        </section>

        <section data-tutorial="fin-parados" class="fin-cartao">
          <header class="fin-cab">
            <div>
              <h2>Parados no estoque</h2>
              <p>Têm estoque e não venderam nada no período</p>
            </div>
          </header>
          <ul v-if="parados.length" class="parados">
            <li v-for="p in parados" :key="p.nome">
              <span>{{ p.nome }} <small>{{ p.categoria }}</small></span>
              <b>{{ numero(p.quantidade) }} {{ p.unidade === 'UN' ? 'un' : p.unidade.toLowerCase() }}</b>
            </li>
          </ul>
          <p v-else class="fin-vazio">Tudo o que tem estoque vendeu no período. ✓</p>
        </section>
      </div>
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
.abc {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
}
.abc li {
  display: grid;
  grid-template-columns: 22px 24px minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 9px 0;
  border-top: 1px solid var(--cor-linha);
}
.abc li:first-child {
  border-top: 0;
}
.pos {
  font-size: 12px;
  color: var(--cor-texto-apagado);
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.classe {
  display: grid;
  place-items: center;
  width: 24px;
  height: 24px;
  border-radius: 7px;
  font-size: 12px;
  font-weight: 700;
  background: var(--cor-painel-2);
  color: var(--cor-texto-apagado);
}
.classe.cA {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.classe.cB {
  background: color-mix(in srgb, var(--cor-texto) 30%, transparent);
  color: var(--cor-texto);
}
.nome,
.valor {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.nome strong {
  font-size: 14px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.nome small,
.valor small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.valor {
  text-align: right;
}
.valor b {
  font-variant-numeric: tabular-nums;
}
.link-fin {
  justify-self: start;
  margin-top: 6px;
  padding: 6px 0;
  border: 0;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.barras {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 4px;
}
.barras li {
  display: grid;
  grid-template-columns: minmax(90px, 130px) minmax(0, 1fr) 96px 46px;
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
  background: var(--viz-1);
}
.barras b {
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.barras .parte {
  text-align: right;
  font-size: 12px;
  color: var(--cor-texto-apagado);
  font-variant-numeric: tabular-nums;
}
.parados {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  max-height: 260px;
  overflow-y: auto;
}
.parados li {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 8px 0;
  border-top: 1px solid var(--cor-linha);
  font-size: 14px;
}
.parados li:first-child {
  border-top: 0;
}
.parados small {
  margin-left: 6px;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
@media (max-width: 700px) {
  .acum {
    display: none;
  }
  .parados {
    max-height: none;
  }
  .abc li {
    grid-template-columns: 18px 22px minmax(0, 1fr) auto;
    gap: 8px;
  }
  .classe {
    width: 22px;
    height: 22px;
  }
  .barras li {
    grid-template-columns: minmax(0, 1fr) 90px 40px;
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
}
</style>
