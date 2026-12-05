<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import FolhaAcoes, { type AcaoFolha } from '@/components/comum/FolhaAcoes.vue'
import FolhaEscolha from '@/components/comum/FolhaEscolha.vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import CatalogoProdutos from '@/components/pdv/CatalogoProdutos.vue'
import DialogPagamento from '@/components/pdv/DialogPagamento.vue'
import PedidoCelular from '@/components/pdv/PedidoCelular.vue'
import VendaConcluida from '@/components/pdv/VendaConcluida.vue'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { useTutorial } from '@/composables/useTutorial'
import { contasApi, type ContaDetalhe, type ContaResumo } from '@/services/contas/contas'
import { estoqueApi, type TipoPerda } from '@/services/estoque/estoque'
import { chaveBase, chaveItem, paraPedido, partesNome, quantidadesPorItem, ultimaLinha, vendasApi, type Catalogo, type ItemCatalogo, type PagamentoEntrada, type VendaDetalhe } from '@/services/vendas/vendas'
import { useAvisoStore } from '@/stores/aviso'
import { useCaixaStore } from '@/stores/caixa'
import { useDialogoStore } from '@/stores/dialogo'
import { hora, mascaraCpf, mascaraTelefone, moeda, telefoneTexto, tempoDesde } from '@/utils/formatacao'
import { prenderVoltar } from '@/utils/voltar'
import TutorialContas from './TutorialContas.vue'

/**
 * Contas (comandas) — visual novo.
 * Lista: cartões das contas abertas, busca, ordenação e total em aberto.
 * Conta aberta, no computador: catálogo à esquerda e painel da conta à direita (novo pedido, extrato e fechar).
 * No celular: extrato em tela com "Adicionar itens" / "Fechar conta" no rodapé; o catálogo abre por cima
 * com a barra do carrinho, e o novo pedido é lançado na conta pela folha do pedido (como no Caixa).
 */
const { pode } = usePermissao()
const aviso = useAvisoStore()
const caixa = useCaixaStore()
const dialogo = useDialogoStore()
const celular = useCelular()

type Ordem = 'recentes' | 'nome' | 'valor'
const ORDENS: { id: Ordem; nome: string }[] = [
  { id: 'recentes', nome: 'Mais recentes' },
  { id: 'nome', nome: 'Nome' },
  { id: 'valor', nome: 'Maior valor' },
]

const contas = ref<ContaResumo[]>([])
const carregou = ref(false)
const conta = ref<ContaDetalhe | null>(null)
const catalogo = ref<Catalogo | null>(null)
const busca = ref('')
const buscaAberta = ref(false)
const campoBusca = ref<HTMLInputElement | null>(null)
const buscaProduto = ref('')
const ordem = ref<Ordem>('recentes')
const pendentes = ref<Map<string, { item: ItemCatalogo; quantidade: number }>>(new Map())
const enviando = ref(false)
const pagamento = ref(false)
const pagamentoComDesconto = ref(false)
const agora = ref(Date.now())

const formConta = ref<{ id?: string; clienteNome: string; telefone: string; cpf: string; version?: number } | null>(null)
const errosConta = ref<Record<string, string>>({})
const perda = ref<{ tipos: TipoPerda[]; tipoId: string } | null>(null)

// celular
const folhaOrdem = ref(false)
const opcoesDe = ref<ContaResumo | null>(null)
const opcoesDetalhe = ref(false)
const catalogoAberto = ref(false)
const pedidoAberto = ref(false)
const contaFechada = ref<VendaDetalhe | null>(null)
let timer: number | undefined

const totalAberto = computed(() => contas.value.reduce((s, c) => s + c.total, 0))
const lista = computed(() => {
  const t = busca.value.trim().toLowerCase()
  const filtradas = contas.value.filter((c) => !t || c.clienteNome.toLowerCase().includes(t) || String(c.numero) === t.replace('#', ''))
  if (ordem.value === 'nome') return [...filtradas].sort((a, b) => a.clienteNome.localeCompare(b.clienteNome))
  if (ordem.value === 'valor') return [...filtradas].sort((a, b) => b.total - a.total)
  return filtradas
})
const quantidades = computed(() => quantidadesPorItem(pendentes.value))
const itensPendentes = computed(() => [...pendentes.value].map(([k, v]) => ({ chave: k, nome: v.item.nome, fotoKey: v.item.fotoKey, preco: v.item.precoVenda, quantidade: v.quantidade })))
const qtdPendente = computed(() => itensPendentes.value.reduce((s, i) => s + i.quantidade, 0))
const totalPendente = computed(() => Math.round(itensPendentes.value.reduce((s, i) => s + i.preco * i.quantidade, 0) * 100) / 100)
const qtdNaConta = computed(() => (conta.value?.itens ?? []).reduce((s, i) => s + i.quantidade, 0))
const opcoesOrdem = computed(() => ORDENS.map((o) => ({ id: o.id, rotulo: o.nome })))
const maisAntiga = computed(() => contas.value.reduce<ContaResumo | null>((a, c) => (!a || c.abertaEm < a.abertaEm ? c : a), null))
const tiposPerdaVisiveis = computed(() => {
  const t = perda.value?.tipos ?? []
  const livres = t.filter((x) => !x.codigoSistema)
  return livres.length ? livres : t
})

/** Máscara no campo: mantém o texto formatado e deixa o backspace apagar um dígito mesmo sobre "(", ")" e "-". */
function mascarar(e: Event, campo: 'telefone' | 'cpf') {
  const el = e.target as HTMLInputElement
  const f = formConta.value!
  const antes = f[campo].replace(/\D/g, '')
  let digitos = el.value.replace(/\D/g, '')
  if ((e as InputEvent).inputType === 'deleteContentBackward' && digitos === antes) digitos = digitos.slice(0, -1)
  const novo = campo === 'telefone' ? mascaraTelefone(digitos) : mascaraCpf(digitos)
  f[campo] = novo
  el.value = novo
}

function iniciais(nome: string) {
  const partes = nome.trim().split(/\s+/).filter((p) => /[\p{L}\d]/u.test(p))
  return ((partes[0]?.[0] ?? '?') + (partes.length > 1 ? partes[partes.length - 1][0] : '')).toUpperCase()
}

// ---------- carga ----------
async function carregarContas() {
  try {
    contas.value = await contasApi.abertas()
    agora.value = Date.now()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregou.value = true
  }
}

let soltarConta: ((o?: { navegando?: boolean }) => void) | null = null
async function abrirConta(id: string) {
  try {
    conta.value = await contasApi.detalhe(id)
    pendentes.value = new Map()
    buscaProduto.value = ''
    catalogo.value ??= await vendasApi.catalogo()
    // no celular o "voltar" do aparelho volta para a lista de contas
    if (celular.value && !soltarConta)
      soltarConta = prenderVoltar(() => {
        soltarConta = null
        sairDaConta()
      })
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}

function sairDaConta() {
  conta.value = null
  pendentes.value = new Map()
  catalogoAberto.value = false
  pedidoAberto.value = false
  void carregarContas()
}

async function voltar() {
  if (pendentes.value.size && !(await dialogo.confirmar('Pedido não lançado', `Os ${qtdPendente.value} itens do novo pedido ainda não foram lançados na conta. Sair e descartar?`))) return
  soltarConta?.()
  soltarConta = null
  sairDaConta()
}
onBeforeUnmount(() => soltarConta?.({ navegando: true }))

// ---------- novo pedido ----------
function adicionarPendente(i: ItemCatalogo) {
  if (!pode('CONTAS_CRIAR')) return
  const atual = pendentes.value.get(chaveItem(i))
  pendentes.value.set(chaveItem(i), { item: i, quantidade: (atual?.quantidade ?? 0) + 1 })
  pendentes.value = new Map(pendentes.value)
}

function limparPendentes() {
  pendentes.value = new Map()
  pedidoAberto.value = false
}

function alterarPendente(chave: string, delta: number) {
  const atual = pendentes.value.get(chave)
  if (!atual) return
  if (atual.quantidade + delta <= 0) pendentes.value.delete(chave)
  else atual.quantidade += delta
  pendentes.value = new Map(pendentes.value)
  if (!pendentes.value.size) pedidoAberto.value = false
}

async function executar<T>(acao: () => Promise<T>, sucesso?: string): Promise<T | null> {
  enviando.value = true
  try {
    const r = await acao()
    if (sucesso) aviso.sucesso(sucesso)
    return r
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
    return null
  } finally {
    enviando.value = false
  }
}

async function lancarPedido() {
  if (!conta.value || !pendentes.value.size) return
  const itens = [...pendentes.value.values()].map((p) => paraPedido(p.item, p.quantidade))
  const n = qtdPendente.value
  const r = await executar(() => contasApi.lancar(conta.value!.id, itens), `${n} ${n === 1 ? 'item lançado' : 'itens lançados'} na conta`)
  if (r) {
    conta.value = r
    pendentes.value = new Map()
    pedidoAberto.value = false
    catalogoAberto.value = false
    catalogo.value = await vendasApi.catalogo().catch(() => catalogo.value)
  }
}

// ---------- itens da conta ----------
async function alterar(itemId: string, delta: number) {
  const r = await executar(() => contasApi.alterar(conta.value!.id, itemId, delta))
  if (r) conta.value = r
}

async function remover(itemId: string, nome: string) {
  if (!(await dialogo.confirmar('Remover item', `Remover ${nome} da conta? O estoque é devolvido.`))) return
  const r = await executar(() => contasApi.remover(conta.value!.id, itemId), 'Item removido (estoque devolvido)')
  if (r) conta.value = r
}

// ---------- fechar ----------
async function iniciarFechamento(comDesconto = false) {
  if (!conta.value?.itens.length) return
  pagamentoComDesconto.value = comDesconto
  if (pendentes.value.size && !(await dialogo.confirmar('Pedido não lançado', `Há ${qtdPendente.value} itens no novo pedido que ainda não estão na conta. Fechar a conta sem eles?`))) return
  pagamento.value = true
}

async function fechar(dados: { desconto: number; pagamentos: PagamentoEntrada[] }) {
  const r = await executar(() => contasApi.fechar(conta.value!.id, dados.desconto, dados.pagamentos))
  if (!r) return
  pagamento.value = false
  void caixa.recarregar()
  if (celular.value) {
    // no celular, a confirmação com o troco em destaque (a mesma do Caixa)
    contaFechada.value = await vendasApi.detalhe(r.vendaId).catch(() => null)
    if (contaFechada.value) {
      soltarConta?.()
      soltarConta = null
      conta.value = null
      pendentes.value = new Map()
      return
    }
  }
  aviso.sucesso(`Conta fechada — venda ${r.numeroVenda}, ${moeda(r.total)}${r.troco > 0 ? ` · troco ${moeda(r.troco)}` : ''}`)
  pendentes.value = new Map()
  await voltar()
}

function depoisDaContaFechada() {
  contaFechada.value = null
  void carregarContas()
}

async function iniciarPerda() {
  const tipos = await estoqueApi.tiposPerda().catch(() => [])
  perda.value = { tipos, tipoId: tipos.find((t) => !t.codigoSistema)?.id ?? tipos[0]?.id ?? '' }
}

async function confirmarPerda() {
  const r = await executar(() => contasApi.perda(conta.value!.id, perda.value!.tipoId), 'Conta fechada como perda')
  if (r) {
    perda.value = null
    pendentes.value = new Map()
    await voltar()
  }
}

// ---------- conta: abrir / editar / excluir ----------
function editarConta(c?: ContaResumo | ContaDetalhe) {
  errosConta.value = {}
  formConta.value = c ? { id: c.id, clienteNome: c.clienteNome, telefone: mascaraTelefone(c.telefone ?? ''), cpf: mascaraCpf(c.cpf ?? ''), version: c.version } : { clienteNome: '', telefone: '', cpf: '' }
}

async function salvarConta() {
  const f = formConta.value!
  enviando.value = true
  errosConta.value = {}
  try {
    if (f.id) {
      const r = await contasApi.atualizar(f.id, { clienteNome: f.clienteNome, telefone: f.telefone, cpf: f.cpf, version: f.version! })
      if (conta.value?.id === f.id) conta.value = r
      aviso.sucesso('Conta atualizada')
      formConta.value = null
    } else {
      const r = await contasApi.abrir(f.clienteNome, f.telefone, f.cpf)
      aviso.sucesso(`Conta ${r.numero} aberta`)
      formConta.value = null
      await abrirConta(r.id)
    }
    void carregarContas()
  } catch (e) {
    errosConta.value = camposDoErro(e)
    if (!Object.keys(errosConta.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    enviando.value = false
  }
}

async function excluirConta(c: ContaResumo) {
  if (!(await dialogo.confirmar('Excluir conta', `Excluir a conta de ${c.clienteNome} (#${c.numero})? Ela está vazia.`))) return
  const r = await executar(() => contasApi.excluir(c.id), 'Conta excluída')
  if (r !== null) void carregarContas()
}

// ---------- menus do celular ----------
const acoesDaConta = computed<AcaoFolha[]>(() => {
  const c = opcoesDe.value
  if (!c) return []
  return [
    ...(pode('CONTAS_EDITAR') ? [{ id: 'editar', rotulo: 'Editar dados', descricao: 'Nome, telefone e CPF', icone: 'editar' as const }] : []),
    ...(pode('CONTAS_EXCLUIR') ? [{ id: 'excluir', rotulo: 'Excluir conta', descricao: c.itens ? 'Só contas sem itens podem ser excluídas' : 'A conta está vazia', icone: 'excluir' as const, perigo: true, desativado: c.itens > 0 }] : []),
  ]
})
function escolherAcaoConta(id: string) {
  const c = opcoesDe.value!
  opcoesDe.value = null
  if (id === 'editar') editarConta(c)
  else if (id === 'excluir') void excluirConta(c)
}
const acoesDetalhe = computed<AcaoFolha[]>(() => [
  ...(pode('CONTAS_EDITAR') ? [{ id: 'editar', rotulo: 'Editar dados', descricao: 'Nome, telefone e CPF', icone: 'editar' as const }] : []),
  ...(pode('CONTAS_EXCLUIR') ? [{ id: 'perda', rotulo: 'Fechar como perda', descricao: 'Os itens vão para as perdas, sem venda', icone: 'perda' as const, perigo: true, desativado: !conta.value?.itens.length }] : []),
])
function escolherAcaoDetalhe(id: string) {
  opcoesDetalhe.value = false
  if (id === 'editar') editarConta(conta.value!)
  else if (id === 'perda') void iniciarPerda()
}
function escolherOrdem(id: string) {
  ordem.value = id as Ordem
  folhaOrdem.value = false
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

// catálogo do celular por cima da conta, com o "voltar" do aparelho
let soltarCatalogo: (() => void) | null = null
watch(catalogoAberto, (aberto) => {
  if (aberto) {
    soltarCatalogo = prenderVoltar(() => {
      soltarCatalogo = null
      catalogoAberto.value = false
    })
  } else {
    soltarCatalogo?.()
    soltarCatalogo = null
    buscaProduto.value = ''
  }
})

// tutorial ("?"): "Mostrar na tela" volta para a lista ou abre a primeira conta, conforme o que vai apontar
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial(async (d) => {
  if (d.aba === 'lista' && conta.value && !pendentes.value.size) await voltar()
  else if (d.aba === 'conta' && !conta.value) {
    const primeira = lista.value[0] ?? contas.value[0]
    if (primeira) await abrirConta(primeira.id)
  }
  await nextTick()
  await new Promise((r) => setTimeout(r, 250))
})

onMounted(() => {
  void carregarContas()
  timer = window.setInterval(() => (conta.value ? (agora.value = Date.now()) : carregarContas()), 20_000)
})
onBeforeUnmount(() => {
  window.clearInterval(timer)
  soltarCatalogo?.()
})
</script>

<template>
  <!-- ===================== LISTA DE CONTAS ===================== -->
  <section v-if="!conta" class="lista-tela numeros">
    <!-- topo: resumo numa linha · busca · nova conta; embaixo a ordem, centralizada -->
    <header class="topo topo-lista">
      <h1 :class="{ 'so-leitor': !celular }">Contas</h1>
      <div v-if="!celular" class="resumo-linha" data-tutorial="ct-resumo" role="group" aria-label="Resumo das contas">
        <span><b>{{ contas.length }}</b> {{ contas.length === 1 ? 'aberta' : 'abertas' }}</span>
        <i aria-hidden="true" />
        <span><b>{{ moeda(totalAberto) }}</b> em aberto</span>
        <template v-if="maisAntiga">
          <i aria-hidden="true" />
          <span>mais antiga <b>{{ tempoDesde(maisAntiga.abertaEm, agora) }}</b></span>
        </template>
      </div>
      <label v-if="!celular || buscaAberta" class="campo-busca busca" data-tutorial="ct-busca">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
        <input ref="campoBusca" v-model="busca" aria-label="Buscar conta" placeholder="Buscar por nome ou número" />
      </label>
      <template v-if="celular">
        <button type="button" class="bt redondo" data-tutorial="ct-busca" :class="{ ativo: buscaAberta }" :aria-label="buscaAberta ? 'Fechar busca' : 'Buscar conta'" :aria-pressed="buscaAberta" @click="alternarBusca">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
        </button>
        <button type="button" class="bt redondo" aria-label="Ordenar contas" aria-haspopup="dialog" @click="folhaOrdem = true">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M7 4v16M4 17l3 3 3-3M17 20V4M14 7l3-3 3 3" /></svg>
        </button>
      </template>
      <BotaoAjuda chave="contas" rotulo="Como usar as Contas" grande @abrir="abrirTutorial" />
      <button v-if="pode('CONTAS_CRIAR')" type="button" class="bt bt-primario nova" data-tutorial="ct-nova" :aria-label="celular ? 'Nova conta' : undefined" @click="editarConta()">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
        <span class="so-largo">Nova conta</span>
      </button>
    </header>

    <!-- celular: resumo em três números -->
    <div v-if="celular" class="resumo-cel" data-tutorial="ct-resumo">
      <div><small>Abertas</small><b>{{ contas.length }}</b></div>
      <div><small>Em aberto</small><b>{{ moeda(totalAberto) }}</b></div>
      <div><small>Mais antiga</small><b>{{ maisAntiga ? tempoDesde(maisAntiga.abertaEm, agora).replace(/^há /, '') : '—' }}</b></div>
    </div>

    <div v-else class="abas" role="tablist" aria-label="Ordenar contas">
      <span class="abas-icone" aria-hidden="true">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M7 4v16M4 17l3 3 3-3M17 20V4M14 7l3-3 3 3" /></svg>
      </span>
      <button v-for="o in ORDENS" :key="o.id" type="button" role="tab" class="aba" :class="{ ativa: ordem === o.id }" :aria-selected="ordem === o.id" @click="ordem = o.id">{{ o.nome }}</button>
    </div>

    <div v-if="carregou && !lista.length" class="vazio">
      <svg width="40" height="40" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" aria-hidden="true"><path d="M6 3h12v18l-3-2-3 2-3-2-3 2z" /><path d="M9 8h6M9 12h6" /></svg>
      <strong>{{ busca ? 'Nenhuma conta encontrada' : 'Nenhuma conta aberta' }}</strong>
      <span>{{ busca ? 'Confira o nome ou o número.' : 'Abra uma conta para lançar o consumo de uma mesa ou cliente.' }}</span>
      <button v-if="!busca && pode('CONTAS_CRIAR')" type="button" class="bt bt-primario" @click="editarConta()">Abrir conta</button>
    </div>

    <div class="grade-contas" data-tutorial="ct-lista">
      <article v-for="c in lista" :key="c.id" class="cartao-conta" :class="{ vazia: !c.itens }">
        <button type="button" class="abrir" :aria-label="`Abrir a conta de ${c.clienteNome}`" @click="abrirConta(c.id)" />
        <div class="cab-cartao">
          <span class="avatar" aria-hidden="true">{{ iniciais(c.clienteNome) }}</span>
          <span class="quem">
            <strong>{{ c.clienteNome }}</strong>
            <small>#{{ c.numero }}<template v-if="c.telefone"> · {{ telefoneTexto(c.telefone) }}</template></small>
          </span>
          <template v-if="celular">
            <button v-if="pode('CONTAS_EDITAR') || pode('CONTAS_EXCLUIR')" type="button" class="icone-acao" :aria-label="`Opções da conta de ${c.clienteNome}`" @click="opcoesDe = c">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="1.8" /><circle cx="12" cy="12" r="1.8" /><circle cx="19" cy="12" r="1.8" /></svg>
            </button>
          </template>
          <span v-else class="acoes-cartao">
            <button v-if="pode('CONTAS_EDITAR')" type="button" class="icone-acao" :aria-label="`Editar a conta de ${c.clienteNome}`" title="Editar" @click="editarConta(c)">
              <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" aria-hidden="true"><path d="M4 20h4L19 9l-4-4L4 16z" /><path d="M13.5 6.5l4 4" /></svg>
            </button>
            <button v-if="pode('CONTAS_EXCLUIR') && !c.itens" type="button" class="icone-acao perigo" :aria-label="`Excluir a conta de ${c.clienteNome}`" title="Excluir conta vazia" @click="excluirConta(c)">
              <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
            </button>
          </span>
        </div>
        <div class="valor-cartao">
          <strong>{{ moeda(c.total) }}</strong>
          <span>{{ c.itens ? `${c.itens} ${c.itens === 1 ? 'item' : 'itens'}` : 'sem itens' }}</span>
        </div>
        <div class="rodape-cartao">
          <span><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></svg>aberta {{ tempoDesde(c.abertaEm, agora) }}</span>
          <span>{{ c.abertaPor }}</span>
        </div>
      </article>
    </div>

    <FolhaEscolha v-if="folhaOrdem" titulo="Ordenar contas" :opcoes="opcoesOrdem" :selecionada="ordem" @fechar="folhaOrdem = false" @escolher="escolherOrdem" />
    <FolhaAcoes v-if="opcoesDe" :titulo="opcoesDe.clienteNome" :subtitulo="`Conta #${opcoesDe.numero}`" :acoes="acoesDaConta" @fechar="opcoesDe = null" @escolher="escolherAcaoConta" />
  </section>

  <!-- ===================== CONTA ABERTA: CELULAR ===================== -->
  <section v-else-if="celular" class="conta-celular numeros">
    <header class="cab-conta">
      <button type="button" class="voltar" aria-label="Voltar às contas" @click="voltar">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
      </button>
      <div class="titulos">
        <h1>{{ conta.clienteNome }}</h1>
        <span>#{{ conta.numero }} · aberta {{ tempoDesde(conta.abertaEm, agora) }}</span>
      </div>
      <BotaoAjuda chave="contas" rotulo="Como usar as Contas" grande @abrir="abrirTutorial" />
      <button v-if="acoesDetalhe.length" type="button" class="bt redondo" data-tutorial="ct-perda" aria-label="Opções da conta" aria-haspopup="menu" @click="opcoesDetalhe = true">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="1.8" /><circle cx="12" cy="12" r="1.8" /><circle cx="19" cy="12" r="1.8" /></svg>
      </button>
    </header>

    <div class="resumo-conta">
      <span>Total da conta</span>
      <strong>{{ moeda(conta.total) }}</strong>
      <small>{{ qtdNaConta }} {{ qtdNaConta === 1 ? 'item' : 'itens' }}<template v-if="conta.telefone"> · {{ telefoneTexto(conta.telefone) }}</template></small>
      <button v-if="pode('VENDAS_DESCONTO') && pode('CONTAS_FECHAR') && conta.itens.length" type="button" class="link forte desconto-cel" @click="iniciarFechamento(true)">Fechar com desconto</button>
    </div>

    <button v-if="pendentes.size" type="button" class="aviso-pendente" @click="pedidoAberto = true">
      <span><b>{{ qtdPendente }}</b> {{ qtdPendente === 1 ? 'item' : 'itens' }} ainda não lançados · {{ moeda(totalPendente) }}</span>
      <strong>Ver pedido</strong>
    </button>

    <div class="extrato" data-tutorial="ct-na-conta">
      <p class="rotulo">Consumo</p>
      <div v-if="!conta.itens.length" class="vazio pequeno">
        <span>Nenhum item na conta ainda.</span>
      </div>
      <div v-for="i in conta.itens" :key="i.id" class="item-conta">
        <span class="mini"><FotoItem :chave="i.fotoKey" :alt="i.nome" /></span>
        <span class="info">
          <strong>{{ partesNome(i.nome).base }}</strong><small v-if="partesNome(i.nome).extras" class="extras">{{ partesNome(i.nome).extras }}</small>
          <small>{{ moeda(i.precoUnitario) }} · {{ hora(i.lancadoEm) }} · {{ i.lancadoPor }}</small>
          <b>{{ moeda(i.subtotal) }}</b>
        </span>
        <span v-if="pode('CONTAS_EDITAR')" class="passo">
          <button type="button" :disabled="enviando" :aria-label="i.quantidade === 1 ? `Remover ${i.nome}` : `Diminuir ${i.nome}`" @click="i.quantidade === 1 ? remover(i.id, i.nome) : alterar(i.id, -1)">
            <svg v-if="i.quantidade === 1" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
            <template v-else>−</template>
          </button>
          <b>{{ i.quantidade }}</b>
          <button type="button" :disabled="enviando" :aria-label="`Aumentar ${i.nome}`" @click="alterar(i.id, 1)">+</button>
        </span>
        <span v-else class="qtd-fixa">× {{ i.quantidade }}</span>
      </div>
    </div>

    <footer class="barra-conta">
      <button v-if="pode('CONTAS_CRIAR')" type="button" class="bt adicionar" data-tutorial="ct-lancar" @click="catalogoAberto = true">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
        Adicionar itens
      </button>
      <button v-if="pode('CONTAS_FECHAR')" type="button" class="bt bt-primario fechar-conta" data-tutorial="ct-fechar" :disabled="!conta.itens.length" @click="iniciarFechamento()">Fechar conta</button>
    </footer>

    <!-- catálogo por cima da conta -->
    <Teleport to="body">
      <section v-if="catalogoAberto" class="tela-catalogo numeros" role="dialog" aria-modal="true" :aria-label="`Adicionar itens à conta de ${conta.clienteNome}`">
        <header class="cab-conta">
          <button type="button" class="voltar" aria-label="Voltar à conta" @click="catalogoAberto = false">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
          </button>
          <div class="titulos">
            <h1>Adicionar itens</h1>
            <span>Conta de {{ conta.clienteNome }} · #{{ conta.numero }}</span>
          </div>
        </header>
        <div class="corpo-catalogo">
          <label class="campo-busca">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
            <input v-model="buscaProduto" aria-label="Buscar produto" placeholder="Buscar produto" />
          </label>
          <CatalogoProdutos :catalogo="catalogo" :busca="buscaProduto" :quantidades="quantidades" :pode-adicionar="pode('CONTAS_CRIAR')" @adicionar="adicionarPendente" @diminuir="(i) => alterarPendente(ultimaLinha(pendentes, chaveBase(i)) ?? chaveItem(i), -1)" />
        </div>
        <Transition name="sobe">
          <button v-if="pendentes.size && !pedidoAberto" type="button" class="barra-carrinho" @click="pedidoAberto = true">
            <span class="icone-carrinho">
              <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 4h2l2.4 11.2a2 2 0 0 0 2 1.6h7.7a2 2 0 0 0 2-1.5L21 8H6" /><circle cx="10" cy="20" r="1.4" /><circle cx="17" cy="20" r="1.4" /></svg>
              <b>{{ qtdPendente }}</b>
            </span>
            <span class="ver">Ver pedido</span>
            <strong>{{ moeda(totalPendente) }}</strong>
          </button>
        </Transition>
      </section>
    </Teleport>

    <PedidoCelular
      v-if="pedidoAberto"
      titulo="Novo pedido"
      rotulo-acao="Lançar na conta"
      :itens="itensPendentes"
      :total="totalPendente"
      :pode-desconto="false"
      :pode-pagar="pode('CONTAS_CRIAR')"
      :enviando="enviando"
      @fechar="pedidoAberto = false"
      @alterar="alterarPendente"
      @limpar="limparPendentes"
      @pagar="lancarPedido"
    />
    <FolhaAcoes v-if="opcoesDetalhe" :titulo="conta.clienteNome" :subtitulo="`Conta #${conta.numero}`" :acoes="acoesDetalhe" @fechar="opcoesDetalhe = false" @escolher="escolherAcaoDetalhe" />
  </section>

  <!-- ===================== CONTA ABERTA: COMPUTADOR ===================== -->
  <section v-else class="conta-tela numeros">
    <section class="catalogo">
      <header class="topo">
        <button type="button" class="bt redondo" aria-label="Voltar às contas" title="Voltar às contas" @click="voltar">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
        </button>
        <h1 class="so-leitor">{{ conta.clienteNome }} — conta #{{ conta.numero }}</h1>
        <div class="resumo-linha conta-linha" role="group" aria-label="Dados da conta">
          <span class="nome-conta"><b>{{ conta.clienteNome }}</b> #{{ conta.numero }}</span>
          <i aria-hidden="true" />
          <span>aberta <b>{{ tempoDesde(conta.abertaEm, agora) }}</b></span>
          <i aria-hidden="true" />
          <span>por <b>{{ conta.abertaPor }}</b></span>
        </div>
        <label v-if="pode('CONTAS_CRIAR')" class="campo-busca busca">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
          <input v-model="buscaProduto" aria-label="Buscar produto" placeholder="Buscar produto" />
        </label>
        <BotaoAjuda chave="contas" rotulo="Como usar as Contas" grande @abrir="abrirTutorial" />
      </header>
      <CatalogoProdutos v-if="pode('CONTAS_CRIAR')" :catalogo="catalogo" :busca="buscaProduto" :quantidades="quantidades" :pode-adicionar="true" @adicionar="adicionarPendente" @diminuir="(i) => alterarPendente(ultimaLinha(pendentes, chaveBase(i)) ?? chaveItem(i), -1)" />
      <p v-else class="status">Seu acesso não permite lançar itens nesta conta.</p>
    </section>

    <aside class="painel-conta" aria-label="Conta">
      <div class="cab-painel">
        <span class="avatar" aria-hidden="true">{{ iniciais(conta.clienteNome) }}</span>
        <span class="quem">
          <strong>{{ conta.clienteNome }}</strong>
          <small>Conta #{{ conta.numero }}</small>
        </span>
        <button v-if="pode('CONTAS_EDITAR')" type="button" class="icone-acao" aria-label="Editar dados da conta" title="Editar dados" @click="editarConta(conta)">
          <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" aria-hidden="true"><path d="M4 20h4L19 9l-4-4L4 16z" /><path d="M13.5 6.5l4 4" /></svg>
        </button>
      </div>

      <div class="rolagem">
        <!-- pedido novo, ainda não lançado -->
        <section v-if="pendentes.size" class="bloco novo-pedido" data-tutorial="ct-lancar">
          <div class="cab-bloco">
            <h2>Novo pedido</h2>
            <span>{{ qtdPendente }} {{ qtdPendente === 1 ? 'item' : 'itens' }}</span>
            <button type="button" class="link" @click="pendentes = new Map()">Limpar</button>
          </div>
          <div v-for="i in itensPendentes" :key="i.chave" class="item-conta">
            <span class="mini"><FotoItem :chave="i.fotoKey" /></span>
            <span class="info"><strong>{{ partesNome(i.nome).base }}</strong><small v-if="partesNome(i.nome).extras" class="extras">{{ partesNome(i.nome).extras }}</small><small>{{ moeda(i.preco) }} cada</small></span>
            <span class="passo">
              <button type="button" :aria-label="`Diminuir ${i.nome}`" @click="alterarPendente(i.chave, -1)">−</button>
              <b>{{ i.quantidade }}</b>
              <button type="button" :aria-label="`Aumentar ${i.nome}`" @click="alterarPendente(i.chave, 1)">+</button>
            </span>
            <span class="sub">{{ moeda(i.preco * i.quantidade) }}</span>
          </div>
          <button type="button" class="bt bt-primario lancar" :disabled="enviando" @click="lancarPedido">Lançar na conta · {{ moeda(totalPendente) }}</button>
        </section>
        <div v-else-if="pode('CONTAS_CRIAR')" class="dica-catalogo" data-tutorial="ct-lancar">Toque nos produtos ao lado para montar um pedido e lançar na conta.</div>

        <!-- o que já está na conta -->
        <section class="bloco" data-tutorial="ct-na-conta">
          <div class="cab-bloco">
            <h2>Na conta</h2>
            <span>{{ qtdNaConta }} {{ qtdNaConta === 1 ? 'item' : 'itens' }}</span>
          </div>
          <p v-if="!conta.itens.length" class="status">Nenhum item lançado ainda.</p>
          <div v-for="i in conta.itens" :key="i.id" class="item-conta">
            <span class="mini"><FotoItem :chave="i.fotoKey" /></span>
            <span class="info">
              <strong>{{ partesNome(i.nome).base }}</strong><small v-if="partesNome(i.nome).extras" class="extras">{{ partesNome(i.nome).extras }}</small>
              <small>{{ moeda(i.precoUnitario) }} · {{ hora(i.lancadoEm) }} · {{ i.lancadoPor }}</small>
            </span>
            <span v-if="pode('CONTAS_EDITAR')" class="passo">
              <button type="button" :disabled="enviando || i.quantidade <= 1" :aria-label="`Diminuir ${i.nome}`" @click="alterar(i.id, -1)">−</button>
              <b>{{ i.quantidade }}</b>
              <button type="button" :disabled="enviando" :aria-label="`Aumentar ${i.nome}`" @click="alterar(i.id, 1)">+</button>
            </span>
            <span v-else class="qtd-fixa">× {{ i.quantidade }}</span>
            <span class="sub">{{ moeda(i.subtotal) }}</span>
            <button v-if="pode('CONTAS_EDITAR')" type="button" class="icone-acao perigo" :disabled="enviando" :aria-label="`Remover ${i.nome}`" title="Remover (devolve ao estoque)" @click="remover(i.id, i.nome)">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
            </button>
          </div>
        </section>
      </div>

      <div v-if="pode('VENDAS_DESCONTO') && pode('CONTAS_FECHAR')" class="linha-desconto-conta">
        <span>Desconto</span>
        <button type="button" class="link forte" :disabled="!conta.itens.length" @click="iniciarFechamento(true)">Adicionar</button>
      </div>
      <div class="totais">
        <span>Total da conta</span>
        <strong>{{ moeda(conta.total) }}</strong>
      </div>
      <button v-if="pode('CONTAS_FECHAR')" type="button" class="bt bt-primario cobrar" data-tutorial="ct-fechar" :disabled="!conta.itens.length" @click="iniciarFechamento()">Fechar conta</button>
      <button v-if="pode('CONTAS_EXCLUIR')" type="button" class="link perigo centro" data-tutorial="ct-perda" :disabled="!conta.itens.length" @click="iniciarPerda">Fechar como perda</button>
    </aside>
  </section>

  <!-- ===================== JANELAS ===================== -->
  <TutorialContas v-if="tutorialAberto" v-model:passo="passoTutorial" :tem-contas="!!conta || contas.length > 0" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
  <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
  <DialogPagamento
    v-if="pagamento && conta"
    :subtotal="conta.total"
    modo="DINHEIRO"
    :pode-desconto="pode('VENDAS_DESCONTO')"
    :abrir-desconto="pagamentoComDesconto"
    :enviando="enviando"
    :titulo="`Fechar conta — ${conta.clienteNome}`"
    :subtitulo="`Conta #${conta.numero} · escolha como o cliente vai pagar`"
    :itens="conta.itens.map((i) => ({ nome: i.nome, quantidade: i.quantidade, valor: i.precoUnitario }))"
    @fechar="pagamento = false"
    @confirmar="fechar"
  />

  <VendaConcluida v-if="contaFechada" :venda="contaFechada" titulo="Conta fechada" rotulo-nova="Voltar às contas" :mostrar-ultimas="false" @nova="depoisDaContaFechada" @ultimas="depoisDaContaFechada" />

  <ModalBase v-if="perda && conta" titulo="Fechar como perda" largura="520px" @fechar="perda = null">
    <div class="perda">
      <div class="conta-resumo">
        <span class="avatar" aria-hidden="true">{{ iniciais(conta.clienteNome) }}</span>
        <span class="quem">
          <strong>{{ conta.clienteNome }}</strong>
          <small>Conta #{{ conta.numero }} · {{ qtdNaConta }} {{ qtdNaConta === 1 ? 'item' : 'itens' }}</small>
        </span>
        <b class="valor-perda">{{ moeda(conta.total) }}</b>
      </div>
      <ul class="itens-perda">
        <li v-for="i in conta.itens" :key="i.id"><span>{{ i.quantidade }}×</span>{{ i.nome }}<b>{{ moeda(i.subtotal) }}</b></li>
      </ul>
      <section class="bloco-perda">
        <p class="rotulo">Motivo</p>
        <div class="motivos" role="radiogroup" aria-label="Motivo da perda">
          <button v-for="t in tiposPerdaVisiveis" :key="t.id" type="button" role="radio" class="motivo" :class="{ ativa: perda.tipoId === t.id }" :aria-checked="perda.tipoId === t.id" @click="perda.tipoId = t.id">
            <strong>{{ t.nome }}</strong>
            <small v-if="t.consumoProprio">Consumo da casa</small>
          </button>
        </div>
      </section>
      <p class="nota-perda">Não gera venda: os itens entram nas perdas pelo custo. O estoque já saiu quando foram lançados.</p>
    </div>
    <template #rodape>
      <button type="button" class="bt acao" @click="perda = null">Cancelar</button>
      <button type="button" class="bt bt-perigo acao" :disabled="!perda.tipoId || enviando" @click="confirmarPerda">Fechar como perda</button>
    </template>
  </ModalBase>

  <ModalBase v-if="formConta" :titulo="formConta.id ? 'Editar conta' : 'Nova conta'" largura="500px" @fechar="formConta = null">
    <form class="form-conta" @submit.prevent="salvarConta">
      <div class="conta-resumo">
        <span class="avatar" :class="{ vazio: !formConta.clienteNome.trim() }" aria-hidden="true">{{ formConta.clienteNome.trim() ? iniciais(formConta.clienteNome) : '?' }}</span>
        <span class="quem">
          <strong :class="{ apagado: !formConta.clienteNome.trim() }">{{ formConta.clienteNome.trim() || 'Nome da conta' }}</strong>
          <small v-if="formConta.id && conta?.id === formConta.id">Conta #{{ conta.numero }} · aberta {{ tempoDesde(conta.abertaEm, agora) }}</small>
          <small v-else-if="formConta.id">Alterando os dados da conta</small>
          <small v-else>Abre agora e já aparece na lista de contas</small>
        </span>
      </div>
      <label class="campo">
        <span class="campo-rotulo">Cliente ou mesa</span>
        <input v-model="formConta.clienteNome" class="entrada grande" maxlength="80" autofocus autocomplete="off" placeholder="Ex.: Mesa 4 ou João" :aria-invalid="!!errosConta.clienteNome" />
        <span class="campo-erro">{{ errosConta.clienteNome }}</span>
      </label>
      <div class="duas">
        <label class="campo">
          <span class="campo-rotulo">Telefone <i>(opcional)</i></span>
          <input :value="formConta.telefone" class="entrada" inputmode="tel" autocomplete="off" placeholder="(21) 99999-0000" @input="mascarar($event, 'telefone')" />
        </label>
        <label class="campo">
          <span class="campo-rotulo">CPF <i>(opcional)</i></span>
          <input :value="formConta.cpf" class="entrada" inputmode="numeric" autocomplete="off" placeholder="000.000.000-00" :aria-invalid="!!errosConta.cpf" @input="mascarar($event, 'cpf')" />
          <span class="campo-erro">{{ errosConta.cpf }}</span>
        </label>
      </div>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="formConta = null">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="enviando || !formConta.clienteNome.trim()" @click="salvarConta">{{ formConta.id ? 'Salvar' : 'Abrir conta' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped>
/* ---------- comuns ---------- */
.status {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.status b {
  color: var(--cor-texto);
}
h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.topo {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
}
.busca {
  flex: 1 1 220px;
  min-width: 160px;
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
/* resumo numa linha, do tamanho dos outros controles (igual ao Estoque) */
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
  flex: none;
  width: 1px;
  height: 18px;
  background: var(--cor-linha);
}
.conta-linha {
  flex: 0 1 auto;
  min-width: 0;
  overflow: hidden;
}
.nome-conta {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}
.nome-conta b {
  font-size: 15px;
}
/* ordem das contas: barra única centralizada, igual às categorias do Caixa */
.abas {
  align-self: center;
  max-width: 100%;
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  align-items: center;
  gap: 2px;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: calc(var(--raio-m) + 2px);
  background: var(--cor-painel);
}
.abas-icone {
  display: grid;
  place-items: center;
  width: 30px;
  height: 34px;
  color: var(--cor-texto-apagado);
}
.aba {
  height: 34px;
  padding: 0 14px;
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
.resumo-cel {
  display: none;
}
@media (min-width: 701px) and (max-width: 1100px) {
  .topo-lista {
    flex-wrap: wrap;
  }
  .topo-lista .resumo-linha {
    flex: 1 1 100%;
    justify-content: center;
  }
}
.redondo {
  flex: none;
  width: 42px;
  padding: 0;
}
.redondo.ativo {
  background: var(--cor-texto);
  color: var(--cor-fundo);
  border-color: var(--cor-texto);
}
.so-largo {
  display: inline;
}
.avatar {
  flex: none;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 14px;
  background: var(--cor-painel-2);
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.02em;
}
.quem {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.quem strong {
  font-size: 15px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.quem small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.icone-acao {
  position: relative;
  z-index: 2;
  flex: none;
  width: 34px;
  height: 34px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 10px;
  background: none;
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.icone-acao:hover:not(:disabled) {
  background: var(--cor-painel-2);
  color: var(--cor-texto);
}
.icone-acao.perigo:hover:not(:disabled) {
  color: var(--cor-perigo);
}
.icone-acao:disabled {
  opacity: 0.35;
  cursor: default;
}
.link {
  margin-left: auto;
  padding: 4px 0;
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
  font-family: inherit;
  font-size: 13px;
  cursor: pointer;
}
.link:hover:not(:disabled) {
  color: var(--cor-texto);
}
.link:disabled {
  opacity: 0.4;
  cursor: default;
}
.link.perigo:hover:not(:disabled) {
  color: var(--cor-perigo);
}
.link.centro {
  margin: 0 auto;
}
.mini {
  flex: none;
  display: block;
  width: 46px;
  height: 46px;
  padding: 4px;
  border-radius: 10px;
  background: var(--cor-painel-2);
}
.item-conta {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px;
  border-radius: 14px;
  background: var(--cor-painel);
}
.info {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.info strong {
  font-size: 14px;
  line-height: 1.25;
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
.passo {
  flex: none;
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 3px;
  border-radius: 10px;
  background: var(--cor-painel-2);
}
.passo button {
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto);
  font-size: 18px;
  cursor: pointer;
}
.passo button:hover:not(:disabled) {
  background: var(--cor-linha);
}
.passo button:disabled {
  opacity: 0.35;
  cursor: default;
}
.passo b {
  min-width: 20px;
  text-align: center;
  font-size: 14px;
}
.qtd-fixa {
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.sub {
  min-width: 70px;
  text-align: right;
  font-size: 14px;
  font-weight: 600;
}
.vazio {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 48px 20px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  color: var(--cor-texto-apagado);
  text-align: center;
}
.vazio strong {
  color: var(--cor-texto);
  font-size: 16px;
}
.vazio .bt {
  margin-top: 8px;
}
.vazio.pequeno {
  padding: 24px 16px;
}

/* ---------- lista ---------- */
.lista-tela {
  padding: 28px 32px;
  display: flex;
  flex-direction: column;
  gap: 22px;
}
.grade-contas {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 14px;
}
.cartao-conta {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  transition: border-color var(--transicao), transform var(--transicao);
}
.cartao-conta:hover {
  border-color: var(--cor-texto-apagado);
  transform: translateY(-1px);
}
.cartao-conta:has(.abrir:focus-visible) {
  outline: 2px solid var(--cor-texto);
  outline-offset: 2px;
}
.abrir {
  position: absolute;
  inset: 0;
  z-index: 1;
  border: 0;
  border-radius: inherit;
  background: none;
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
}
.abrir:focus {
  outline: none;
}
.cab-cartao {
  display: flex;
  align-items: center;
  gap: 12px;
}
.acoes-cartao {
  display: flex;
  gap: 2px;
  opacity: 0;
  transition: opacity var(--transicao);
}
.cartao-conta:hover .acoes-cartao,
.acoes-cartao:focus-within {
  opacity: 1;
}
.valor-cartao {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.valor-cartao strong {
  font-size: 26px;
  letter-spacing: -0.02em;
  color: var(--cor-preco);
}
.vazia .valor-cartao strong {
  color: var(--cor-texto-apagado);
}
.valor-cartao span {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.rodape-cartao {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  padding-top: 12px;
  border-top: 1px solid var(--cor-linha);
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.rodape-cartao span {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

/* ---------- conta aberta: computador ---------- */
.conta-tela {
  display: flex;
  flex-wrap: wrap;
  min-height: 100%;
}
.catalogo {
  flex: 999 1 560px;
  min-width: 0;
  padding: 28px 32px;
  display: flex;
  flex-direction: column;
  gap: 22px;
}
.numero {
  font-weight: 500;
  color: var(--cor-texto-apagado);
}
.painel-conta {
  flex: 1 1 400px;
  max-width: 440px;
  min-width: 340px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 24px;
  background: var(--cor-carrinho);
  border-left: 1px solid var(--cor-lateral-linha);
  height: 100vh;
  position: sticky;
  top: 0;
}
.cab-painel {
  display: flex;
  align-items: center;
  gap: 12px;
  padding-bottom: 14px;
  border-bottom: 1px solid var(--cor-linha);
}
.rolagem {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 18px;
  margin-right: -8px;
  padding-right: 8px;
}
.bloco {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.novo-pedido {
  padding: 12px;
  border: 1px solid color-mix(in srgb, var(--cor-destaque) 55%, var(--cor-linha));
  border-radius: var(--raio-l);
  background: color-mix(in srgb, var(--cor-destaque) 6%, var(--cor-carrinho));
}
.novo-pedido .item-conta {
  background: var(--cor-painel);
}
.cab-bloco {
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.cab-bloco h2 {
  margin: 0;
  font-size: 15px;
}
.cab-bloco span {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
/* item no painel: nome e subtotal em cima; detalhes, −/+ e remover embaixo (o nome não fica cortado) */
.painel-conta .item-conta {
  display: grid;
  grid-template-columns: 46px minmax(0, 1fr) auto auto;
  grid-template-areas:
    'mini nome nome sub'
    'mini meta passo remover';
  column-gap: 10px;
  row-gap: 6px;
  align-items: center;
}
.painel-conta .info {
  display: contents;
}
.painel-conta .info strong {
  grid-area: nome;
}
.painel-conta .info small {
  grid-area: meta;
}
.painel-conta .mini {
  grid-area: mini;
  align-self: start;
}
.painel-conta .passo,
.painel-conta .qtd-fixa {
  grid-area: passo;
}
.painel-conta .sub {
  grid-area: sub;
  min-width: 0;
}
.painel-conta .icone-acao {
  grid-area: remover;
  width: 30px;
  height: 30px;
}
.lancar {
  height: 46px;
  margin-top: 4px;
  border-radius: 12px;
  font-weight: 700;
}
.dica-catalogo {
  padding: 14px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  font-size: 13px;
  color: var(--cor-texto-apagado);
  text-align: center;
}
.linha-desconto-conta {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  padding-top: 12px;
  border-top: 1px solid var(--cor-linha);
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.linha-desconto-conta + .totais {
  padding-top: 0;
  border-top: 0;
}
.link.forte {
  margin: 0;
  color: var(--cor-texto);
  font-size: 14px;
  font-weight: 600;
}
.totais {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  padding-top: 14px;
  border-top: 1px solid var(--cor-linha);
}
.totais span {
  font-size: 15px;
  font-weight: 600;
}
.totais strong {
  font-size: 32px;
  letter-spacing: -0.02em;
}
.cobrar {
  height: 56px;
  border-radius: 14px;
  font-size: 16px;
  font-weight: 700;
}

/* ---------- janelas ---------- */
.perda,
.form-conta {
  display: grid;
  gap: 16px;
}
.conta-resumo {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px 10px 10px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.conta-resumo .avatar {
  width: 48px;
  height: 48px;
  font-size: 15px;
}
.conta-resumo .avatar.vazio,
.conta-resumo .apagado {
  color: var(--cor-texto-apagado);
}
.valor-perda {
  font-size: 18px;
  color: var(--cor-perigo);
}
.itens-perda {
  margin: 0;
  padding: 4px 0;
  max-height: 176px;
  overflow-y: auto;
  list-style: none;
  display: grid;
}
.itens-perda li {
  display: flex;
  align-items: baseline;
  gap: 8px;
  padding: 6px 4px;
  border-bottom: 1px solid var(--cor-linha);
  font-size: 14px;
}
.itens-perda li:last-child {
  border-bottom: 0;
}
.itens-perda span {
  min-width: 26px;
  color: var(--cor-texto-apagado);
}
.itens-perda b {
  margin-left: auto;
  font-weight: 600;
}
.bloco-perda {
  display: grid;
  gap: 8px;
}
.rotulo {
  margin: 0;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.motivos {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}
.motivo {
  display: grid;
  gap: 2px;
  min-height: 52px;
  padding: 10px 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.motivo strong {
  font-size: 14px;
}
.motivo small {
  font-size: 12px;
  opacity: 0.7;
}
.motivo.ativa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.nota-perda {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.entrada.grande {
  height: 50px;
  font-size: 17px;
  font-weight: 600;
}
.form-conta .campo {
  display: grid;
  align-content: start;
  gap: 6px;
}
.duas {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.campo-rotulo i {
  font-style: normal;
  font-weight: 400;
  text-transform: none;
}
.acao {
  min-width: 140px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}

@media (max-width: 1100px) {
  .painel-conta {
    max-width: none;
    height: auto;
    position: static;
    border-left: 0;
    border-top: 1px solid var(--cor-lateral-linha);
  }
}

/* ---------- celular ---------- */
@media (max-width: 700px) {
  .so-largo {
    display: none;
  }
  .lista-tela {
    padding: calc(14px + env(safe-area-inset-top)) 14px 100px;
    gap: 14px;
  }
  .topo {
    gap: 8px;
  }
  .topo-lista {
    flex-wrap: wrap;
  }
  .topo-lista h1 {
    flex: 1;
    min-width: 0;
  }
  .resumo-cel {
    display: grid;
    grid-template-columns: 1fr 1.4fr 1.1fr;
    border: 1px solid var(--cor-linha);
    border-radius: 14px;
    background: var(--cor-painel);
    overflow: hidden;
  }
  .resumo-cel > div {
    display: grid;
    gap: 2px;
    padding: 10px 12px;
    border-left: 1px solid var(--cor-linha);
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
  .motivos {
    grid-template-columns: minmax(0, 1fr);
  }
  h1 {
    font-size: 24px;
  }
  .redondo {
    width: 44px;
    height: 44px;
    border-radius: 14px;
  }
  .busca {
    order: 10;
    flex: 1 1 100%;
  }
  /* "Nova conta" vira o botão flutuante "+" */
  .nova {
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
  .nova svg {
    width: 24px;
    height: 24px;
  }
  .grade-contas {
    grid-template-columns: minmax(0, 1fr);
    gap: 10px;
  }
  .cartao-conta {
    gap: 12px;
    padding: 14px;
  }
  .cartao-conta:hover {
    transform: none;
  }
  .cartao-conta:active {
    background: var(--cor-painel-2);
  }
  .valor-cartao strong {
    font-size: 24px;
  }
  .rodape-cartao {
    padding-top: 10px;
  }

  /* conta aberta */
  .conta-celular {
    min-height: 100%;
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding: 0 14px calc(var(--altura-barra-celular) + 90px);
  }
  .cab-conta {
    position: sticky;
    top: 0;
    z-index: 5;
    display: flex;
    align-items: center;
    gap: 12px;
    margin: 0 -14px;
    padding: calc(12px + env(safe-area-inset-top)) 14px 12px;
    background: var(--cor-fundo);
    border-bottom: 1px solid var(--cor-linha);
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
  .titulos {
    flex: 1;
    min-width: 0;
    display: grid;
    gap: 2px;
  }
  .titulos h1 {
    font-size: 19px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .titulos span {
    font-size: 12px;
    color: var(--cor-texto-apagado);
  }
  .resumo-conta {
    display: grid;
    gap: 2px;
    padding: 16px 18px;
    border-radius: 18px;
    background: var(--cor-painel);
  }
  .resumo-conta span,
  .resumo-conta small {
    font-size: 13px;
    color: var(--cor-texto-apagado);
  }
  .resumo-conta strong {
    font-size: 32px;
    letter-spacing: -0.02em;
  }
  .desconto-cel {
    justify-self: start;
    margin-top: 6px;
  }
  .aviso-pendente {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 10px;
    padding: 12px 14px;
    border: 1px solid color-mix(in srgb, var(--cor-destaque) 55%, var(--cor-linha));
    border-radius: 14px;
    background: color-mix(in srgb, var(--cor-destaque) 8%, var(--cor-painel));
    color: var(--cor-texto);
    font-family: inherit;
    font-size: 13px;
    text-align: left;
  }
  .aviso-pendente strong {
    flex: none;
    color: var(--cor-destaque);
  }
  .extrato {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }
  .rotulo {
    margin: 0;
    font-size: 12px;
    font-weight: 600;
    letter-spacing: 0.02em;
    text-transform: uppercase;
    color: var(--cor-texto-apagado);
  }
  .item-conta {
    padding: 10px;
  }
  .item-conta .mini {
    width: 54px;
    height: 54px;
  }
  .info b {
    font-size: 15px;
  }
  .item-conta .passo button {
    width: 38px;
    height: 38px;
    font-size: 20px;
  }
  .barra-conta {
    position: fixed;
    left: 0;
    right: 0;
    bottom: calc(var(--altura-barra-celular) + env(safe-area-inset-bottom));
    z-index: 30;
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: minmax(0, 1fr);
    gap: 10px;
    padding: 12px 14px;
    background: var(--cor-fundo);
    border-top: 1px solid var(--cor-linha);
  }
  .barra-conta .bt {
    height: 52px;
    border-radius: 14px;
    font-size: 15px;
    font-weight: 600;
  }

  /* catálogo por cima da conta */
  .tela-catalogo {
    position: fixed;
    inset: 0;
    z-index: 78;
    display: flex;
    flex-direction: column;
    background: var(--cor-fundo);
    color: var(--cor-texto);
  }
  .tela-catalogo .cab-conta {
    position: static;
    margin: 0;
  }
  .corpo-catalogo {
    flex: 1;
    overflow-y: auto;
    display: flex;
    flex-direction: column;
    gap: 14px;
    padding: 14px 14px 110px;
  }
  .barra-carrinho {
    position: fixed;
    left: 12px;
    right: 12px;
    bottom: calc(14px + env(safe-area-inset-bottom));
    z-index: 30;
    display: flex;
    align-items: center;
    gap: 12px;
    height: 58px;
    padding: 0 18px 0 14px;
    border: 0;
    border-radius: 18px;
    background: var(--cor-destaque);
    color: var(--cor-destaque-texto);
    box-shadow: 0 12px 30px var(--cor-sombra);
    font-family: inherit;
    font-size: 16px;
    font-weight: 700;
  }
  .icone-carrinho {
    position: relative;
    display: flex;
  }
  .icone-carrinho b {
    position: absolute;
    top: -8px;
    right: -10px;
    min-width: 20px;
    height: 20px;
    padding: 0 5px;
    border-radius: 10px;
    background: var(--cor-destaque-texto);
    color: var(--cor-destaque);
    font-size: 12px;
    display: grid;
    place-items: center;
  }
  .ver {
    flex: 1;
    text-align: left;
    padding-left: 4px;
  }
  .barra-carrinho strong {
    font-size: 17px;
  }
  .sobe-enter-active,
  .sobe-leave-active {
    transition: transform 200ms ease, opacity 200ms ease;
  }
  .sobe-enter-from,
  .sobe-leave-to {
    transform: translateY(24px);
    opacity: 0;
  }

  .duas {
    grid-template-columns: minmax(0, 1fr);
  }
  .acao {
    min-width: 0;
  }
}
.extras {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-destaque);
  white-space: normal;
}
</style>
