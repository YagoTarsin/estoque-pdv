<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import TutorialSimples from '@/components/comum/TutorialSimples.vue'
import { useTutorial } from '@/composables/useTutorial'
import { estoqueApi, type Categoria } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { TUTORIAL_CATEGORIAS } from './tutoriais'

/** Categorias do cardápio: ordem (setas), onde aparecem (caixa / estoque), criar, editar e excluir. */
const emit = defineEmits<{ fechar: [] }>()
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial()
const dialogo = useDialogoStore()
const aviso = useAvisoStore()
const categorias = ref<Categoria[]>([])
const carregou = ref(false)
const movendo = ref(false)
const editando = ref<{ id?: string; nome: string; noCaixa: boolean; noEstoque: boolean; ordem: number; produtos: number; version?: number } | null>(null)
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

async function atualizarLista() {
  categorias.value = (await estoqueApi.categorias()).sort((a, b) => a.ordem - b.ordem)
  carregou.value = true
}

function nova() {
  erros.value = {}
  editando.value = { nome: '', noCaixa: true, noEstoque: true, ordem: (categorias.value.at(-1)?.ordem ?? 0) + 1, produtos: 0 }
}
function editar(c: Categoria) {
  erros.value = {}
  editando.value = { id: c.id, nome: c.nome, noCaixa: !c.ocultarPdv, noEstoque: !c.ocultarEstoque, ordem: c.ordem, produtos: c.produtos, version: c.version }
}

async function salvar() {
  const e = editando.value!
  if (!e.nome.trim()) {
    erros.value = { nome: 'Informe o nome.' }
    return
  }
  salvando.value = true
  erros.value = {}
  try {
    await estoqueApi.salvarCategoria({ nome: e.nome.trim(), ocultarPdv: !e.noCaixa, ocultarEstoque: !e.noEstoque, ordem: e.ordem, version: e.version }, e.id)
    aviso.sucesso(e.id ? 'Categoria atualizada' : 'Categoria criada')
    editando.value = null
    await atualizarLista()
  } catch (err) {
    erros.value = camposDoErro(err)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(err))
  } finally {
    salvando.value = false
  }
}

async function excluir(c: { id?: string; nome: string; produtos: number }) {
  if (!c.id) return
  const aviso2 = c.produtos ? ` Ela tem ${c.produtos} ${c.produtos === 1 ? 'produto' : 'produtos'}.` : ''
  if (!(await dialogo.confirmar('Excluir categoria', `Excluir a categoria "${c.nome}"?${aviso2}`))) return
  try {
    await estoqueApi.excluirCategoria(c.id)
    aviso.sucesso('Categoria excluída')
    editando.value = null
    await atualizarLista()
  } catch (err) {
    aviso.erro(mensagemDeErro(err))
  }
}

/** Troca a posição com a vizinha (as duas trocam de ordem). */
async function mover(i: number, delta: -1 | 1) {
  const a = categorias.value[i]
  const b = categorias.value[i + delta]
  if (!a || !b || movendo.value) return
  movendo.value = true
  const ordemA = a.ordem === b.ordem ? b.ordem + delta : b.ordem
  const ordemB = a.ordem
  try {
    await estoqueApi.salvarCategoria({ nome: a.nome, ocultarPdv: a.ocultarPdv, ocultarEstoque: a.ocultarEstoque, ordem: ordemA, version: a.version }, a.id)
    await estoqueApi.salvarCategoria({ nome: b.nome, ocultarPdv: b.ocultarPdv, ocultarEstoque: b.ocultarEstoque, ordem: ordemB, version: b.version }, b.id)
  } catch (err) {
    aviso.erro(mensagemDeErro(err))
  } finally {
    await atualizarLista()
    movendo.value = false
  }
}

onMounted(atualizarLista)
</script>

<template>
  <ModalBase titulo="Categorias" subtitulo="A ordem daqui é a ordem no caixa" largura="640px" @fechar="emit('fechar')">
    <template #acoes><BotaoAjuda chave="categorias" rotulo="Como usar as categorias" @abrir="abrirTutorial" /></template>
    <div class="gerenciador">
      <div class="barra">
        <span class="contagem">{{ categorias.length }} {{ categorias.length === 1 ? 'categoria' : 'categorias' }}</span>
        <button type="button" data-tutorial="cat-nova" class="bt bt-primario novo" @click="nova">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
          Nova categoria
        </button>
      </div>

      <ul v-if="categorias.length" class="lista-aj">
        <li v-for="(c, i) in categorias" :key="c.id" class="linha-aj clicavel" @click="editar(c)">
          <span class="ordem" aria-hidden="true">{{ i + 1 }}</span>
          <span class="texto-aj">
            <strong>{{ c.nome }}</strong>
            <small>{{ c.produtos }} {{ c.produtos === 1 ? 'produto' : 'produtos' }}</small>
          </span>
          <span v-if="c.ocultarPdv || c.ocultarEstoque" class="chips-aj">
            <span v-if="c.ocultarPdv" class="chip-aj">Fora do caixa</span>
            <span v-if="c.ocultarEstoque" class="chip-aj">Fora do estoque</span>
          </span>
          <span class="acoes-aj" :data-tutorial="i === 0 ? 'cat-ordem' : undefined" @click.stop>
            <button type="button" class="icone-aj" :disabled="i === 0 || movendo" :aria-label="`Subir ${c.nome}`" title="Subir" @click="mover(i, -1)">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M6 15l6-6 6 6" /></svg>
            </button>
            <button type="button" class="icone-aj" :disabled="i === categorias.length - 1 || movendo" :aria-label="`Descer ${c.nome}`" title="Descer" @click="mover(i, 1)">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M6 9l6 6 6-6" /></svg>
            </button>
          </span>
        </li>
      </ul>
      <div v-else-if="carregou" class="vazio-aj">
        <strong>Nenhuma categoria ainda</strong>
        <span>Crie categorias para organizar o cardápio no caixa.</span>
      </div>
    </div>

    <template #rodape>
      <button type="button" class="bt bt-primario acao" @click="emit('fechar')">Concluir</button>
    </template>

    <ModalBase v-if="editando" :titulo="editando.id ? 'Editar categoria' : 'Nova categoria'" largura="460px" @fechar="editando = null">
      <form class="form-aj" @submit.prevent="salvar">
        <label class="campo">
          <span class="campo-rotulo">Nome</span>
          <input v-model="editando.nome" class="entrada grande" maxlength="40" autocomplete="off" placeholder="Ex.: Cervejas" :aria-invalid="!!erros.nome" autofocus />
          <span class="campo-erro">{{ erros.nome }}</span>
        </label>
        <label class="chave-aj">
          <span><strong>Aparece no caixa</strong><small>Os produtos dela podem ser vendidos no caixa e nas contas</small></span>
          <input v-model="editando.noCaixa" type="checkbox" />
          <span class="trilho-chave" aria-hidden="true"><i /></span>
        </label>
        <label class="chave-aj">
          <span><strong>Aparece no estoque</strong><small>Desligue para categorias que não têm estoque físico</small></span>
          <input v-model="editando.noEstoque" type="checkbox" />
          <span class="trilho-chave" aria-hidden="true"><i /></span>
        </label>
        <button v-if="editando.id" type="button" class="link-perigo" @click="excluir(editando)">Excluir categoria</button>
        <button type="submit" hidden></button>
      </form>
      <template #rodape>
        <button type="button" class="bt acao" @click="editando = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvando || !editando.nome.trim()" @click="salvar">{{ editando.id ? 'Salvar' : 'Criar categoria' }}</button>
      </template>
    </ModalBase>
  </ModalBase>
  <TutorialSimples v-if="tutorialAberto" v-model:passo="passoTutorial" titulo="Categorias" :passos="TUTORIAL_CATEGORIAS" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
  <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
</template>

<style scoped src="./ajustes.css"></style>
<style scoped>
.ordem {
  flex: none;
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 10px;
  background: var(--cor-painel-2);
  font-size: 13px;
  font-weight: 700;
  color: var(--cor-texto-apagado);
  font-variant-numeric: tabular-nums;
}
</style>
