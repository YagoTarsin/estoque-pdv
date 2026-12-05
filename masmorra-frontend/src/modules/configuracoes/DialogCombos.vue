<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import FotoItem from '@/components/comum/FotoItem.vue'
import ImagemDrop from '@/components/comum/ImagemDrop.vue'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import TutorialSimples from '@/components/comum/TutorialSimples.vue'
import { useTutorial } from '@/composables/useTutorial'
import { enviarImagem, estoqueApi, type Categoria, type Combo, type Produto } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import { TUTORIAL_COMBOS } from './tutoriais'

/** Combos e baldes: um produto base × quantidade, com preço fechado. Vender o combo baixa o estoque do produto base. */
const emit = defineEmits<{ fechar: [] }>()
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial()
const dialogo = useDialogoStore()
const aviso = useAvisoStore()
const combos = ref<Combo[]>([])
const categorias = ref<Categoria[]>([])
const produtos = ref<Produto[]>([])
const carregou = ref(false)
const busca = ref('')

interface Form {
  id?: string
  nome: string
  categoriaId: string | null
  produtoBaseId: string
  quantidade: number
  preco: string
  fotoKey: string | null
  arquivo: File | null
  version?: number
}
const form = ref<Form | null>(null)
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const lista = computed(() => {
  const t = busca.value.trim().toLowerCase()
  return combos.value.filter((c) => !t || `${c.nome} ${c.produtoBaseNome} ${c.categoriaNome ?? ''}`.toLowerCase().includes(t))
})
const margem = (preco: number, custo: number) => (preco > 0 ? Math.round(((preco - custo) / preco) * 100) : 0)

const base = computed(() => produtos.value.find((p) => p.id === form.value?.produtoBaseId) ?? null)
const resumo = computed(() => {
  const f = form.value
  if (!f || !base.value) return null
  const custo = base.value.custoUnitario * (f.quantidade || 0)
  const preco = lerNumero(f.preco) ?? 0
  const avulso = base.value.precoVenda * (f.quantidade || 0)
  return { custo, preco, lucro: preco - custo, margem: margem(preco, custo), avulso, economia: avulso - preco }
})

async function atualizarLista() {
  combos.value = await estoqueApi.combos()
  carregou.value = true
}

function abrirCadastro(c?: Combo) {
  erros.value = {}
  form.value = c
    ? { id: c.id, nome: c.nome, categoriaId: c.categoriaId, produtoBaseId: c.produtoBaseId, quantidade: c.quantidadeBase, preco: paraCampo(c.precoVenda), fotoKey: c.fotoKey, arquivo: null, version: c.version }
    : { nome: '', categoriaId: categorias.value.find((x) => /balde|combo/i.test(x.nome))?.id ?? categorias.value[0]?.id ?? null, produtoBaseId: '', quantidade: 6, preco: '', fotoKey: null, arquivo: null }
}

async function salvar() {
  const f = form.value!
  erros.value = {}
  if (!f.nome.trim()) erros.value.nome = 'Informe o nome.'
  if (!f.produtoBaseId) erros.value.produtoBaseId = 'Escolha o produto.'
  if (!(lerNumero(f.preco) ?? 0)) erros.value.precoVenda = 'Informe o preço.'
  if (Object.keys(erros.value).length) return
  salvando.value = true
  try {
    const fotoKey = f.arquivo ? await enviarImagem(f.arquivo) : f.fotoKey
    await estoqueApi.salvarCombo({ nome: f.nome.trim(), categoriaId: f.categoriaId, precoVenda: lerNumero(f.preco) ?? 0, produtoBaseId: f.produtoBaseId, quantidadeBase: f.quantidade || 1, fotoKey, version: f.version }, f.id)
    aviso.sucesso(f.id ? 'Combo atualizado' : 'Combo criado')
    form.value = null
    await atualizarLista()
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function excluir(c: { id?: string; nome: string }) {
  if (!c.id || !(await dialogo.confirmar('Excluir combo', `Excluir o combo "${c.nome}"?`))) return
  try {
    await estoqueApi.excluirCombo(c.id)
    aviso.sucesso('Combo excluído')
    form.value = null
    await atualizarLista()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}

function passo(delta: number) {
  if (form.value) form.value.quantidade = Math.max(1, (form.value.quantidade || 0) + delta)
}

onMounted(async () => {
  ;[categorias.value, produtos.value] = await Promise.all([estoqueApi.categorias(), estoqueApi.produtos({ tipos: ['PRODUTO', 'INSUMO', 'COMPOSTO'] })])
  produtos.value.sort((a, b) => a.nome.localeCompare(b.nome))
  await atualizarLista()
})
</script>

<template>
  <ModalBase titulo="Combos e baldes" subtitulo="Kits com preço fechado; o estoque sai do produto base" largura="760px" @fechar="emit('fechar')">
    <template #acoes><BotaoAjuda chave="combos" rotulo="Como usar os combos" @abrir="abrirTutorial" /></template>
    <div class="gerenciador numeros">
      <div class="barra">
        <label class="campo-busca busca">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
          <input v-model="busca" aria-label="Buscar combo" placeholder="Buscar combo" />
        </label>
        <button type="button" data-tutorial="combo-novo" class="bt bt-primario novo" @click="abrirCadastro()">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
          Novo combo
        </button>
      </div>

      <ul v-if="lista.length" class="lista-aj">
        <li v-for="c in lista" :key="c.id" class="linha-aj clicavel" @click="abrirCadastro(c)">
          <span class="miniatura"><FotoItem :chave="c.fotoKey" :alt="c.nome" /></span>
          <span class="texto-aj">
            <strong>{{ c.nome }}</strong>
            <small>{{ c.quantidadeBase }}× {{ c.produtoBaseNome }}<template v-if="c.categoriaNome"> · {{ c.categoriaNome }}</template></small>
          </span>
          <span class="valor-aj">
            <b>{{ moeda(c.precoVenda) }}</b>
            <small>margem {{ margem(c.precoVenda, c.custoUnitario) }}%</small>
          </span>
          <svg class="seta-aj" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
        </li>
      </ul>
      <div v-else-if="carregou" class="vazio-aj">
        <strong>{{ busca ? 'Nenhum combo encontrado' : 'Nenhum combo ainda' }}</strong>
        <span v-if="!busca">Crie baldes e kits, como "Balde 6 Heineken".</span>
      </div>
    </div>

    <template #rodape>
      <button type="button" class="bt bt-primario acao" @click="emit('fechar')">Concluir</button>
    </template>

    <ModalBase v-if="form" :titulo="form.id ? 'Editar combo' : 'Novo combo'" largura="760px" @fechar="form = null">
      <form class="combo-form numeros" @submit.prevent="salvar">
        <div class="lado-foto">
          <ImagemDrop :chave="form.fotoKey" altura="200px" @escolhido="(f) => (form!.arquivo = f)" />
          <div v-if="resumo" class="resumo-combo">
            <div><small>Custo</small><b>{{ moeda(resumo.custo) }}</b></div>
            <div><small>Lucro</small><b :class="resumo.lucro < 0 ? 'neg' : ''">{{ moeda(resumo.lucro) }}</b></div>
            <div><small>Margem</small><b :class="resumo.margem < 20 ? 'neg' : ''">{{ resumo.margem }}%</b></div>
            <p v-if="resumo.economia > 0">O cliente economiza {{ moeda(resumo.economia) }} em vez de comprar {{ form.quantidade }} avulsos ({{ moeda(resumo.avulso) }}).</p>
          </div>
        </div>
        <div class="form-aj">
          <label class="campo">
            <span class="campo-rotulo">Nome do combo</span>
            <input v-model="form.nome" class="entrada grande" maxlength="80" autocomplete="off" placeholder="Ex.: Balde 6 Heineken" :aria-invalid="!!erros.nome" />
            <span class="campo-erro">{{ erros.nome }}</span>
          </label>
          <label class="campo">
            <span class="campo-rotulo">Produto do combo</span>
            <select v-model="form.produtoBaseId" class="entrada" :aria-invalid="!!erros.produtoBaseId">
              <option value="" disabled>Escolha o produto</option>
              <option v-for="p in produtos" :key="p.id" :value="p.id">{{ p.nome }}</option>
            </select>
            <span class="campo-erro">{{ erros.produtoBaseId }}</span>
          </label>
          <div class="duas-aj">
            <div class="campo">
              <span class="campo-rotulo">Quantidade</span>
              <div class="qtd">
                <button type="button" aria-label="Diminuir" :disabled="form.quantidade <= 1" @click="passo(-1)">−</button>
                <input v-model.number="form.quantidade" inputmode="numeric" aria-label="Quantidade" />
                <button type="button" aria-label="Aumentar" @click="passo(1)">+</button>
              </div>
              <span class="campo-erro">{{ erros.quantidadeBase }}</span>
            </div>
            <label class="campo">
              <span class="campo-rotulo">Preço do combo</span>
              <input v-model="form.preco" v-dinheiro class="entrada grande" :aria-invalid="!!erros.precoVenda" />
              <span class="campo-erro">{{ erros.precoVenda }}</span>
            </label>
          </div>
          <label class="campo">
            <span class="campo-rotulo">Categoria no caixa</span>
            <select v-model="form.categoriaId" class="entrada">
              <option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nome }}</option>
            </select>
          </label>
          <button v-if="form.id" type="button" class="link-perigo" @click="excluir(form)">Excluir combo</button>
        </div>
        <button type="submit" hidden></button>
      </form>
      <template #rodape>
        <button type="button" class="bt acao" @click="form = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">{{ form.id ? 'Salvar' : 'Criar combo' }}</button>
      </template>
    </ModalBase>
  </ModalBase>
  <TutorialSimples v-if="tutorialAberto" v-model:passo="passoTutorial" titulo="Combos e baldes" :passos="TUTORIAL_COMBOS" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
  <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
</template>

<style scoped src="./ajustes.css"></style>
<style scoped>
.combo-form {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}
.lado-foto {
  display: grid;
  gap: 12px;
}
.resumo-combo {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;
  padding: 12px;
  border-radius: var(--raio-m);
  background: var(--cor-carrinho);
}
.resumo-combo div {
  display: grid;
  gap: 2px;
}
.resumo-combo small {
  font-size: 11px;
  color: var(--cor-texto-apagado);
}
.resumo-combo b {
  font-size: 14px;
}
.resumo-combo .neg {
  color: var(--cor-perigo);
}
.resumo-combo p {
  grid-column: 1 / -1;
  margin: 4px 0 0;
  font-size: 12px;
  line-height: 1.4;
  color: var(--cor-texto-apagado);
}
.qtd {
  display: flex;
  gap: 6px;
  height: 50px;
}
.qtd button {
  flex: none;
  width: 50px;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-size: 22px;
  cursor: pointer;
}
.qtd button:disabled {
  opacity: 0.4;
  cursor: default;
}
.qtd input {
  flex: 1;
  width: 0;
  min-width: 0;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: var(--cor-carrinho);
  color: var(--cor-texto);
  font: inherit;
  font-size: 20px;
  font-weight: 700;
  text-align: center;
}
@media (max-width: 700px) {
  .combo-form {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
