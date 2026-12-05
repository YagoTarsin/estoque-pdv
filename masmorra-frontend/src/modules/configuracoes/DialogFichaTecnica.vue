<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { estoqueApi, NOMES_UNIDADE, type Categoria, type Produto, type ProdutoDetalhe } from '@/services/estoque/estoque'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'

/** Gerenciar drinks / porções: produtos com ficha técnica de uma categoria ("Drinks" ou "Cozinha"), como no app desktop. */
const props = defineProps<{ categoria: string }>()
const emit = defineEmits<{ fechar: [] }>()
const dialogo = useDialogoStore()

const TITULOS: Record<string, string> = { Drinks: 'Gerenciar drinks', Cozinha: 'Gerenciar porções' }
const titulo = TITULOS[props.categoria] ?? `Gerenciar ${props.categoria}`

const categorias = ref<Categoria[]>([])
const todos = ref<Produto[]>([])
const itens = ref<ProdutoDetalhe[]>([])
const selecionado = ref<string | null>(null)

const categoriaId = computed(() => categorias.value.find((c) => c.nome.toLowerCase() === props.categoria.toLowerCase())?.id ?? null)
/** Ingredientes possíveis: insumos e produtos de categorias escondidas do PDV (os "ocultos" do app antigo). */
const insumos = computed(() => {
  const ocultas = new Set(categorias.value.filter((c) => c.ocultarPdv).map((c) => c.id))
  return todos.value.filter((p) => p.tipo === 'INSUMO' || (p.tipo === 'PRODUTO' && p.categoriaId && ocultas.has(p.categoriaId)))
})

async function atualizarLista() {
  todos.value = await estoqueApi.produtos({ tipos: ['PRODUTO', 'COMPOSTO', 'INSUMO', 'CHOPP'] })
  const daCategoria = todos.value.filter((p) => p.tipo === 'COMPOSTO' && p.categoriaId && p.categoriaId === categoriaId.value)
  const detalhes = await Promise.all(daCategoria.map((p) => estoqueApi.produto(p.id)))
  // doses de chopp também são compostos, mas são geridas em Gerenciar chopp
  itens.value = detalhes.filter((d) => d.ficha.length && !d.ficha.some((f) => f.insumoTipo === 'CHOPP'))
}

function texto(d: ProdutoDetalhe) {
  const resumo = d.ficha.map((f) => `${f.insumoNome} x${Math.round(f.quantidade)}${NOMES_UNIDADE[f.unidade]}`).join(', ')
  return `${d.produto.nome.toUpperCase()}  |  ${moeda(d.produto.precoVenda)}  |  ${resumo}`
}

// ------------------------------------------------------------------ cadastro
interface Linha { insumoId: string; qtd: string }
interface Form { id?: string; nome: string; categoriaId: string | null; preco: string; linhas: Linha[]; centroCusto: string; estoqueMinimo: number; fornecedor: string | null; fotoKey: string | null; version?: number }
const form = ref<Form | null>(null)
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const porId = computed(() => new Map(todos.value.map((p) => [p.id, p])))
const kpi = computed(() => {
  const f = form.value
  if (!f) return ''
  const custo = f.linhas.reduce((s, l) => s + (lerNumero(l.qtd) ?? 0) * (porId.value.get(l.insumoId)?.custoUnitario ?? 0), 0)
  const preco = lerNumero(f.preco) ?? 0
  return `Custo total: ${moeda(custo)}   |   Margem: ${(preco > 0 ? ((preco - custo) / preco) * 100 : 0).toFixed(1)}%`
})

/** Opções da linha: os insumos + o que já estiver na ficha (mesmo se não for mais "insumo"). */
function opcoes(id: string) {
  const p = porId.value.get(id)
  return p && !insumos.value.some((i) => i.id === id) ? [p, ...insumos.value] : insumos.value
}

function unidade(id: string) {
  const u = porId.value.get(id)?.unidade
  return u ? NOMES_UNIDADE[u] : 'un'
}

function novo() {
  erros.value = {}
  form.value = { nome: '', categoriaId: categoriaId.value, preco: '', linhas: [{ insumoId: insumos.value[0]?.id ?? '', qtd: '' }], centroCusto: props.categoria === 'Cozinha' ? 'COZINHA' : 'BAR', estoqueMinimo: 0, fornecedor: null, fotoKey: null }
}

function editar() {
  const d = itens.value.find((x) => x.produto.id === selecionado.value)
  if (!d) return
  const p = d.produto
  erros.value = {}
  form.value = {
    id: p.id, nome: p.nome, categoriaId: p.categoriaId, preco: paraCampo(p.precoVenda),
    linhas: d.ficha.map((f) => ({ insumoId: f.insumoId, qtd: String(f.quantidade).replace('.', ',') })),
    centroCusto: p.centroCusto, estoqueMinimo: p.estoqueMinimo, fornecedor: p.fornecedor, fotoKey: p.fotoKey, version: p.version,
  }
  if (!form.value.linhas.length) form.value.linhas.push({ insumoId: insumos.value[0]?.id ?? '', qtd: '' })
}

async function salvar() {
  const f = form.value!
  const ficha = f.linhas.map((l) => ({ insumoId: l.insumoId, quantidade: lerNumero(l.qtd) ?? 0 })).filter((l) => l.insumoId && l.quantidade > 0)
  if (!f.nome.trim() || !ficha.length) return
  salvando.value = true
  erros.value = {}
  try {
    await estoqueApi.salvarProduto({
      tipo: 'COMPOSTO', nome: f.nome.trim(), categoriaId: f.categoriaId, unidade: 'UN', precoVenda: lerNumero(f.preco) ?? 0, precoCusto: 0,
      estoqueMinimo: f.estoqueMinimo, centroCusto: f.centroCusto as Produto['centroCusto'], fornecedor: f.fornecedor, fotoKey: f.fotoKey, ficha, version: f.version,
    }, f.id)
    form.value = null
    await atualizarLista()
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) await dialogo.informar('Erro', mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function excluir() {
  const d = itens.value.find((x) => x.produto.id === selecionado.value)
  if (!d || !(await dialogo.confirmar('Excluir', `Excluir '${d.produto.nome}' e sua ficha técnica?`))) return
  try {
    await estoqueApi.excluirProduto(d.produto.id)
    selecionado.value = null
    await atualizarLista()
  } catch (e) {
    await dialogo.informar('Erro', mensagemDeErro(e))
  }
}

onMounted(async () => {
  categorias.value = await estoqueApi.categorias()
  await atualizarLista()
})
</script>

<template>
  <ModalBase :titulo="titulo" largura="560px" altura="560px" @fechar="emit('fechar')">
    <div class="coluna">
      <div class="cabeca">
        <p class="rotulo">PRODUTOS DE {{ categoria.toUpperCase() }} COM FICHA TÉCNICA</p>
        <button type="button" class="btn btn-primario btn-sec" @click="novo">+ NOVO</button>
      </div>
      <p v-if="!categoriaId" class="sub">Não existe a categoria “{{ categoria }}”. Crie em Gerenciar categorias.</p>
      <ul class="lista">
        <li v-for="d in itens" :key="d.produto.id" :class="{ selecionado: selecionado === d.produto.id }" @click="selecionado = d.produto.id" @dblclick="selecionado = d.produto.id; editar()">{{ texto(d) }}</li>
      </ul>
      <div class="linha-botoes">
        <button type="button" class="btn btn-sec" :disabled="!selecionado" @click="editar">EDITAR</button>
        <button type="button" class="btn btn-sec" :disabled="!selecionado" @click="excluir">EXCLUIR</button>
      </div>
      <button type="button" class="btn btn-sec btn-largo" @click="emit('fechar')">CONCLUIR</button>
    </div>

    <ModalBase v-if="form" :titulo="`${form.id ? 'Editar' : 'Novo'} — ${categoria}`" largura="560px" @fechar="form = null">
      <form class="grade" @submit.prevent="salvar">
        <label for="ft-nome">NOME</label>
        <span><input id="ft-nome" v-model="form.nome" class="entrada" maxlength="80" autofocus /><span class="campo-erro">{{ erros.nome }}</span></span>
        <label for="ft-cat">CATEGORIA</label>
        <select id="ft-cat" v-model="form.categoriaId" class="entrada"><option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nome }}</option></select>
        <label for="ft-preco">PREÇO DE VENDA (R$)</label>
        <span><input id="ft-preco" v-model="form.preco" v-dinheiro class="entrada" inputmode="decimal" /><span class="campo-erro">{{ erros.precoVenda }}</span></span>
      </form>
      <p class="kpi">{{ kpi }}</p>
      <p class="rotulo">INGREDIENTES / FICHA TÉCNICA</p>
      <div class="ingredientes">
        <div v-for="(l, i) in form.linhas" :key="i" class="ingrediente">
          <select v-model="l.insumoId" class="entrada">
            <option v-for="p in opcoes(l.insumoId)" :key="p.id" :value="p.id">{{ p.nome }} ({{ p.categoriaNome ?? 'Insumos' }})</option>
          </select>
          <input v-model="l.qtd" class="entrada" inputmode="decimal" placeholder="Qtd" />
          <span class="sub">{{ unidade(l.insumoId) }}</span>
          <button type="button" class="btn btn-texto" aria-label="Remover ingrediente" @click="form.linhas.splice(i, 1)">✕</button>
        </div>
      </div>
      <span class="campo-erro">{{ erros.ficha }}</span>
      <button type="button" class="btn btn-sec btn-largo" @click="form.linhas.push({ insumoId: insumos[0]?.id ?? '', qtd: '' })">+ ADICIONAR INGREDIENTE</button>
      <template #rodape>
        <button type="button" class="btn" @click="form = null">CANCELAR</button>
        <button type="button" class="btn btn-primario" :disabled="salvando" @click="salvar">SALVAR</button>
      </template>
    </ModalBase>
  </ModalBase>
</template>

<style scoped src="./janela.css"></style>
<style scoped>
.ingredientes {
  height: 200px;
  overflow: auto;
  display: grid;
  gap: 6px;
  align-content: start;
  padding: 8px;
  border: 1px solid var(--cor-linha);
  border-radius: 4px;
  background: color-mix(in srgb, var(--cor-fundo) 55%, var(--cor-painel));
}
.ingrediente {
  display: grid;
  grid-template-columns: minmax(200px, 1fr) 70px 30px 28px;
  gap: 6px;
  align-items: center;
}
</style>
