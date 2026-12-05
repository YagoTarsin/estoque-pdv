<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { mensagemDeErro } from '@/api/http'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import FolhaAcoes from '@/components/comum/FolhaAcoes.vue'
import FolhaEscolha from '@/components/comum/FolhaEscolha.vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import Paginacao from '@/components/comum/Paginacao.vue'
import { useCelular } from '@/composables/useCelular'
import { usePaginacao } from '@/composables/usePaginacao'
import { usePermissao } from '@/composables/usePermissao'
import { useTutorial } from '@/composables/useTutorial'
import { estoqueApi, NOMES_CENTRO, NOMES_TIPO, saldoTexto, type Categoria, type ItemFicha, type Movimento, type Produto } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { dataHora, moeda } from '@/utils/formatacao'
import { prenderVoltar } from '@/utils/voltar'
import { barraSaldo, margemPercentual } from './calculos'
import ContagemEstoque from './ContagemEstoque.vue'
import MovimentoEstoque from './MovimentoEstoque.vue'
import ProdutoFormulario from './ProdutoFormulario.vue'
import TutorialEstoque from './TutorialEstoque.vue'

/**
 * Estoque — visual novo: resumos no topo, filtro por tipo, tabela limpa (uma ação por linha) e painel de detalhe.
 * No celular: resumos compactos, filtro numa folha, lista em cartões, detalhe em tela cheia e "+" flutuante para novo produto.
 */
const { pode } = usePermissao()
const aviso = useAvisoStore()

type Filtro = 'Todos' | 'Produtos' | 'Ficha técnica' | 'Insumos' | 'Chopp' | 'Alertas'
const FILTROS: Record<Filtro, (p: Produto) => boolean> = {
  Todos: () => true,
  Produtos: (p) => p.tipo === 'PRODUTO',
  'Ficha técnica': (p) => p.tipo === 'COMPOSTO',
  Insumos: (p) => p.tipo === 'INSUMO' || p.tipo === 'PREPARO',
  Chopp: (p) => p.tipo === 'CHOPP',
  Alertas: (p) => p.estoqueBaixo,
}
const TIPOS: Record<Produto['tipo'], string> = { PRODUTO: 'Produto', COMPOSTO: 'Ficha técnica', INSUMO: 'Insumo', CHOPP: 'Chopp', PREPARO: 'Pré-preparo' }
const MOVIMENTOS: Record<string, string> = {
  ENTRADA: 'Entrada', BARRIL: 'Barril', VENDA: 'Venda', CONTA: 'Saída por conta', DEVOLUCAO: 'Devolução', CANCELAMENTO: 'Venda cancelada',
  PERDA: 'Perda', AJUSTE: 'Ajuste', CONTAGEM: 'Contagem', PRODUCAO: 'Produção',
}

const produtos = ref<Produto[]>([])
const categorias = ref<Categoria[]>([])
const busca = ref('')
const filtro = ref<Filtro>('Todos')
const selecionadoId = ref<string | null>(null)
const movimentos = ref<Movimento[]>([])
const ficha = ref<ItemFicha[]>([])
const formulario = ref<{ id?: string } | null>(null)
const movimento = ref<{ produto: Produto; modo: 'ENTRADA' | 'PERDA' | 'KARDEX' } | null>(null)
const contagem = ref(false)
const excluindo = ref<Produto | null>(null)

const celular = useCelular()
const buscaAberta = ref(false)
const campoBusca = ref<HTMLInputElement | null>(null)
const folhaFiltro = ref(false)
const folhaMais = ref(false)
const router = useRouter()
const detalheAberto = ref(false)
let soltarDetalhe: ((opcoes?: { navegando?: boolean }) => void) | null = null

/** No celular o detalhe é uma tela cheia por cima da lista; o "voltar" do aparelho fecha ela. */
function abrirDetalhe(p: Produto) {
  selecionadoId.value = p.id
  if (!celular.value) return
  detalheAberto.value = true
  soltarDetalhe ??= prenderVoltar(() => {
    soltarDetalhe = null
    detalheAberto.value = false
  })
}
function fecharDetalhe() {
  detalheAberto.value = false
  soltarDetalhe?.()
  soltarDetalhe = null
}
// saindo da tela (ex.: "Barris e trocas" leva para a tela de chopp) o passo do histórico fica: voltar não pode desfazer a navegação
onBeforeUnmount(() => soltarDetalhe?.({ navegando: true }))

function verAlertas() {
  filtro.value = 'Alertas'
  if (!celular.value) selecionadoId.value = alertas.value[0]?.id ?? selecionadoId.value
}

async function alternarBusca() {
  buscaAberta.value = !buscaAberta.value
  if (!buscaAberta.value) {
    busca.value = ''
    return
  }
  await nextTick()
  campoBusca.value?.focus()
}
const opcoesFiltro = computed(() => (Object.keys(FILTROS) as Filtro[]).map((f) => ({ id: f, rotulo: f === 'Alertas' ? 'Abaixo do mínimo' : f, detalhe: `${contagens.value[f]} ${contagens.value[f] === 1 ? 'item' : 'itens'}` })))
function escolherFiltro(id: string) {
  filtro.value = id as Filtro
  folhaFiltro.value = false
}
const acoesMais = computed(() => [
  { id: 'receitas', rotulo: 'Drinks, porções e ingredientes', descricao: 'Fichas em kg/L, pré-preparo, validade e desperdício', icone: 'resumo' as const },
  { id: 'chopp', rotulo: 'Chopp e barris', descricao: 'Torneiras, troca de barril e desperdício', icone: 'historico' as const },
  ...(pode('ESTOQUE_EDITAR') ? [{ id: 'contagem', rotulo: 'Fazer contagem', descricao: 'Conferir o estoque item por item', icone: 'contagem' as const }] : []),
  { id: 'csv', rotulo: 'Exportar CSV', descricao: 'Planilha com os itens da lista', icone: 'baixar' as const },
])
function escolherMais(id: string) {
  folhaMais.value = false
  if (id === 'contagem') contagem.value = true
  else if (id === 'chopp') router.push(rotaChopp)
  else if (id === 'receitas') router.push(rotaReceitas)
  else exportarCsv()
}

const lista = computed(() => {
  const t = busca.value.trim().toLowerCase()
  return produtos.value.filter((p) => FILTROS[filtro.value](p) && (!t || p.nome.toLowerCase().includes(t) || (p.categoriaNome ?? '').toLowerCase().includes(t)))
})
// 20 por página; mudar filtro ou busca volta para a primeira
const pag = usePaginacao(lista, [busca, filtro])
const contagens = computed(() => Object.fromEntries((Object.keys(FILTROS) as Filtro[]).map((f) => [f, produtos.value.filter(FILTROS[f]).length])) as Record<Filtro, number>)
const alertas = computed(() => produtos.value.filter((p) => p.estoqueBaixo))
const valorEstoque = computed(() => produtos.value.filter((p) => p.tipo !== 'COMPOSTO').reduce((s, p) => s + Math.max(p.quantidade, 0) * p.custoUnitario, 0))
const selecionado = computed(() => produtos.value.find((p) => p.id === selecionadoId.value) ?? null)

function custoTexto(p: Produto) {
  if (p.unidade === 'ML') return `${moeda(p.custoUnitario * 1000)}/L`
  if (p.unidade === 'G') return `${moeda(p.custoUnitario * 1000)}/kg`
  return moeda(p.custoUnitario)
}
function margem(p: Produto) {
  const m = p.tipo === 'PRODUTO' || p.tipo === 'COMPOSTO' ? margemPercentual(p.precoVenda, p.custoUnitario) : null
  return m === null ? '—' : `${m}%`
}
function barra(p: Produto) {
  return barraSaldo(p.quantidade, p.estoqueMinimo)
}
function acao(p: Produto) {
  return p.tipo === 'COMPOSTO' ? 'Ver ficha' : p.tipo === 'CHOPP' ? 'Barris' : p.tipo === 'PREPARO' ? 'Produzir' : 'Entrada'
}

async function carregar() {
  try {
    produtos.value = await estoqueApi.produtos({ tipos: ['PRODUTO', 'COMPOSTO', 'INSUMO', 'CHOPP', 'PREPARO'] })
    if (!selecionado.value) selecionadoId.value = (alertas.value[0] ?? produtos.value[0])?.id ?? null
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}

watch(selecionadoId, async (id) => {
  movimentos.value = []
  ficha.value = []
  const p = selecionado.value
  if (!id || !p) return
  try {
    if (p.tipo === 'COMPOSTO') ficha.value = (await estoqueApi.produto(id)).ficha
    else movimentos.value = (await estoqueApi.movimentos(id)).slice(0, 6)
  } catch {
    /* o painel fica sem a lista */
  }
})

/** Ação principal de cada tipo: entrada (produto/insumo), ficha (composto) ou barris (chopp, em Ajustes). */
const rotaChopp = { name: 'chopp' }
const rotaReceitas = { name: 'receitas' }
/** Drink, porção e pré-preparo abrem na tela de receitas (ficha em kg/L, fator, produção); o resto, entrada. */
function executarAcao(p: Produto) {
  if (p.tipo === 'COMPOSTO' || p.tipo === 'PREPARO') router.push({ name: 'receitas', query: { abrir: p.id } })
  else if (p.tipo !== 'CHOPP') movimento.value = { produto: p, modo: 'ENTRADA' }
}

function recarregar() {
  formulario.value = null
  movimento.value = null
  const id = selecionadoId.value
  void carregar().then(() => {
    // força recarregar o histórico do selecionado
    selecionadoId.value = null
    selecionadoId.value = id
  })
}

async function excluir() {
  try {
    await estoqueApi.excluirProduto(excluindo.value!.id)
    aviso.sucesso('Produto excluído')
    if (selecionadoId.value === excluindo.value!.id) {
      selecionadoId.value = null
      fecharDetalhe()
    }
    excluindo.value = null
    await carregar()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}

function exportarCsv() {
  const n = (v: number, d = 2) => v.toFixed(d).replace('.', ',')
  const linhas = [['Nome', 'Tipo', 'Categoria', 'Saldo', 'Unidade', 'Mínimo', 'Custo unitário', 'Preço venda', 'Valor em estoque', 'Centro de custo', 'Fornecedor']]
  for (const p of lista.value) {
    linhas.push([p.nome, NOMES_TIPO[p.tipo], p.categoriaNome ?? '', n(p.quantidade, 3), p.unidade, n(p.estoqueMinimo, 3), n(p.custoUnitario, 4), n(p.precoVenda), n(Math.max(p.quantidade, 0) * p.custoUnitario), NOMES_CENTRO[p.centroCusto], p.fornecedor ?? ''])
  }
  const csv = '﻿' + linhas.map((l) => l.map((c) => `"${c.replaceAll('"', '""')}"`).join(';')).join('\r\n')
  const a = document.createElement('a')
  a.href = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }))
  a.download = `estoque-${new Date().toISOString().slice(0, 10)}.csv`
  a.click()
  URL.revokeObjectURL(a.href)
}

// tutorial ("?"): os destaques do detalhe escolhem um item com entrada (produto ou insumo); no celular abrem o detalhe
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial(async (d) => {
  if (d.aba === 'detalhe') {
    const comEntrada = (p: Produto | null) => !!p && (p.tipo === 'PRODUTO' || p.tipo === 'INSUMO')
    if (!comEntrada(selecionado.value)) {
      const p = pag.itens.value.find(comEntrada) ?? produtos.value.find(comEntrada)
      if (p) selecionadoId.value = p.id
    }
    if (celular.value && selecionado.value) abrirDetalhe(selecionado.value)
  } else if (celular.value && detalheAberto.value) {
    fecharDetalhe()
  }
  await nextTick()
  await new Promise((r) => setTimeout(r, 300)) // as movimentações do item chegam
})

onMounted(async () => {
  categorias.value = await estoqueApi.categorias().catch(() => [])
  await carregar()
})
</script>

<template>
  <div class="estoque-tela numeros">
    <section class="principal">
      <!-- topo: resumo do estoque numa linha · atalhos (receitas, chopp, contagem, CSV) · novo produto; a busca fica abaixo das abas -->
      <header class="topo">
        <h1 :class="{ 'so-leitor': !celular }">Estoque</h1>
        <div v-if="!celular" class="resumo-linha" data-tutorial="es-resumo" role="group" aria-label="Resumo do estoque">
          <span><b>{{ moeda(valorEstoque) }}</b> em estoque</span>
          <i aria-hidden="true" />
          <span><b>{{ produtos.length }}</b> {{ produtos.length === 1 ? 'item' : 'itens' }}</span>
          <template v-if="alertas.length">
            <i aria-hidden="true" />
            <button type="button" class="alerta-min" @click="verAlertas">
              <b>{{ alertas.length }}</b> abaixo do mínimo
            </button>
          </template>
        </div>
        <span v-if="!celular" class="espaco" />
        <template v-if="celular">
          <button type="button" class="bt redondo" :class="{ ativo: buscaAberta }" :aria-label="buscaAberta ? 'Fechar busca' : 'Buscar no estoque'" :aria-pressed="buscaAberta" @click="alternarBusca">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
          </button>
          <button type="button" class="bt redondo" data-tutorial="es-mais" aria-label="Mais opções" aria-haspopup="menu" @click="folhaMais = true">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="1.8" /><circle cx="12" cy="12" r="1.8" /><circle cx="19" cy="12" r="1.8" /></svg>
          </button>
        </template>
        <span v-else class="atalhos" data-tutorial="es-atalhos">
          <RouterLink :to="rotaReceitas" class="bt redondo" aria-label="Drinks, porções e ingredientes" title="Drinks, porções e ingredientes">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 12h16a8 8 0 0 1-16 0z" /><path d="M8 9c0-1.5 1-2 1-3.5M12 9c0-1.5 1-2 1-3.5M16 9c0-1.5 1-2 1-3.5" /></svg>
          </RouterLink>
          <RouterLink :to="rotaChopp" class="bt redondo" aria-label="Chopp e barris" title="Chopp e barris">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M6 7h10v12a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1z" /><path d="M16 10h2a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2h-2" /><path d="M6 7a3 3 0 0 1 3-3h4a3 3 0 0 1 3 3" /><path d="M9.5 11v6M12.5 11v6" /></svg>
          </RouterLink>
          <button v-if="pode('ESTOQUE_EDITAR')" type="button" class="bt redondo" data-tutorial="es-contagem" aria-label="Fazer contagem" title="Fazer contagem" @click="contagem = true">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="5" y="4" width="14" height="17" rx="2" /><path d="M9 4V3h6v1M9 11l2 2 4-4M9 17h6" /></svg>
          </button>
          <button type="button" class="bt redondo" aria-label="Exportar CSV" title="Exportar CSV" @click="exportarCsv">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 4v11M7 10l5 5 5-5M5 20h14" /></svg>
          </button>
        </span>
        <BotaoAjuda chave="estoque" rotulo="Como usar o Estoque" grande @abrir="abrirTutorial" />
        <button v-if="pode('ESTOQUE_CRIAR')" type="button" class="bt bt-primario novo" data-tutorial="es-novo" :aria-label="celular ? 'Novo produto' : undefined" @click="formulario = {}">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
          <span class="so-largo">Novo produto</span>
        </button>
      </header>

      <!-- celular: resumo em três números -->
      <div v-if="celular" class="resumo-cel" data-tutorial="es-resumo">
        <div><small>Em estoque</small><b>{{ moeda(valorEstoque) }}</b></div>
        <div><small>Itens</small><b>{{ produtos.length }}</b></div>
        <button type="button" :class="{ alerta: alertas.length }" @click="verAlertas"><small>Abaixo do mín.</small><b>{{ alertas.length }}</b></button>
      </div>

      <div class="ferramentas">
        <label v-if="celular && buscaAberta" class="campo-busca busca">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
          <input ref="campoBusca" v-model="busca" aria-label="Buscar no estoque" placeholder="Buscar no estoque" />
        </label>
        <button v-if="celular" type="button" class="filtro-tipo" data-tutorial="es-abas" aria-haspopup="dialog" :aria-expanded="folhaFiltro" @click="folhaFiltro = true">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" aria-hidden="true"><path d="M4 6h16M7 12h10M10 18h4" /></svg>
          <span class="filtro-nome">{{ filtro === 'Alertas' ? 'Abaixo do mínimo' : filtro }}</span>
          <span class="filtro-qtd">{{ lista.length }} {{ lista.length === 1 ? 'item' : 'itens' }}</span>
          <svg class="filtro-seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M6 9l6 6 6-6" /></svg>
        </button>
        <div v-else class="abas" data-tutorial="es-abas" role="tablist" aria-label="Tipo">
          <button v-for="f in (Object.keys(FILTROS) as Filtro[])" :key="f" type="button" role="tab" class="aba" :class="{ ativa: filtro === f, 'aba-alerta': f === 'Alertas' && contagens[f] > 0 }" :aria-selected="filtro === f" @click="filtro = f">
            {{ f === 'Alertas' ? 'Abaixo do mínimo' : f }}
            <span class="aba-num">{{ contagens[f] }}</span>
          </button>
        </div>
        <label v-if="!celular" class="campo-busca busca-larga">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
          <input ref="campoBusca" v-model="busca" aria-label="Buscar no estoque" placeholder="Buscar produto ou categoria" />
        </label>
      </div>

      <div v-if="celular" class="cartoes" data-tutorial="es-lista">
        <p v-if="!lista.length" class="nada">Nenhum item.</p>
        <button v-for="p in pag.itens.value" :key="p.id" type="button" class="cartao-item" :class="{ baixo: p.estoqueBaixo }" @click="abrirDetalhe(p)">
          <span class="mini"><FotoItem :chave="p.fotoKey" :alt="p.nome" /></span>
          <span class="corpo-item">
            <span class="linha1">
              <strong>{{ p.nome }}</strong>
              <span class="saldo-cel" :class="{ baixo: p.estoqueBaixo }">{{ p.tipo === 'COMPOSTO' ? 'Pela ficha' : saldoTexto(p.quantidade, p.unidade) }}</span>
            </span>
            <span class="linha2">
              <span class="tipo">{{ TIPOS[p.tipo] }}</span>
              <small>{{ p.categoriaNome ?? 'Sem categoria' }}</small>
            </span>
            <span v-if="p.tipo !== 'COMPOSTO'" class="trilha"><span :class="{ baixo: p.estoqueBaixo }" :style="{ width: `${barra(p)}%` }" /></span>
            <span class="linha3">
              <span>Custo <b>{{ custoTexto(p) }}</b></span>
              <span v-if="p.tipo === 'PRODUTO' || p.tipo === 'COMPOSTO'">Venda <b>{{ moeda(p.precoVenda) }}</b></span>
              <span v-if="p.tipo === 'PRODUTO' || p.tipo === 'COMPOSTO'">Margem <b>{{ margem(p) }}</b></span>
            </span>
          </span>
        </button>
      </div>
      <Paginacao v-if="celular" v-model:pagina="pag.pagina.value" :paginas="pag.paginas.value" :de="pag.de.value" :ate="pag.ate.value" :total="pag.total.value" rotulo="Páginas do estoque" />

      <div v-if="!celular" class="tabela-caixa" data-tutorial="es-lista">
        <div class="tabela">
          <div class="cab">
            <span>Produto</span><span>Tipo</span><span>Saldo</span><span>Custo</span><span>Venda</span><span>Margem</span><span></span>
          </div>
          <p v-if="!lista.length" class="nada">Nenhum item.</p>
          <div v-for="p in pag.itens.value" :key="p.id" class="linha" :class="{ selecionada: p.id === selecionadoId }" @click="selecionadoId = p.id">
            <button type="button" class="produto" :aria-label="`Ver detalhes de ${p.nome}`" @click="selecionadoId = p.id">
              <span class="mini"><FotoItem :chave="p.fotoKey" /></span>
              <span class="nomes"><strong>{{ p.nome }}</strong><small>{{ p.categoriaNome ?? 'Sem categoria' }}</small></span>
            </button>
            <span><span class="tipo">{{ TIPOS[p.tipo] }}</span></span>
            <span class="saldo">
              <template v-if="p.tipo === 'COMPOSTO'"><span class="apagado">Sai pela ficha</span></template>
              <template v-else>
                <span :class="{ baixo: p.estoqueBaixo }">{{ saldoTexto(p.quantidade, p.unidade) }}</span>
                <span class="trilha"><span :class="{ baixo: p.estoqueBaixo }" :style="{ width: `${barra(p)}%` }" /></span>
              </template>
            </span>
            <span class="apagado">{{ custoTexto(p) }}</span>
            <span>{{ p.tipo === 'INSUMO' || p.tipo === 'CHOPP' ? '—' : moeda(p.precoVenda) }}</span>
            <span class="apagado">{{ margem(p) }}</span>
            <span class="acao">
              <RouterLink v-if="p.tipo === 'CHOPP'" :to="rotaChopp" class="bt bt-pequeno">Barris</RouterLink>
              <button v-else-if="pode('ESTOQUE_EDITAR')" type="button" class="bt bt-pequeno" @click="executarAcao(p)">{{ acao(p) }}</button>
            </span>
          </div>
        </div>
      </div>
      <Paginacao v-if="!celular" v-model:pagina="pag.pagina.value" :paginas="pag.paginas.value" :de="pag.de.value" :ate="pag.ate.value" :total="pag.total.value" rotulo="Páginas do estoque" />
    </section>

    <Teleport to="body" :disabled="!celular">
    <aside v-if="selecionado && (!celular || detalheAberto)" class="detalhe" :class="{ 'tela-cheia': celular }" :role="celular ? 'dialog' : undefined" :aria-modal="celular ? 'true' : undefined" aria-label="Detalhe do produto">
      <header v-if="celular" class="cab-detalhe">
        <button type="button" class="voltar" aria-label="Voltar à lista" @click="fecharDetalhe">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
        </button>
        <span>Detalhe do item</span>
      </header>
      <div class="foto-grande"><FotoItem :chave="selecionado.fotoKey" :alt="selecionado.nome" /></div>
      <div class="nome-detalhe">
        <h2>{{ selecionado.nome }}</h2>
        <p class="apagado">{{ selecionado.categoriaNome ?? 'Sem categoria' }} · {{ TIPOS[selecionado.tipo] }} · {{ NOMES_CENTRO[selecionado.centroCusto] }}</p>
      </div>
      <div class="numeros-detalhe" data-tutorial="es-numeros">
        <div><span>Em estoque</span><strong :class="{ baixo: selecionado.estoqueBaixo }">{{ selecionado.tipo === 'COMPOSTO' ? 'Pela ficha' : saldoTexto(selecionado.quantidade, selecionado.unidade) }}</strong></div>
        <div><span>Mínimo</span><strong>{{ selecionado.tipo === 'COMPOSTO' ? '—' : saldoTexto(selecionado.estoqueMinimo, selecionado.unidade) }}</strong></div>
        <div><span>{{ selecionado.tipo === 'COMPOSTO' ? 'Custo pela ficha' : 'Custo médio' }}</span><strong>{{ custoTexto(selecionado) }}</strong></div>
        <div><span>Margem</span><strong>{{ margem(selecionado) }}</strong></div>
      </div>
      <div class="acoes-detalhe">
        <RouterLink v-if="selecionado.tipo === 'CHOPP'" :to="rotaChopp" class="bt bt-primario cresce">Barris e trocas</RouterLink>
        <button v-else-if="pode('ESTOQUE_EDITAR')" type="button" class="bt bt-primario cresce" data-tutorial="es-entrada" @click="executarAcao(selecionado)">{{ selecionado.tipo === 'COMPOSTO' ? 'Editar ficha técnica' : 'Registrar entrada' }}</button>
        <button v-if="pode('ESTOQUE_EDITAR') && selecionado.tipo !== 'COMPOSTO' && selecionado.tipo !== 'CHOPP'" type="button" class="bt" data-tutorial="es-perda" @click="movimento = { produto: selecionado, modo: 'PERDA' }">Perda</button>
        <button v-if="pode('ESTOQUE_EDITAR') && selecionado.tipo !== 'CHOPP' && selecionado.tipo !== 'COMPOSTO'" type="button" class="bt" @click="formulario = { id: selecionado.id }">Editar</button>
      </div>

      <div v-if="selecionado.tipo === 'COMPOSTO'" class="lista-detalhe">
        <span class="rotulo">Ficha técnica</span>
        <div v-for="f in ficha" :key="f.insumoId" class="mov">
          <span class="nomes"><strong>{{ f.insumoNome }}</strong><small>{{ saldoTexto(f.quantidade, f.unidade) }} por venda</small></span>
          <span class="apagado">{{ moeda(f.custo) }}</span>
        </div>
      </div>
      <div v-else class="lista-detalhe" data-tutorial="es-historico">
        <span class="rotulo">Últimas movimentações</span>
        <p v-if="!movimentos.length" class="sem-mov">Nenhuma movimentação ainda</p>
        <div v-for="m in movimentos" :key="m.id" class="mov">
          <span class="seta" :class="{ entra: m.quantidade > 0 }" aria-hidden="true">{{ m.quantidade > 0 ? '↑' : '↓' }}</span>
          <span class="nomes"><strong>{{ MOVIMENTOS[m.tipo] ?? m.tipo }}</strong><small>{{ dataHora(m.ocorridoEm) }}{{ m.usuarioNome ? ` · ${m.usuarioNome}` : '' }}</small></span>
          <span class="qtd" :class="{ entra: m.quantidade > 0 }">{{ m.quantidade > 0 ? '+' : '−' }}{{ saldoTexto(Math.abs(m.quantidade), selecionado.unidade) }}</span>
        </div>
        <button v-if="movimentos.length" type="button" class="link" @click="movimento = { produto: selecionado, modo: 'KARDEX' }">Ver histórico completo</button>
      </div>
      <button v-if="pode('ESTOQUE_EXCLUIR') && selecionado.tipo !== 'CHOPP'" type="button" class="link perigo" @click="excluindo = selecionado">Excluir produto</button>
    </aside>
    </Teleport>

    <TutorialEstoque v-if="tutorialAberto" v-model:passo="passoTutorial" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
    <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
    <FolhaEscolha v-if="folhaFiltro" titulo="Mostrar" subtitulo="Filtrar a lista do estoque" :opcoes="opcoesFiltro" :selecionada="filtro" @fechar="folhaFiltro = false" @escolher="escolherFiltro" />
    <FolhaAcoes v-if="folhaMais" titulo="Estoque" :acoes="acoesMais" @fechar="folhaMais = false" @escolher="escolherMais" />

    <ProdutoFormulario v-if="formulario" :produto-id="formulario.id" :categorias="categorias" @fechar="formulario = null" @salvo="recarregar" />
    <MovimentoEstoque v-if="movimento" :produto="movimento.produto" :modo="movimento.modo" @fechar="movimento = null" @salvo="recarregar" />
    <ContagemEstoque v-if="contagem" :produtos="produtos" @fechar="contagem = false" @salvo="recarregar" />
    <ModalBase v-if="excluindo" titulo="Excluir produto" largura="420px" @fechar="excluindo = null">
      <p>Excluir <strong>{{ excluindo.nome }}</strong>? O histórico de vendas continua com o nome gravado.</p>
      <template #rodape>
        <button type="button" class="btn" @click="excluindo = null">Cancelar</button>
        <button type="button" class="btn btn-perigo" @click="excluir">Excluir</button>
      </template>
    </ModalBase>
  </div>
</template>

<style scoped>
.estoque-tela {
  display: flex;
  flex-wrap: wrap;
  min-height: 100%;
}
.principal {
  flex: 999 1 560px;
  min-width: 0;
  padding: 28px 32px;
  display: flex;
  flex-direction: column;
  gap: 22px;
}
.topo {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.apagado {
  margin: 0;
  color: var(--cor-texto-apagado);
  font-size: 13px;
}
.atalhos {
  display: flex;
  align-items: center;
  gap: 10px;
}
.ferramentas {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.busca {
  flex: 1 1 240px;
  max-width: 360px;
}
.busca input {
  height: 42px;
  padding-right: 14px;
}
.tabela-caixa {
  overflow-x: auto;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.tabela {
  min-width: 760px;
}
.cab,
.linha {
  display: grid;
  grid-template-columns: 2.4fr 1fr 1.8fr 1fr 1fr 0.8fr 104px;
  gap: 12px;
  align-items: center;
  padding: 12px 18px;
}
.cab {
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
  border-bottom: 1px solid var(--cor-linha);
}
.linha {
  border-bottom: 1px solid color-mix(in srgb, var(--cor-linha) 60%, transparent);
  font-size: 14px;
  cursor: pointer;
}
.linha:last-child {
  border-bottom: 0;
}
.linha:hover {
  background: var(--cor-painel);
}
.linha.selecionada {
  background: var(--cor-painel);
  box-shadow: inset 3px 0 0 var(--cor-destaque);
}
.nada {
  margin: 0;
  padding: 24px;
  color: var(--cor-texto-apagado);
  text-align: center;
}
.produto {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
  padding: 0;
  border: 0;
  background: none;
  color: inherit;
  text-align: left;
  cursor: pointer;
}
.mini {
  flex: none;
  display: block;
  width: 40px;
  height: 40px;
  padding: 3px;
  border-radius: 10px;
  background: var(--cor-painel-2);
}
.nomes {
  display: grid;
  min-width: 0;
}
.nomes strong {
  font-size: 14px;
  font-weight: 600;
}
.nomes small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.tipo {
  padding: 4px 9px;
  border-radius: 8px;
  background: var(--cor-painel-2);
  color: var(--cor-texto-apagado);
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
}
.saldo {
  display: grid;
  gap: 6px;
  padding-right: 12px;
  font-weight: 600;
}
.trilha {
  display: block;
  height: 4px;
  border-radius: 2px;
  background: var(--cor-linha);
}
.trilha span {
  display: block;
  height: 4px;
  border-radius: 2px;
  background: var(--cor-sucesso);
}
.trilha span.baixo {
  background: var(--cor-perigo);
}
.baixo {
  color: var(--cor-perigo);
}
.acao {
  display: flex;
  justify-content: flex-end;
}
a.bt {
  text-decoration: none;
}

/* painel de detalhe */
.detalhe {
  flex: 1 1 340px;
  max-width: 380px;
  min-width: 300px;
  display: flex;
  flex-direction: column;
  gap: 20px;
  padding: 28px 24px;
  background: var(--cor-carrinho);
  border-left: 1px solid var(--cor-lateral-linha);
  height: 100vh;
  overflow: auto;
  position: sticky;
  top: 0;
}
.foto-grande {
  flex: none;
  height: 180px;
  padding: 12px;
  border-radius: 18px;
  background: var(--cor-painel);
}
.nome-detalhe {
  display: grid;
  gap: 4px;
}
.nome-detalhe h2 {
  margin: 0;
  font-size: 20px;
}
.numeros-detalhe {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}
.numeros-detalhe div {
  display: grid;
  gap: 4px;
  padding: 14px;
  border-radius: 14px;
  background: var(--cor-painel);
}
.numeros-detalhe span {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.numeros-detalhe strong {
  font-size: 18px;
}
.acoes-detalhe {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.acoes-detalhe .bt {
  flex: 1 1 0;
}
.cresce {
  flex: 1 1 100% !important;
}
.acoes-detalhe .bt {
  height: 46px;
}
.lista-detalhe {
  display: grid;
  gap: 10px;
}
.rotulo {
  font-size: 13px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.sem-mov {
  margin: 0;
  padding: 14px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-m);
  color: var(--cor-texto-apagado);
  font-size: 13px;
  text-align: center;
}
.mov {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px;
  border-radius: var(--raio-m);
  background: var(--cor-painel);
}
.mov .nomes {
  flex: 1;
}
.seta {
  width: 32px;
  height: 32px;
  border-radius: 9px;
  display: grid;
  place-items: center;
  font-weight: 700;
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
  color: var(--cor-perigo);
}
.seta.entra {
  background: color-mix(in srgb, var(--cor-sucesso) 14%, transparent);
  color: var(--cor-sucesso);
}
.qtd {
  font-weight: 600;
  color: var(--cor-perigo);
}
.qtd.entra {
  color: var(--cor-sucesso);
}
.link {
  align-self: flex-start;
  padding: 4px 0;
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
  font-size: 13px;
  cursor: pointer;
}
.link:hover {
  color: var(--cor-texto);
}
.link.perigo {
  margin-top: auto;
  color: var(--cor-perigo);
}
@media (max-width: 1100px) {
  .detalhe {
    max-width: none;
    height: auto;
    position: static;
    border-left: 0;
    border-top: 1px solid var(--cor-lateral-linha);
  }
}
.so-largo {
  display: inline;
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
.topo {
  flex-wrap: nowrap;
}
.topo .espaco {
  flex: 1;
}
.busca-larga {
  flex: 1 1 100%;
}
.busca-larga input {
  height: 46px;
}
/* resumo do estoque numa linha, do tamanho dos outros controles */
.resumo-linha {
  flex: none;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 42px;
  padding: 0 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel);
  font-size: 14px;
  color: var(--cor-texto-apagado);
  white-space: nowrap;
}
.resumo-linha b {
  color: var(--cor-texto);
  font-weight: 700;
}
.resumo-linha i {
  width: 1px;
  height: 18px;
  background: var(--cor-linha);
}
.alerta-min {
  padding: 4px 10px;
  margin-right: -8px;
  border: 0;
  border-radius: 999px;
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
  color: var(--cor-perigo);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.alerta-min b {
  color: var(--cor-perigo);
}
.redondo {
  flex: none;
  width: 42px;
  padding: 0;
}
/* filtro por tipo: barra única, igual às categorias do Caixa */
.abas {
  align-self: center;
  justify-content: center;
  max-width: 100%;
  margin: 0 auto;
  display: flex;
  flex-wrap: wrap;
  gap: 2px;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: calc(var(--raio-m) + 2px);
  background: var(--cor-painel);
}
.aba {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  height: 34px;
  padding: 0 8px 0 14px;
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
.aba .aba-num {
  min-width: 22px;
  height: 20px;
  padding: 0 6px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--cor-painel-2);
  font-size: 12px;
}
.aba.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.aba.ativa .aba-num {
  background: color-mix(in srgb, var(--cor-fundo) 16%, transparent);
}
.aba-alerta:not(.ativa) .aba-num {
  background: color-mix(in srgb, var(--cor-perigo) 18%, transparent);
  color: var(--cor-perigo);
}
.resumo-cel {
  display: none;
}
/* telas médias: o resumo ganha a linha de cima e a busca com os botões vão para baixo */
@media (min-width: 701px) and (max-width: 900px) {
  .topo {
    flex-wrap: wrap;
  }
  .resumo-linha {
    flex: 1 1 100%;
    justify-content: center;
  }
  .topo .espaco {
    display: none;
  }
}
.filtro-tipo,
.cartoes {
  display: none;
}

/* ---------- celular ---------- */
@media (max-width: 700px) {
  .so-largo {
    display: none;
  }
  .principal {
    padding: calc(14px + env(safe-area-inset-top)) 14px 96px;
    gap: 14px;
  }
  .topo {
    flex-wrap: nowrap;
    gap: 8px;
  }
  h1 {
    flex: 1;
    min-width: 0;
    font-size: 24px;
  }
  .resumo-cel {
    display: grid;
    grid-template-columns: 1.4fr 1fr 1.2fr;
    border: 1px solid var(--cor-linha);
    border-radius: 14px;
    background: var(--cor-painel);
    overflow: hidden;
  }
  .resumo-cel > * {
    display: grid;
    gap: 2px;
    padding: 10px 12px;
    border: 0;
    border-left: 1px solid var(--cor-linha);
    background: none;
    color: var(--cor-texto);
    font-family: inherit;
    text-align: left;
  }
  .resumo-cel > :first-child {
    border-left: 0;
  }
  .resumo-cel small {
    font-size: 12px;
    color: var(--cor-texto-apagado);
    white-space: nowrap;
  }
  .resumo-cel b {
    font-size: 17px;
    white-space: nowrap;
  }
  .resumo-cel .alerta,
  .resumo-cel .alerta small {
    color: var(--cor-perigo);
  }
  .redondo {
    flex: none;
    width: 44px;
    height: 44px;
    padding: 0;
    border-radius: 14px;
  }
  .redondo.ativo {
    background: var(--cor-texto);
    color: var(--cor-fundo);
    border-color: var(--cor-texto);
  }
  /* "Novo produto" vira o botão flutuante "+" acima da barra de navegação */
  .novo {
    position: fixed;
    right: 16px;
    bottom: calc(var(--altura-barra-celular) + 16px + env(safe-area-inset-bottom));
    z-index: 30;
    width: 58px;
    height: 58px;
    padding: 0;
    border-radius: 18px;
    box-shadow: 0 12px 28px var(--cor-sombra);
  }
  .novo svg {
    width: 24px;
    height: 24px;
  }
  .ferramentas {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }
  .busca {
    flex: none;
    max-width: none;
  }
  .filtro-tipo {
    display: flex;
    align-items: center;
    gap: 10px;
    width: 100%;
    height: 48px;
    padding: 0 14px;
    border: 1px solid var(--cor-linha);
    border-radius: 14px;
    background: var(--cor-painel);
    color: var(--cor-texto);
    font-family: inherit;
    text-align: left;
  }
  .filtro-nome {
    flex: 1;
    min-width: 0;
    font-size: 15px;
    font-weight: 600;
  }
  .filtro-qtd {
    font-size: 13px;
    color: var(--cor-texto-apagado);
  }
  .filtro-seta {
    flex: none;
    color: var(--cor-texto-apagado);
  }
  /* lista em cartões */
  .cartoes {
    display: grid;
    gap: 8px;
  }
  .cartao-item {
    display: flex;
    gap: 12px;
    padding: 10px;
    border: 1px solid var(--cor-linha);
    border-radius: var(--raio-l);
    background: var(--cor-painel);
    color: var(--cor-texto);
    font-family: inherit;
    text-align: left;
  }
  .cartao-item:active {
    background: var(--cor-painel-2);
  }
  .cartao-item.baixo {
    border-color: color-mix(in srgb, var(--cor-perigo) 45%, var(--cor-linha));
  }
  .cartao-item .mini {
    flex: none;
    width: 64px;
    height: 64px;
    padding: 5px;
    border-radius: 12px;
    background: var(--cor-painel-2);
  }
  .corpo-item {
    flex: 1;
    min-width: 0;
    display: grid;
    gap: 5px;
  }
  .linha1 {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    gap: 8px;
  }
  .linha1 strong {
    min-width: 0;
    font-size: 15px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .saldo-cel {
    flex: none;
    font-size: 14px;
    font-weight: 700;
  }
  .saldo-cel.baixo {
    color: var(--cor-perigo);
  }
  .linha2 {
    display: flex;
    align-items: center;
    gap: 8px;
    min-width: 0;
  }
  .linha2 small {
    font-size: 12px;
    color: var(--cor-texto-apagado);
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .cartao-item .trilha {
    width: 100%;
  }
  .linha3 {
    display: flex;
    flex-wrap: wrap;
    gap: 2px 12px;
    font-size: 12px;
    color: var(--cor-texto-apagado);
  }
  .linha3 b {
    color: var(--cor-texto);
    font-weight: 600;
  }

  /* detalhe em tela cheia, com as ações presas embaixo */
  .detalhe.tela-cheia {
    position: fixed;
    inset: 0;
    z-index: 75;
    max-width: none;
    min-width: 0;
    height: auto;
    gap: 16px;
    padding: 0 16px calc(16px + env(safe-area-inset-bottom));
    border: 0;
    background: var(--cor-fundo);
    overflow-y: auto;
    animation: entrar 180ms ease-out;
  }
  @keyframes entrar {
    from {
      transform: translateX(24px);
      opacity: 0;
    }
  }
  .cab-detalhe {
    position: sticky;
    top: 0;
    z-index: 2;
    display: flex;
    align-items: center;
    gap: 12px;
    margin: 0 -16px;
    padding: calc(12px + env(safe-area-inset-top)) 16px 12px;
    background: var(--cor-fundo);
    border-bottom: 1px solid var(--cor-linha);
    font-size: 17px;
    font-weight: 700;
  }
  .voltar {
    flex: none;
    width: 44px;
    height: 44px;
    display: grid;
    place-items: center;
    border: 0;
    border-radius: 14px;
    background: var(--cor-painel-2);
    color: var(--cor-texto);
  }
  .tela-cheia .foto-grande {
    height: 180px;
  }
  .tela-cheia .acoes-detalhe {
    position: sticky;
    bottom: calc(-16px - env(safe-area-inset-bottom));
    z-index: 2;
    order: 10;
    margin: 0 -16px;
    padding: 12px 16px calc(16px + env(safe-area-inset-bottom));
    background: var(--cor-fundo);
    border-top: 1px solid var(--cor-linha);
  }
  .tela-cheia .acoes-detalhe .bt {
    height: 50px;
    border-radius: 14px;
  }
}
</style>
