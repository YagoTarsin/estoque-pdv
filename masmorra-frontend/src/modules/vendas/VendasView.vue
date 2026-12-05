<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import AcoesCaixa from '@/components/caixa/AcoesCaixa.vue'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import CatalogoProdutos from '@/components/pdv/CatalogoProdutos.vue'
import DialogPagamento from '@/components/pdv/DialogPagamento.vue'
import PedidoCelular from '@/components/pdv/PedidoCelular.vue'
import VendaConcluida from '@/components/pdv/VendaConcluida.vue'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { useTutorial } from '@/composables/useTutorial'
import { partesNome, trocoDaVenda, chaveBase, chaveItem, paraPedido, quantidadesPorItem, ultimaLinha, vendasApi, type Catalogo, type ItemCatalogo, type Metodo, type PagamentoEntrada, type VendaDetalhe } from '@/services/vendas/vendas'
import { useAvisoStore } from '@/stores/aviso'
import { useCaixaStore } from '@/stores/caixa'
import { moeda } from '@/utils/formatacao'
import TutorialCaixa from './TutorialCaixa.vue'
import UltimasVendas from './UltimasVendas.vue'

/**
 * Caixa (venda de balcão) — visual novo: catálogo à esquerda, pedido à direita e um botão de pagamento.
 * No celular (estilo iFood): catálogo em 2 colunas, barra flutuante do carrinho, pedido e pagamento em tela cheia
 * e uma tela de venda concluída com o troco em destaque.
 */
const { pode } = usePermissao()
const aviso = useAvisoStore()
const caixa = useCaixaStore()

const catalogo = ref<Catalogo | null>(null)
const erroCarga = ref('')
const busca = ref('')
const campoBusca = ref<HTMLInputElement | null>(null)
const pedido = ref<Map<string, { item: ItemCatalogo; quantidade: number }>>(new Map())
const pagamento = ref<Metodo | 'DIVIDIR' | null>(null)
const avisoSemCaixa = ref<Metodo | 'DIVIDIR' | null>(null)
/** O pagamento abre com o campo de desconto aberto ("Adicionar" do desconto no pedido). */
const comDesconto = ref(false)
const enviando = ref(false)
const mostrarUltimas = ref(false)
const celular = useCelular()
const buscaAberta = ref(false)
const pedidoAberto = ref(false)
const vendaConcluida = ref<VendaDetalhe | null>(null)

const chave = chaveItem
// tutorial ("?"): o passo fica guardado enquanto o "Mostrar na tela" aponta um elemento de verdade
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial()
const itensPedido = computed(() => [...pedido.value.entries()].map(([k, v]) => ({ chave: k, ...v })))
const quantidadeItens = computed(() => itensPedido.value.reduce((s, i) => s + i.quantidade, 0))
const total = computed(() => Math.round(itensPedido.value.reduce((s, i) => s + i.item.precoVenda * i.quantidade, 0) * 100) / 100)
const vazio = computed(() => pedido.value.size === 0)

const itensCelular = computed(() => itensPedido.value.map((i) => ({ chave: i.chave, nome: i.item.nome, fotoKey: i.item.fotoKey, preco: i.item.precoVenda, quantidade: i.quantidade })))

async function carregar() {
  try {
    catalogo.value = await vendasApi.catalogo()
    erroCarga.value = ''
  } catch (e) {
    erroCarga.value = mensagemDeErro(e)
  }
}

const quantidades = computed(() => quantidadesPorItem(pedido.value))

function adicionar(i: ItemCatalogo) {
  if (!i.disponivel || !pode('VENDAS_CRIAR')) return
  const atual = pedido.value.get(chave(i))
  pedido.value.set(chave(i), { item: i, quantidade: (atual?.quantidade ?? 0) + 1 })
  pedido.value = new Map(pedido.value)
}

function alterar(k: string, delta: number) {
  const atual = pedido.value.get(k)
  if (!atual) return
  if (atual.quantidade + delta <= 0) pedido.value.delete(k)
  else atual.quantidade += delta
  pedido.value = new Map(pedido.value)
}

function limpar() {
  pedido.value = new Map()
  pedidoAberto.value = false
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

function novaVenda() {
  vendaConcluida.value = null
}

function verUltimas() {
  vendaConcluida.value = null
  mostrarUltimas.value = true
}

function cobrar(modo: Metodo | 'DIVIDIR' = 'DINHEIRO', desconto = false) {
  if (vazio.value || !pode('VENDAS_CRIAR')) return
  comDesconto.value = desconto
  if (!caixa.atual) {
    avisoSemCaixa.value = modo
    return
  }
  pagamento.value = modo
}

async function confirmar(dados: { desconto: number; pagamentos: PagamentoEntrada[] }) {
  enviando.value = true
  try {
    const venda = await vendasApi.registrar(
      itensPedido.value.map((i) => paraPedido(i.item, i.quantidade)),
      dados.desconto,
      dados.pagamentos,
    )
    pagamento.value = null
    limpar()
    busca.value = ''
    buscaAberta.value = false
    // no celular a confirmação é uma tela própria, com o troco grande; no computador basta o aviso
    if (celular.value) vendaConcluida.value = venda
    else {
      const troco = trocoDaVenda(venda)
      aviso.sucesso(`Venda registrada — ${moeda(venda.total)}${troco > 0 ? ` · troco ${moeda(troco)}` : ''}`)
    }
    void carregar()
    void caixa.recarregar()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    enviando.value = false
  }
}

function tecla(e: KeyboardEvent) {
  if (tutorialAberto.value || destaque.value || pagamento.value || mostrarUltimas.value || avisoSemCaixa.value || pedidoAberto.value || vendaConcluida.value || document.querySelector('[role=dialog]')) return
  const atalhos: Record<string, Metodo> = { F5: 'DINHEIRO', F6: 'CARTAO', F7: 'PIX' }
  if (e.key === 'F2') {
    e.preventDefault()
    campoBusca.value?.focus()
  } else if (atalhos[e.key]) {
    e.preventDefault()
    cobrar(atalhos[e.key])
  } else if (e.key === 'Escape' && busca.value) {
    busca.value = ''
  }
}

onMounted(() => {
  void carregar()
  window.addEventListener('keydown', tecla)
})
onBeforeUnmount(() => window.removeEventListener('keydown', tecla))
</script>

<template>
  <div class="caixa-tela numeros">
    <section class="catalogo">
      <header class="topo">
        <!-- o título fica só para leitores de tela: a linha de status do caixa é o próprio botão do caixa -->
        <h1 class="so-leitor">Caixa</h1>
        <div class="titulo" data-tutorial="cx-status">
          <AcoesCaixa variante="status" />
        </div>
        <label class="campo-busca busca" :class="{ aberta: buscaAberta }" :data-tutorial="celular ? undefined : 'cx-busca'">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
          <input ref="campoBusca" v-model="busca" aria-label="Buscar produto" placeholder="Buscar produto" />
          <span class="tecla">F2</span>
        </label>
        <button type="button" class="bt redondo so-celular" :class="{ ativo: buscaAberta }" :aria-label="buscaAberta ? 'Fechar busca' : 'Buscar produto'" :aria-pressed="buscaAberta" @click="alternarBusca">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
        </button>
        <button type="button" class="bt redondo ultimas" data-tutorial="cx-ultimas" aria-label="Últimas vendas" title="Últimas vendas" @click="mostrarUltimas = true">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></svg>
        </button>
        <BotaoAjuda chave="caixa" rotulo="Como usar o Caixa" grande @abrir="abrirTutorial" />
      </header>

      <p v-if="erroCarga" class="erro">{{ erroCarga }} <button type="button" class="bt bt-pequeno" @click="carregar">Tentar de novo</button></p>

      <CatalogoProdutos data-tutorial="cx-catalogo" :catalogo="catalogo" :busca="busca" :quantidades="quantidades" :pode-adicionar="pode('VENDAS_CRIAR')" @adicionar="adicionar" @diminuir="(i) => alterar(ultimaLinha(pedido, chaveBase(i)) ?? chave(i), -1)" />
    </section>

    <aside class="pedido" aria-label="Pedido atual" :data-tutorial="celular ? undefined : 'cx-pedido'">
      <div class="cabeca">
        <h2>Pedido atual</h2>
        <span class="apagado">{{ quantidadeItens ? `${quantidadeItens} ${quantidadeItens === 1 ? 'item' : 'itens'}` : 'vazio' }}</span>
        <button v-if="!vazio" type="button" class="link" @click="limpar">Limpar</button>
      </div>

      <div class="itens">
        <div v-if="vazio" class="vazio">
          <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 4h2l2.4 11.2a2 2 0 0 0 2 1.6h7.7a2 2 0 0 0 2-1.5L21 8H6" /><circle cx="10" cy="20" r="1.4" /><circle cx="17" cy="20" r="1.4" /></svg>
          Toque nos produtos para montar o pedido
        </div>
        <div v-for="i in itensPedido" :key="i.chave" class="item">
          <span class="mini"><FotoItem :chave="i.item.fotoKey" /></span>
          <span class="info">
            <strong>{{ partesNome(i.item.nome).base }}</strong><small v-if="partesNome(i.item.nome).extras" class="extras">{{ partesNome(i.item.nome).extras }}</small>
            <span class="apagado">{{ moeda(i.item.precoVenda) }} cada</span>
          </span>
          <span class="passo">
            <button type="button" aria-label="Diminuir" @click="alterar(i.chave, -1)">−</button>
            <b>{{ i.quantidade }}</b>
            <button type="button" aria-label="Aumentar" @click="alterar(i.chave, 1)">+</button>
          </span>
          <span class="sub">{{ moeda(i.item.precoVenda * i.quantidade) }}</span>
        </div>
      </div>

      <div class="totais">
        <div class="linha apagado"><span>Subtotal</span><span>{{ moeda(total) }}</span></div>
        <div class="linha apagado">
          <span>Desconto</span>
          <button v-if="pode('VENDAS_DESCONTO')" type="button" class="link" :disabled="vazio" @click="cobrar('DINHEIRO', true)">Adicionar</button>
          <span v-else>—</span>
        </div>
        <div class="linha total"><span>Total</span><strong>{{ moeda(total) }}</strong></div>
      </div>

      <button type="button" class="bt bt-primario cobrar" data-tutorial="cx-cobrar" :disabled="vazio || !pode('VENDAS_CRIAR')" @click="cobrar()">Pagamento</button>
      <p class="atalhos">F5 dinheiro · F6 cartão · F7 Pix</p>
    </aside>

    <Transition name="sobe">
      <button v-if="celular && !vazio && !pedidoAberto" type="button" class="barra-carrinho" data-tutorial="cx-carrinho" @click="pedidoAberto = true">
        <span class="icone-carrinho">
          <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 4h2l2.4 11.2a2 2 0 0 0 2 1.6h7.7a2 2 0 0 0 2-1.5L21 8H6" /><circle cx="10" cy="20" r="1.4" /><circle cx="17" cy="20" r="1.4" /></svg>
          <b>{{ quantidadeItens }}</b>
        </span>
        <span class="ver">Ver pedido</span>
        <strong>{{ moeda(total) }}</strong>
      </button>
    </Transition>

    <PedidoCelular
      v-if="celular && pedidoAberto"
      :itens="itensCelular"
      :total="total"
      :pode-desconto="pode('VENDAS_DESCONTO')"
      :pode-pagar="pode('VENDAS_CRIAR')"
      @fechar="pedidoAberto = false"
      @alterar="alterar"
      @limpar="limpar"
      @pagar="cobrar()"
      @desconto="cobrar('DINHEIRO', true)"
    />

    <VendaConcluida v-if="vendaConcluida" :venda="vendaConcluida" @nova="novaVenda" @ultimas="verUltimas" />

    <DialogPagamento
      v-if="pagamento"
      :subtotal="total"
      :modo="pagamento"
      :pode-desconto="pode('VENDAS_DESCONTO')"
      :abrir-desconto="comDesconto"
      :enviando="enviando"
      :itens="itensPedido.map((i) => ({ nome: i.item.nome, quantidade: i.quantidade, valor: i.item.precoVenda }))"
      titulo="Pagamento"
      @fechar="pagamento = null"
      @confirmar="confirmar"
    />

    <ModalBase v-if="avisoSemCaixa" titulo="Caixa fechado" largura="420px" @fechar="avisoSemCaixa = null">
      <p>Não há caixa aberto. A venda fica registrada sem turno de caixa e não entra na conferência do fechamento.</p>
      <template #rodape>
        <button type="button" class="btn" @click="avisoSemCaixa = null">Voltar</button>
        <button type="button" class="btn btn-primario" @click="pagamento = avisoSemCaixa; avisoSemCaixa = null">Vender mesmo assim</button>
      </template>
    </ModalBase>

    <TutorialCaixa v-if="tutorialAberto" v-model:passo="passoTutorial" :tem-pedido="!vazio" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
    <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
    <UltimasVendas v-if="mostrarUltimas" @fechar="mostrarUltimas = false" @cancelada="carregar" />
  </div>
</template>

<style scoped>
.caixa-tela {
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
.topo {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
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
/* topo: status do caixa (botão) · busca larga · últimas vendas */
.titulo {
  flex: 0 1 auto;
  min-width: 0;
  display: flex;
}
.redondo {
  flex: none;
  width: 42px;
  padding: 0;
}

.busca {
  flex: 1 1 320px;
  min-width: 0;
}
.so-celular,
.barra-carrinho {
  display: none;
}
.erro {
  margin: 0;
  color: var(--cor-perigo);
}

/* pedido */
.pedido {
  flex: 1 1 380px;
  max-width: 420px;
  min-width: 320px;
  display: flex;
  flex-direction: column;
  gap: 18px;
  padding: 28px 24px;
  background: var(--cor-carrinho);
  border-left: 1px solid var(--cor-lateral-linha);
  height: 100vh;
  position: sticky;
  top: 0;
}
.cabeca {
  display: flex;
  align-items: baseline;
  gap: 10px;
}
.cabeca h2 {
  margin: 0;
  font-size: 18px;
}
.apagado {
  color: var(--cor-texto-apagado);
  font-size: 13px;
}
.link {
  margin-left: auto;
  padding: 4px 0;
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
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
.centro {
  margin: 0;
  align-self: center;
}
.itens {
  flex: 1;
  min-height: 120px;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.vazio {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 24px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  color: var(--cor-texto-apagado);
  text-align: center;
}
.item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px;
  border-radius: 14px;
  background: var(--cor-painel);
}
.mini {
  flex: none;
  display: block;
  width: 48px;
  height: 48px;
  padding: 4px;
  border-radius: 10px;
  background: var(--cor-painel-2);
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
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.passo {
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
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto);
  font-size: 18px;
  cursor: pointer;
}
.passo button:hover {
  background: var(--cor-linha);
}
.passo b {
  min-width: 20px;
  text-align: center;
  font-size: 14px;
}
.sub {
  min-width: 64px;
  text-align: right;
  font-size: 14px;
  font-weight: 600;
}
.totais {
  display: grid;
  gap: 10px;
  padding-top: 16px;
  border-top: 1px solid var(--cor-linha);
}
.linha {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: 14px;
}
.linha .link {
  margin: 0;
  font-size: 14px;
  color: var(--cor-texto);
}
.total span {
  font-size: 15px;
  font-weight: 600;
}
.total strong {
  font-size: 32px;
  letter-spacing: -0.02em;
}
.atalhos {
  margin: -8px 0 0;
  text-align: center;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.cobrar {
  height: 56px;
  border-radius: 14px;
  font-size: 16px;
  font-weight: 700;
}
@media (max-width: 1100px) {
  .pedido {
    max-width: none;
    height: auto;
    position: static;
    border-left: 0;
    border-top: 1px solid var(--cor-lateral-linha);
  }
}
@media (max-width: 700px) {
  .so-largo,
  .pedido {
    display: none;
  }
  .so-celular {
    display: inline-flex;
  }
  .catalogo {
    padding: calc(14px + env(safe-area-inset-top)) 14px 110px;
    gap: 14px;
  }
  .topo {
    flex-wrap: wrap;
    gap: 8px;
  }
  .titulo {
    flex: 1;
    gap: 0;
    min-width: 0;
  }
  .titulo :deep(.status-caixa) {
    height: 44px;
    margin: 0;
    padding: 0 12px 0 14px;
    border-radius: 14px;
    font-size: 14px;
  }
  .redondo,
  .ultimas {
    width: 44px;
    height: 44px;
    padding: 0;
    justify-content: center;
    border-radius: 14px;
  }
  .redondo.ativo {
    background: var(--cor-texto);
    color: var(--cor-fundo);
    border-color: var(--cor-texto);
  }
  /* a busca aparece numa linha própria quando o operador toca na lupa */
  .busca {
    display: none;
    order: 10;
    width: 100%;
  }
  .busca.aberta {
    display: flex;
  }
  .busca .tecla {
    display: none;
  }
  /* com o item no pedido {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }

  /* barra do carrinho (estilo iFood),
acima da barra de navegação */
  .barra-carrinho {
    position: fixed;
    left: 12px;
    right: 12px;
    bottom: calc(var(--altura-barra-celular) + 10px + env(safe-area-inset-bottom));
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
}

.extras {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-destaque);
  white-space: normal;
}
</style>
