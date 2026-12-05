<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import FolhaEscolha from '@/components/comum/FolhaEscolha.vue'
import { useTutorial } from '@/composables/useTutorial'
import { useCelular } from '@/composables/useCelular'
import { financeiroApi, type ContasPagar } from '@/services/financeiro/financeiro'
import { ATALHOS, intervalo as calcular, textoData, type Atalho } from './periodo'
import SecaoCaixa from './secoes/SecaoCaixa.vue'
import SecaoContasPagar from './secoes/SecaoContasPagar.vue'
import SecaoPerdas from './secoes/SecaoPerdas.vue'
import SecaoVendas from './secoes/SecaoVendas.vue'
import SecaoVisaoGeral from './secoes/SecaoVisaoGeral.vue'
import TutorialFinanceiro from './TutorialFinanceiro.vue'

/**
 * Finanças: um período no topo (comparado sempre com o anterior) e cinco seções —
 * Visão geral, Vendas, Contas a pagar, Perdas e Caixa.
 */
type Secao = 'geral' | 'vendas' | 'contas' | 'perdas' | 'caixa'
const SECOES: { id: Secao; nome: string; curto: string }[] = [
  { id: 'geral', nome: 'Visão geral', curto: 'Geral' },
  { id: 'vendas', nome: 'Vendas', curto: 'Vendas' },
  { id: 'contas', nome: 'Contas a pagar', curto: 'Contas' },
  { id: 'perdas', nome: 'Perdas', curto: 'Perdas' },
  { id: 'caixa', nome: 'Caixa', curto: 'Caixa' },
]
const CHAVE = 'masmorra.financas'

const celular = useCelular()
const hoje = new Date()
const lembrado = (() => {
  try {
    return JSON.parse(localStorage.getItem(CHAVE) ?? '{}') as { atalho?: Atalho; secao?: Secao }
  } catch {
    return {}
  }
})()
const atalho = ref<Atalho>(lembrado.atalho && lembrado.atalho !== 'personalizado' ? lembrado.atalho : 'mes')
const secao = ref<Secao>(lembrado.secao ?? 'geral')
const de = ref(textoData(new Date(hoje.getFullYear(), hoje.getMonth(), 1)))
const ate = ref(textoData(hoje))
const folhaPeriodo = ref(false)
const datasAbertas = ref(false)
const ladoPeriodo = ref<HTMLElement | null>(null)

function escolherAtalho(a: Atalho) {
  if (a === 'personalizado') datasAbertas.value = atalho.value !== 'personalizado' || !datasAbertas.value
  else datasAbertas.value = false
  atalho.value = a
}
function foraDasDatas(e: MouseEvent) {
  if (datasAbertas.value && ladoPeriodo.value && !ladoPeriodo.value.contains(e.target as Node)) datasAbertas.value = false
}
onMounted(() => document.addEventListener('mousedown', foraDasDatas))
onBeforeUnmount(() => document.removeEventListener('mousedown', foraDasDatas))
const contas = ref<ContasPagar | null>(null)

// tutorial ("?"): o "Mostrar na tela" troca para a seção do cartão apontado antes de destacar
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial(async (d) => {
  if (d.aba && SECOES.some((x) => x.id === d.aba)) secao.value = d.aba as Secao
  // os cartões carregam os dados ao trocar de seção: espera o primeiro desenho
  await new Promise((r) => setTimeout(r, 350))
})

const intervalo = computed(() => calcular(atalho.value, de.value, ate.value))
const rotuloPeriodo = computed(() => {
  if (atalho.value !== 'personalizado') return ATALHOS.find((a) => a.id === atalho.value)!.nome
  const f = (t: string) => `${t.slice(8, 10)}/${t.slice(5, 7)}`
  return de.value === ate.value ? f(de.value) : `${f(de.value)} a ${f(ate.value)}`
})
const opcoesPeriodo = computed(() => ATALHOS.map((a) => ({ id: a.id, rotulo: a.nome })))

watch([atalho, secao], () => {
  try {
    localStorage.setItem(CHAVE, JSON.stringify({ atalho: atalho.value, secao: secao.value }))
  } catch {
    /* sem armazenamento: só não lembra */
  }
})

async function carregarContas() {
  contas.value = await financeiroApi.contasPagar(intervalo.value.atual).catch(() => null)
}
onMounted(carregarContas)

function escolherPeriodo(id: string) {
  atalho.value = id as Atalho
  folhaPeriodo.value = false
}
</script>

<template>
  <section class="financas numeros">
    <!-- PC: seções à esquerda e período à direita, numa linha só, alinhadas às bordas do conteúdo -->
    <header class="topo">
      <h1 :class="{ 'so-leitor': !celular }">Finanças</h1>
      <nav v-if="!celular" class="grupo secoes" role="tablist" aria-label="Seções de Finanças">
        <button v-for="s in SECOES" :key="s.id" type="button" role="tab" class="aba" :class="{ ativa: secao === s.id }" :aria-selected="secao === s.id" @click="secao = s.id">
          {{ s.nome }}
          <span v-if="s.id === 'contas' && contas?.qtdVencidas" class="alerta-num" :aria-label="`${contas.qtdVencidas} vencidas`">{{ contas.qtdVencidas }}</span>
        </button>
      </nav>
      <div v-if="!celular" ref="ladoPeriodo" data-tutorial="fin-periodo" class="lado-periodo">
        <div class="grupo periodos" role="tablist" aria-label="Período" :title="`Comparando com ${intervalo.comparacao}`">
          <button v-for="a in ATALHOS" :key="a.id" type="button" role="tab" class="aba" :class="{ ativa: atalho === a.id }" :aria-selected="atalho === a.id" :aria-expanded="a.id === 'personalizado' ? datasAbertas : undefined" @click="escolherAtalho(a.id)">
            <svg v-if="a.id === 'personalizado'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><rect x="4" y="5" width="16" height="15" rx="2" /><path d="M4 10h16M9 3v4M15 3v4" /></svg>
            {{ a.id === 'personalizado' && atalho === 'personalizado' ? rotuloPeriodo : a.curto }}
          </button>
        </div>
        <!-- datas escolhidas: janelinha embaixo do botão, sem empurrar o topo -->
        <div v-if="datasAbertas" class="datas-pop" role="dialog" aria-label="Escolher datas" @keydown.esc="datasAbertas = false">
          <label class="campo">
            <span class="campo-rotulo">De</span>
            <input v-model="de" type="date" class="entrada" :max="ate" />
          </label>
          <label class="campo">
            <span class="campo-rotulo">Até</span>
            <input v-model="ate" type="date" class="entrada" :min="de" :max="textoData(hoje)" />
          </label>
          <button type="button" class="bt bt-primario pronto" @click="datasAbertas = false">Pronto</button>
        </div>
      </div>
      <button v-if="celular" type="button" data-tutorial="fin-periodo" class="periodo-botao" aria-haspopup="dialog" :aria-expanded="folhaPeriodo" @click="folhaPeriodo = true">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" aria-hidden="true"><rect x="4" y="5" width="16" height="15" rx="2" /><path d="M4 10h16M9 3v4M15 3v4" /></svg>
        <span>{{ rotuloPeriodo }}</span>
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M6 9l6 6 6-6" /></svg>
      </button>
      <div v-if="celular && atalho === 'personalizado'" class="datas">
        <input v-model="de" type="date" class="entrada" aria-label="Data inicial" :max="ate" />
        <span>até</span>
        <input v-model="ate" type="date" class="entrada" aria-label="Data final" :min="de" :max="textoData(hoje)" />
      </div>
      <BotaoAjuda chave="financeiro" rotulo="Como usar o Financeiro" grande class="ajuda-fin" @abrir="abrirTutorial" />
    </header>

    <!-- celular: as cinco seções cabem numa barra só, do mesmo tamanho -->
    <nav v-if="celular" class="secoes-cel" role="tablist" aria-label="Seções de Finanças">
      <button v-for="s in SECOES" :key="s.id" type="button" role="tab" class="aba" :class="{ ativa: secao === s.id }" :aria-selected="secao === s.id" :aria-label="s.nome" @click="secao = s.id">
        {{ s.curto }}
        <i v-if="s.id === 'contas' && contas?.qtdVencidas" class="ponto-alerta" aria-hidden="true" />
      </button>
    </nav>
    <p v-if="celular" class="comparacao-cel">▲▼ comparado com {{ intervalo.comparacao }}</p>

    <SecaoVisaoGeral v-if="secao === 'geral'" :intervalo="intervalo" :contas="contas" @ir="(s) => (secao = s as Secao)" />
    <SecaoVendas v-else-if="secao === 'vendas'" :intervalo="intervalo" />
    <SecaoContasPagar v-else-if="secao === 'contas'" :intervalo="intervalo" @mudou="(d) => (contas = d)" />
    <SecaoPerdas v-else-if="secao === 'perdas'" :intervalo="intervalo" />
    <SecaoCaixa v-else :intervalo="intervalo" />

    <FolhaEscolha v-if="folhaPeriodo" titulo="Período" :subtitulo="`Comparando com ${intervalo.comparacao}`" :opcoes="opcoesPeriodo" :selecionada="atalho" @fechar="folhaPeriodo = false" @escolher="escolherPeriodo" />
    <TutorialFinanceiro v-if="tutorialAberto" v-model:passo="passoTutorial" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
    <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
  </section>
</template>

<style scoped>
.financas {
  min-width: 0;
  padding: 24px 32px 40px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.so-leitor {
  position: absolute;
  width: 1px;
  height: 1px;
  margin: 0;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}
h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.topo {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 12px 16px;
}
/* os dois grupos têm a mesma altura e o mesmo desenho */
.grupo {
  display: flex;
  gap: 2px;
  height: 46px;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: calc(var(--raio-m) + 2px);
  background: var(--cor-painel);
}
.lado-periodo {
  position: relative;
  margin-left: auto;
}
.datas-pop {
  position: absolute;
  top: calc(100% + 8px);
  right: 0;
  z-index: 20;
  display: grid;
  grid-template-columns: 170px 170px auto;
  align-items: end;
  gap: 10px;
  padding: 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  box-shadow: 0 16px 40px var(--cor-sombra);
}
.datas-pop .entrada {
  height: 42px;
}
.datas-pop .pronto {
  height: 42px;
  padding: 0 18px;
  border-radius: 10px;
}
.aba {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 100%;
  padding: 0 16px;
  border: 0;
  border-radius: 9px;
  background: none;
  color: var(--cor-texto-apagado);
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  white-space: nowrap;
  cursor: pointer;
}
.aba:hover:not(.ativa) {
  background: var(--cor-painel-2);
  color: var(--cor-texto);
}
.aba.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.datas {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.datas .entrada {
  width: 150px;
  height: 46px;
}
.alerta-num {
  display: grid;
  place-items: center;
  min-width: 20px;
  height: 20px;
  padding: 0 6px;
  border-radius: 10px;
  background: var(--cor-perigo);
  color: #fff;
  font-size: 11px;
  font-weight: 700;
}
.periodo-botao {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 44px;
  padding: 0 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel);
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .financas {
    padding: calc(14px + env(safe-area-inset-top)) 14px 96px;
    gap: 14px;
  }
  .topo {
    flex-wrap: wrap;
  }
  h1 {
    flex: 1;
  }
  .datas {
    flex: 1 1 100%;
  }
  .datas .entrada {
    flex: 1;
    width: 0;
  }
  .secoes-cel {
    display: grid;
    grid-template-columns: repeat(5, minmax(0, 1fr));
    gap: 2px;
    padding: 4px;
    border: 1px solid var(--cor-linha);
    border-radius: 14px;
    background: var(--cor-painel);
  }
  .secoes-cel .aba {
    position: relative;
    justify-content: center;
    height: 38px;
    padding: 0 4px;
    border-radius: 10px;
    font-size: 13px;
  }
  .ponto-alerta {
    position: absolute;
    top: 6px;
    right: 6px;
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--cor-perigo);
  }
  .comparacao-cel {
    margin: -6px 0 0;
    font-size: 12px;
    color: var(--cor-texto-apagado);
    text-align: center;
  }
}
</style>

<!-- peças comuns das seções (cartões, números, grades) -->
<style>
.financas .fin-kpis {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 16px;
}
.financas .fin-kpis.quatro {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}
.financas .fin-cartao {
  display: flex;
  flex-direction: column;
  gap: 14px;
  min-width: 0;
  padding: 18px 20px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}
.financas .fin-cab {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.financas .fin-cab h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
}
.financas .fin-cab p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
/*
 * Grades alinhadas às colunas dos números de cima (mesmo espaçamento de 16px):
 * fin-duas = 3 + 2 das 5 colunas da Visão geral; fin-meio = 2 + 2 das 4 colunas das outras seções.
 * Cartões da mesma linha esticam até a mesma altura.
 */
.financas .fin-duas {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 16px;
  align-items: stretch;
}
.financas .fin-duas > :first-child {
  grid-column: span 3;
}
.financas .fin-duas > :last-child {
  grid-column: span 2;
}
.financas .fin-meio {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  align-items: stretch;
}
.financas .fin-coluna {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
.financas .fin-coluna > .fin-cartao:last-child {
  flex: 1;
}
.financas .fin-vazio {
  display: grid;
  gap: 4px;
  margin: 0;
  padding: 28px 12px;
  text-align: center;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.financas .fin-vazio strong {
  color: var(--cor-texto);
}
.financas .bt.pequeno {
  height: 34px;
  padding: 0 14px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 600;
}
.financas .acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
.financas .entrada.grande {
  height: 50px;
  font-size: 18px;
  font-weight: 600;
}
@media (max-width: 1250px) {
  .financas .fin-kpis {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
  .financas .fin-duas,
  .financas .fin-meio {
    grid-template-columns: minmax(0, 1fr);
  }
  .financas .fin-duas > * {
    grid-column: auto !important;
  }
}
@media (max-width: 700px) {
  /* números: grade 2×2, todos à vista; na Visão geral o faturamento vai em cima, na largura toda */
  .financas .fin-kpis,
  .financas .fin-kpis.quatro {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }
  .financas .fin-kpis:not(.quatro) > :first-child {
    grid-column: 1 / -1;
  }
  .financas .fin-cab p {
    font-size: 12px;
    line-height: 1.4;
  }
  .financas .fin-cartao {
    padding: 14px;
    border-radius: 14px;
  }
  .financas .acao {
    min-width: 0;
  }
}
</style>
