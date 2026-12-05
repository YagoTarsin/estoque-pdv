<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import FotoItem from '@/components/comum/FotoItem.vue'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import TutorialSimples from '@/components/comum/TutorialSimples.vue'
import { useTutorial } from '@/composables/useTutorial'
import { estoqueApi, type Produto } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { TUTORIAL_COZINHA } from './tutoriais'

/** Marca quais produtos são de cozinha (centro de custo COZINHA): saem numa segunda comanda, além da geral. */
const emit = defineEmits<{ fechar: [] }>()
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial()
const aviso = useAvisoStore()
const produtos = ref<Produto[]>([])
const carregou = ref(false)
const categoria = ref('')
const busca = ref('')
const salvando = ref<Set<string>>(new Set())

const nomeCategoria = (p: Produto) => p.categoriaNome ?? 'Sem categoria'
const categorias = computed(() => [...new Set(produtos.value.map(nomeCategoria))].sort((a, b) => a.localeCompare(b)))
const naCozinha = computed(() => produtos.value.filter((p) => p.centroCusto === 'COZINHA').length)
const grupos = computed(() => {
  const t = busca.value.trim().toLowerCase()
  const l = produtos.value.filter((p) => (!categoria.value || nomeCategoria(p) === categoria.value) && (!t || p.nome.toLowerCase().includes(t)))
  const m = new Map<string, Produto[]>()
  for (const p of l) m.set(nomeCategoria(p), [...(m.get(nomeCategoria(p)) ?? []), p])
  return [...m.entries()].sort((a, b) => a[0].localeCompare(b[0])).map(([nome, itens]) => ({ nome, itens: itens.sort((a, b) => a.nome.localeCompare(b.nome)) }))
})

async function alternar(p: Produto) {
  const novo = p.centroCusto === 'COZINHA' ? 'BAR' : 'COZINHA'
  salvando.value = new Set(salvando.value).add(p.id)
  try {
    const salvo = await estoqueApi.centroCusto(p.id, novo)
    produtos.value = produtos.value.map((x) => (x.id === p.id ? salvo : x))
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    const s = new Set(salvando.value)
    s.delete(p.id)
    salvando.value = s
  }
}

onMounted(async () => {
  produtos.value = await estoqueApi.produtos({ tipos: ['PRODUTO', 'COMPOSTO'] })
  carregou.value = true
})
</script>

<template>
  <ModalBase titulo="Itens da cozinha" :subtitulo="`${naCozinha} ${naCozinha === 1 ? 'item sai' : 'itens saem'} na comanda da cozinha`" largura="680px" altura="720px" @fechar="emit('fechar')">
    <template #acoes><BotaoAjuda chave="cozinha" rotulo="Como usar os itens da cozinha" @abrir="abrirTutorial" /></template>
    <div class="gerenciador">
      <p class="explica">Ligue os produtos que precisam de preparo: no pedido, eles saem numa comanda separada para a cozinha, além da comanda geral.</p>
      <div class="barra">
        <label class="campo-busca busca">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
          <input v-model="busca" aria-label="Buscar produto" placeholder="Buscar produto" />
        </label>
        <select v-model="categoria" class="entrada filtro" aria-label="Categoria">
          <option value="">Todas as categorias</option>
          <option v-for="c in categorias" :key="c" :value="c">{{ c }}</option>
        </select>
      </div>

      <section v-for="(g, gi) in grupos" :key="g.nome" class="grupo">
        <h3>{{ g.nome }}</h3>
        <ul class="lista-aj">
          <li v-for="(p, pi) in g.itens" :key="p.id" class="linha-aj clicavel" @click="alternar(p)">
            <span class="miniatura"><FotoItem :chave="p.fotoKey" :alt="p.nome" /></span>
            <span class="texto-aj">
              <strong>{{ p.nome }}</strong>
              <small :class="{ cozinha: p.centroCusto === 'COZINHA' }">{{ p.centroCusto === 'COZINHA' ? 'Sai na comanda da cozinha' : 'Só na comanda geral' }}</small>
            </span>
            <label class="so-chave" :data-tutorial="gi === 0 && pi === 0 ? 'coz-chave' : undefined" @click.stop>
              <input type="checkbox" :checked="p.centroCusto === 'COZINHA'" :disabled="salvando.has(p.id)" :aria-label="`${p.nome} é item de cozinha`" @change="alternar(p)" />
              <span class="trilho-chave" aria-hidden="true"><i /></span>
            </label>
          </li>
        </ul>
      </section>
      <div v-if="carregou && !grupos.length" class="vazio-aj"><strong>Nenhum produto encontrado</strong></div>
    </div>

    <template #rodape>
      <button type="button" class="bt bt-primario acao" @click="emit('fechar')">Concluir</button>
    </template>
  </ModalBase>
  <TutorialSimples v-if="tutorialAberto" v-model:passo="passoTutorial" titulo="Itens da cozinha" :passos="TUTORIAL_COZINHA" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
  <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
</template>

<style scoped src="./ajustes.css"></style>
<style scoped>
.filtro {
  flex: 0 0 220px;
  height: 44px;
}
.grupo {
  display: grid;
  gap: 6px;
}
.grupo h3 {
  margin: 4px 4px 0;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.cozinha {
  color: var(--cor-texto) !important;
  font-weight: 600;
}
@media (max-width: 700px) {
  .filtro {
    flex: 1 1 100%;
    order: 3;
  }
}
</style>
