<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { mensagemDeErro } from '@/api/http'
import FolhaAcoes, { type AcaoFolha } from '@/components/comum/FolhaAcoes.vue'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { estoqueApi, type Categoria, type Chopp } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import CartaoChopp from './CartaoChopp.vue'
import DialogBarris from './DialogBarris.vue'
import DialogCadastroChopp from './DialogCadastroChopp.vue'
import DialogMedicao from './DialogMedicao.vue'
import DialogTroca from './DialogTroca.vue'
import HistoricoChopp from './HistoricoChopp.vue'
import TutorialChopp from './TutorialChopp.vue'
import type { Destaque } from '@/components/comum/JanelaTutorial.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import { litros, torneira } from './chopp'

/**
 * Chopp: cada chopp com o barril que está na torneira, a fila e a troca (o dia a dia), e o histórico de rendimento
 * dos barris trocados. O cadastro (copos, barril padrão, perda normal) abre do menu do chopp ou do "Novo chopp".
 */
const router = useRouter()
const celular = useCelular()
const { pode } = usePermissao()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()

const chopps = ref<Chopp[]>([])
const categorias = ref<Categoria[]>([])
const carregando = ref(true)
const erroCarga = ref('')
const aba = ref<'torneiras' | 'historico'>('torneiras')
const historico = ref<InstanceType<typeof HistoricoChopp> | null>(null)

const podeOperar = computed(() => pode('ESTOQUE_EDITAR') || pode('CONFIG_EDITAR'))
const podeBarris = computed(() => pode('ESTOQUE_CRIAR') || pode('CONFIG_EDITAR'))

// janelas
const troca = ref<Chopp | null>(null)
const barris = ref<Chopp | null>(null)
const medicao = ref<Chopp | null>(null)
const cadastro = ref<Chopp | 'novo' | null>(null)
const menu = ref<{ chopp: Chopp; x: number; y: number } | null>(null)

// tutorial ("?"): o passo fica guardado enquanto o "Mostrar na tela" aponta um botão de verdade
const VISTO = 'masmorra.tutorialChopp'
const tutorial = ref(false)
const passoTutorial = ref(0)
const destaque = ref<Destaque | null>(null)
const tutorialNovo = ref(false)
try {
  tutorialNovo.value = localStorage.getItem(VISTO) !== '1'
} catch {
  tutorialNovo.value = false
}
function abrirTutorial() {
  tutorial.value = true
  tutorialNovo.value = false
  try {
    localStorage.setItem(VISTO, '1')
  } catch {
    /* navegador sem armazenamento: só não lembra */
  }
}
function mostrarNaTela(d: Destaque) {
  aba.value = 'torneiras' // os botões apontados ficam nos cartões das torneiras
  tutorial.value = false
  destaque.value = d
}
function voltarAoTutorial() {
  destaque.value = null
  tutorial.value = true
}

/** Primeiro o que pede atenção (troca a registrar), depois os que estão vendendo, por último os sem barril. */
const ordenados = computed(() => {
  const peso = (c: Chopp) => (c.resumo.passouDoVolume ? 0 : torneira(c) ? 1 : 2)
  return [...chopps.value].sort((a, b) => peso(a) - peso(b) || a.nome.localeCompare(b.nome, 'pt-BR'))
})
const naTorneira = computed(() => chopps.value.filter((c) => torneira(c)).length)
const disponivel = computed(() => chopps.value.reduce((s, c) => s + c.resumo.disponivelMl, 0))
const naFila = computed(() => chopps.value.reduce((s, c) => s + c.resumo.barrisNaFila, 0))
const esquecidas = computed(() => chopps.value.filter((c) => c.resumo.passouDoVolume).length)

async function carregar() {
  try {
    chopps.value = await estoqueApi.chopps()
    erroCarga.value = ''
  } catch (e) {
    erroCarga.value = mensagemDeErro(e)
  } finally {
    carregando.value = false
  }
}
async function atualizar() {
  await carregar()
  if (aba.value === 'historico') await historico.value?.carregar()
}
onMounted(async () => {
  await carregar()
  estoqueApi.categorias().then((c) => (categorias.value = c)).catch(() => undefined)
  window.addEventListener('mousedown', fecharMenuFora)
})
onBeforeUnmount(() => window.removeEventListener('mousedown', fecharMenuFora))

function abrirMenu(c: Chopp, alvo: HTMLElement) {
  if (menu.value?.chopp.id === c.id && !celular.value) {
    menu.value = null
    return
  }
  const r = alvo.getBoundingClientRect()
  menu.value = { chopp: c, x: Math.min(r.right, window.innerWidth - 12), y: r.bottom + 6 }
}
function fecharMenuFora(e: MouseEvent) {
  // no celular o menu é a folha de baixo, que fecha sozinha
  if (!celular.value && menu.value && !(e.target as HTMLElement).closest('.menu-pop, .mais')) menu.value = null
}
function acoesDe(c: Chopp): AcaoFolha[] {
  const a: AcaoFolha[] = []
  if (podeOperar.value) a.push({ id: 'editar', rotulo: 'Editar chopp', descricao: 'Copos, preços, barril e perda normal', icone: 'editar' })
  if (podeOperar.value && torneira(c)) a.push({ id: 'medir', rotulo: 'Medir o barril', descricao: 'Pesar ou informar quanto resta', icone: 'contagem' })
  if (podeBarris.value) a.push({ id: 'barris', rotulo: 'Lançar barris', descricao: 'Barris que chegaram ou remover um lançado errado', icone: 'baixar' })
  if (podeOperar.value && c.resumo.podeDesfazer) a.push({ id: 'desfazer', rotulo: 'Desfazer última troca', descricao: 'O barril anterior volta para a torneira', icone: 'desfazer' })
  a.push({ id: 'historico', rotulo: 'Ver barris trocados', icone: 'historico' })
  return a
}
async function escolher(id: string) {
  const c = menu.value!.chopp
  menu.value = null
  if (id === 'editar') cadastro.value = c
  else if (id === 'medir') medicao.value = c
  else if (id === 'barris') barris.value = c
  else if (id === 'historico') aba.value = 'historico'
  else if (id === 'desfazer') {
    if (!(await dialogo.confirmar('Desfazer troca', `Desfazer a última troca de ${c.nome}? O barril anterior volta para a torneira com as vendas que foram para o novo, e o desperdício lançado sai.`))) return
    try {
      await estoqueApi.desfazerTroca(c.id)
      aviso.sucesso('Troca desfeita')
      await atualizar()
    } catch (e) {
      aviso.erro(mensagemDeErro(e))
    }
  }
}
</script>

<template>
  <section class="chopp-tela numeros">
    <header class="topo">
      <button type="button" class="bt redondo" aria-label="Voltar ao estoque" title="Voltar ao estoque" @click="router.push({ name: 'estoque' })">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
      </button>
      <h1>Chopp</h1>
      <div v-if="!celular && chopps.length" class="resumo-linha" role="group" aria-label="Resumo do chopp">
        <span><b>{{ naTorneira }}</b> de {{ chopps.length }} na torneira</span>
        <i aria-hidden="true" />
        <span><b>≈ {{ litros(disponivel) }} L</b> para vender</span>
        <i aria-hidden="true" />
        <span><b>{{ naFila }}</b> {{ naFila === 1 ? 'barril' : 'barris' }} na fila</span>
        <template v-if="esquecidas">
          <i aria-hidden="true" />
          <span class="alerta-res"><b>{{ esquecidas }}</b> {{ esquecidas === 1 ? 'troca a registrar' : 'trocas a registrar' }}</span>
        </template>
      </div>
      <span class="espaco" />
      <button type="button" class="bt redondo ajuda" :class="{ 'nao-visto': tutorialNovo }" aria-label="Como usar o chopp (tutorial)" title="Como usar o chopp" @click="abrirTutorial">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M9.6 9.3a2.5 2.5 0 0 1 4.8.9c0 1.7-2.4 2.2-2.4 3.6" /><path d="M12 17.2v.01" /></svg>
      </button>
      <button v-if="podeOperar" type="button" data-tutorial="novo" class="bt bt-primario novo" :aria-label="celular ? 'Novo chopp' : undefined" @click="cadastro = 'novo'">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
        <span v-if="!celular">Novo chopp</span>
      </button>
    </header>

    <div v-if="celular && chopps.length" class="resumo-cel">
      <div><small>Na torneira</small><b>{{ naTorneira }} de {{ chopps.length }}</b></div>
      <div><small>Para vender</small><b>≈ {{ litros(disponivel) }} L</b></div>
      <div><small>Na fila</small><b>{{ naFila }}</b></div>
    </div>

    <div class="abas" role="tablist" aria-label="Mostrar">
      <button type="button" role="tab" class="aba" :class="{ ativa: aba === 'torneiras' }" :aria-selected="aba === 'torneiras'" @click="aba = 'torneiras'">Torneiras</button>
      <button type="button" role="tab" data-tutorial="historico" class="aba" :class="{ ativa: aba === 'historico' }" :aria-selected="aba === 'historico'" @click="aba = 'historico'">Barris trocados</button>
    </div>

    <p v-if="erroCarga" class="erro-carga">{{ erroCarga }} <button type="button" class="bt" @click="carregar">Tentar de novo</button></p>
    <p v-else-if="carregando" class="apagado">Carregando…</p>

    <template v-else-if="aba === 'torneiras'">
      <div v-if="chopps.length" class="grade">
        <CartaoChopp
          v-for="c in ordenados"
          :key="c.id"
          :chopp="c"
          :pode-operar="podeOperar"
          :pode-barris="podeBarris"
          @trocar="troca = c"
          @barris="barris = c"
          @medir="medicao = c"
          @menu="(alvo) => abrirMenu(c, alvo)"
        />
      </div>
      <div v-else class="vazio">
        <strong>Nenhum chopp cadastrado</strong>
        <p>Cadastre o chopp com os copos e o barril que você compra. Cada troca de barril mostra quanto rendeu e quanto foi desperdiçado.</p>
        <button v-if="podeOperar" type="button" class="bt bt-primario cadastrar" @click="cadastro = 'novo'">Cadastrar chopp</button>
      </div>
    </template>

    <HistoricoChopp v-else ref="historico" :chopps="chopps" :pode-operar="podeOperar" :celular="celular" />

    <!-- menu do chopp: lista junto ao botão no computador, folha de baixo no celular -->
    <FolhaAcoes v-if="menu && celular" :titulo="menu.chopp.nome" :acoes="acoesDe(menu.chopp)" @fechar="menu = null" @escolher="escolher" />
    <div v-else-if="menu" class="menu-pop" role="menu" :style="{ top: `${menu.y}px`, left: `${menu.x}px` }">
      <button v-for="a in acoesDe(menu.chopp)" :key="a.id" type="button" role="menuitem" @click="escolher(a.id)">{{ a.rotulo }}</button>
    </div>

    <TutorialChopp v-if="tutorial" v-model:passo="passoTutorial" @fechar="tutorial = false" @mostrar="mostrarNaTela" />
    <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
    <DialogTroca v-if="troca" :chopp="troca" @fechar="troca = null" @feito="atualizar" />
    <DialogBarris v-if="barris" :chopp="barris" @fechar="barris = null" @feito="atualizar" />
    <DialogMedicao v-if="medicao && torneira(medicao)" :chopp="medicao" :barril="torneira(medicao)!" @fechar="medicao = null" @feito="atualizar" />
    <DialogCadastroChopp
      v-if="cadastro"
      :chopp="cadastro === 'novo' ? null : cadastro"
      :categorias="categorias"
      @fechar="cadastro = null"
      @salvo="atualizar"
      @excluido="atualizar"
    />
  </section>
</template>

<style scoped>
.chopp-tela {
  min-width: 0;
  padding: 28px 32px 40px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}
.topo {
  display: flex;
  align-items: center;
  gap: 12px;
}
.redondo {
  flex: none;
  width: 44px;
  height: 44px;
  padding: 0;
  border-radius: 14px;
}
h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.espaco {
  flex: 1;
}
.resumo-linha {
  flex: none;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 42px;
  margin-left: 8px;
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
.alerta-res,
.alerta-res b {
  color: var(--cor-alerta) !important;
}
.novo {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 46px;
  padding: 0 18px;
  border-radius: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.abas {
  align-self: center;
  display: flex;
  gap: 2px;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: calc(var(--raio-m) + 2px);
  background: var(--cor-painel);
}
.aba {
  height: 38px;
  padding: 0 18px;
  border: 0;
  border-radius: 9px;
  background: none;
  color: var(--cor-texto-apagado);
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.aba.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.grade {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 16px;
  align-items: stretch;
}
.vazio {
  display: grid;
  justify-items: center;
  gap: 8px;
  padding: 48px 16px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  text-align: center;
}
.cadastrar {
  height: 46px;
  padding: 0 20px;
  border-radius: 12px;
  font-weight: 600;
}
.vazio p {
  max-width: 440px;
  margin: 0 0 8px;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.apagado {
  margin: 0;
  color: var(--cor-texto-apagado);
}
.erro-carga {
  margin: 0;
  color: var(--cor-perigo);
}
.menu-pop {
  position: fixed;
  z-index: 80;
  transform: translateX(-100%);
  min-width: 220px;
  padding: 6px;
  display: grid;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel);
  box-shadow: 0 12px 32px var(--cor-sombra);
}
.menu-pop button {
  height: 40px;
  padding: 0 12px;
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 14px;
  text-align: left;
  cursor: pointer;
}
.menu-pop button:hover {
  background: var(--cor-painel-2);
}
.resumo-cel {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel);
  overflow: hidden;
}
.resumo-cel > div {
  display: grid;
  gap: 2px;
  padding: 10px 12px;
}
.resumo-cel > div + div {
  border-left: 1px solid var(--cor-linha);
}
.resumo-cel small {
  font-size: 11.5px;
  color: var(--cor-texto-apagado);
}
.resumo-cel b {
  font-size: 16px;
}
@media (max-width: 1100px) {
  .resumo-linha {
    display: none;
  }
}
@media (max-width: 700px) {
  .chopp-tela {
    padding: 16px 14px 24px;
    gap: 14px;
  }
  .novo {
    width: 46px;
    padding: 0;
    justify-content: center;
  }
  .abas {
    align-self: stretch;
  }
  .aba {
    flex: 1;
  }
  .grade {
    grid-template-columns: minmax(0, 1fr);
  }
}
.ajuda {
  position: relative;
}
.ajuda.nao-visto::after {
  content: '';
  position: absolute;
  top: 7px;
  right: 7px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--cor-chopp);
  box-shadow: 0 0 0 2px var(--cor-painel);
}
</style>
