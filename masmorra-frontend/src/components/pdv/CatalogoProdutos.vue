<script setup lang="ts">
import { computed, ref } from 'vue'
import FolhaEscolha from '@/components/comum/FolhaEscolha.vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import Paginacao from '@/components/comum/Paginacao.vue'
import EscolhaAdicionais from './EscolhaAdicionais.vue'
import { useCelular } from '@/composables/useCelular'
import { usePaginacao } from '@/composables/usePaginacao'
import { chaveItem, comAdicionais, type Catalogo, type ItemCatalogo } from '@/services/vendas/vendas'
import { moeda } from '@/utils/formatacao'

/**
 * Catálogo de produtos do Caixa e das Contas: categorias + grade de cartões com foto.
 * Computador: categorias numa barra que quebra linha; "Todos" ou várias categorias marcadas ao mesmo tempo.
 * Celular: categorias numa folha (uma por vez), 2 colunas e −/+ no próprio cartão.
 * A busca vem de fora (o campo fica no cabeçalho de cada tela); as quantidades também (pedido do Caixa ou pedido novo da conta).
 */
const props = defineProps<{ catalogo: Catalogo | null; busca: string; quantidades: Record<string, number>; podeAdicionar: boolean }>()
const emit = defineEmits<{ adicionar: [item: ItemCatalogo]; diminuir: [item: ItemCatalogo] }>()

const celular = useCelular()
/** Categorias marcadas; vazio = "Todos". */
const marcadas = ref<Set<string>>(new Set())
const folhaCategorias = ref(false)

const quantidade = (i: ItemCatalogo) => props.quantidades[chaveItem(i)] ?? 0

const categorias = computed(() => {
  const itens = props.catalogo?.itens ?? []
  return [
    { id: null as string | null, nome: 'Todos', qtd: itens.length },
    ...(props.catalogo?.categorias ?? []).map((c) => ({ id: c.id as string | null, nome: c.nome, qtd: itens.filter((i) => i.categoriaId === c.id).length })).filter((c) => c.qtd > 0),
  ]
})
const categoriaAtual = computed(() => {
  const ids = [...marcadas.value]
  if (ids.length === 1) return categorias.value.find((c) => c.id === ids[0]) ?? categorias.value[0]
  if (ids.length > 1) return { id: null, nome: `${ids.length} categorias`, qtd: produtos.value.length }
  return categorias.value[0]
})
const selecionadaNaFolha = computed(() => (marcadas.value.size === 0 ? '' : marcadas.value.size === 1 ? [...marcadas.value][0] : '__varias'))
const opcoesCategorias = computed(() => categorias.value.map((c) => ({ id: c.id ?? '', rotulo: c.nome, detalhe: `${c.qtd} ${c.qtd === 1 ? 'produto' : 'produtos'}` })))
const produtos = computed(() => {
  const termo = props.busca.trim().toLowerCase()
  return (props.catalogo?.itens ?? []).filter((i) => (termo ? i.nome.toLowerCase().includes(termo) : !marcadas.value.size || (i.categoriaId !== null && marcadas.value.has(i.categoriaId))))
})

// 20 por página; muda de categoria ou busca → volta para a primeira
const pag = usePaginacao(produtos, [() => props.busca, marcadas])

/** "Todos" limpa a seleção; qualquer outra entra ou sai da seleção (sem nenhuma, volta a "Todos"). */
function alternarCategoria(id: string | null) {
  if (id === null) {
    marcadas.value = new Set()
    return
  }
  const nova = new Set(marcadas.value)
  if (nova.has(id)) nova.delete(id)
  else nova.add(id)
  marcadas.value = nova
}
const estaMarcada = (id: string | null) => (id === null ? marcadas.value.size === 0 : marcadas.value.has(id))
function escolherCategoria(id: string) {
  marcadas.value = id ? new Set([id]) : new Set()
  folhaCategorias.value = false
}
/** Item com adicionais: primeiro escolhe as opções (Bacon extra, Sem gelo...), depois entra no pedido. */
const escolhendo = ref<ItemCatalogo | null>(null)
function adicionar(i: ItemCatalogo) {
  if (!i.disponivel || !props.podeAdicionar) return
  if (i.adicionais?.length) escolhendo.value = i
  else emit('adicionar', i)
}
</script>

<template>
  <div class="catalogo-produtos">
    <button v-if="!busca && celular" type="button" class="filtro-categoria" aria-haspopup="dialog" :aria-expanded="folhaCategorias" @click="folhaCategorias = true">
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round" aria-hidden="true"><rect x="4" y="4" width="6.5" height="6.5" rx="1.5" /><rect x="13.5" y="4" width="6.5" height="6.5" rx="1.5" /><rect x="4" y="13.5" width="6.5" height="6.5" rx="1.5" /><rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.5" /></svg>
      <span class="cat-nome">{{ categoriaAtual?.nome }}</span>
      <span class="cat-qtd">{{ categoriaAtual?.qtd }} {{ categoriaAtual?.qtd === 1 ? 'produto' : 'produtos' }}</span>
      <svg class="cat-seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M6 9l6 6 6-6" /></svg>
    </button>
    <div v-else-if="!busca" class="categorias" role="group" aria-label="Filtrar por categoria (pode marcar várias)">
      <button v-for="c in categorias" :key="c.id ?? 'todos'" type="button" class="aba" :class="{ ativa: estaMarcada(c.id) }" :aria-pressed="estaMarcada(c.id)" @click="alternarCategoria(c.id)">
        <svg v-if="estaMarcada(c.id) && c.id !== null" class="marca" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
        {{ c.nome }}
        <span class="qtd">{{ c.qtd }}</span>
      </button>
    </div>
    <p v-else class="resultado">{{ produtos.length }} resultado{{ produtos.length === 1 ? '' : 's' }} para “{{ busca }}”</p>

    <div class="grade">
      <div v-for="i in pag.itens.value" :key="chaveItem(i)" class="produto" :class="{ escolhido: quantidade(i) > 0, indisponivel: !i.disponivel }">
        <!-- o cartão inteiro adiciona; o −/+ do celular fica por cima -->
        <button type="button" class="toque" :disabled="!i.disponivel || !podeAdicionar" :aria-label="`Adicionar ${i.nome}`" @click="adicionar(i)" />
        <span class="foto-card">
          <FotoItem :chave="i.fotoKey" :alt="i.nome" />
          <span v-if="quantidade(i) > 0" class="contador">{{ quantidade(i) }}</span>
          <span v-if="!i.disponivel" class="selo">{{ i.motivo === 'ESGOTADO' ? 'Esgotado' : i.motivo === 'SEM CHOPP' ? 'Sem chopp' : 'Sem insumo' }}</span>
          <span v-else-if="i.restam != null && i.restam <= 5" class="restam">{{ i.restam === 1 ? 'Resta 1' : `Restam ${i.restam}` }}</span>
        </span>
        <span class="nome">{{ i.nome }}</span>
        <span class="rodape" :class="{ 'com-passo': celular && quantidade(i) > 0 }">
          <span class="preco">{{ moeda(i.precoVenda) }}</span>
          <span v-if="celular && quantidade(i) > 0" class="passo-card">
            <button type="button" :aria-label="`Diminuir ${i.nome}`" @click="emit('diminuir', i)">−</button>
            <b>{{ quantidade(i) }}</b>
            <button type="button" :aria-label="`Aumentar ${i.nome}`" @click="adicionar(i)">+</button>
          </span>
          <span v-else class="mais" aria-hidden="true"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2"><path d="M12 5v14M5 12h14" /></svg></span>
        </span>
      </div>
    </div>
    <Paginacao v-model:pagina="pag.pagina.value" :paginas="pag.paginas.value" :de="pag.de.value" :ate="pag.ate.value" :total="pag.total.value" rotulo="Páginas de produtos" />
    <p v-if="catalogo && !produtos.length" class="resultado">Nenhum produto encontrado.</p>

    <EscolhaAdicionais
      v-if="escolhendo"
      :item="escolhendo"
      @fechar="escolhendo = null"
      @confirmar="(e) => { emit('adicionar', comAdicionais(escolhendo!, e)); escolhendo = null }"
    />
    <FolhaEscolha
      v-if="folhaCategorias"
      titulo="Categorias"
      subtitulo="Mostrar só os produtos de"
      :opcoes="opcoesCategorias"
      :selecionada="selecionadaNaFolha"
      @fechar="folhaCategorias = false"
      @escolher="escolherCategoria"
    />
  </div>
</template>

<style scoped>
.catalogo-produtos {
  display: flex;
  flex-direction: column;
  gap: 22px;
}
/* categorias: um quadro só, centralizado na área do catálogo, com as categorias centralizadas dentro dele.
   As marcadas ficam preenchidas (com ✓). Ao chegar na borda, as seguintes descem para a linha de baixo
   (também centralizadas) e o quadro cresce para baixo. */
.categorias {
  align-self: center;
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 2px;
  max-width: 100%;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: calc(var(--raio-m) + 2px);
  background: var(--cor-painel);
}
.aba {
  flex: none;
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
  transition: background-color var(--transicao), color var(--transicao);
}
.aba:hover:not(.ativa) {
  background: var(--cor-painel-2);
  color: var(--cor-texto);
}
.aba:focus-visible {
  outline: 2px solid var(--cor-texto);
  outline-offset: -2px;
}
.aba .marca {
  margin-left: -4px;
}
.aba .qtd {
  min-width: 22px;
  height: 20px;
  padding: 0 6px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--cor-painel-2);
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.aba.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.aba.ativa .qtd {
  background: color-mix(in srgb, var(--cor-fundo) 16%, transparent);
  color: var(--cor-fundo);
}
.resultado {
  margin: 0;
  color: var(--cor-texto-apagado);
}
.grade {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(176px, 1fr));
  gap: 14px;
}
.produto {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 10px 10px 12px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  color: var(--cor-texto);
  text-align: left;
  transition: border-color var(--transicao), transform var(--transicao);
}
.produto:hover:not(.indisponivel) {
  border-color: var(--cor-texto-apagado);
  transform: translateY(-1px);
}
.produto.escolhido,
.produto.escolhido:hover:not(.indisponivel) {
  border-color: var(--cor-destaque);
}
.produto:has(.toque:focus-visible) {
  outline: 2px solid var(--cor-texto);
  outline-offset: 2px;
}
.produto:active:not(.indisponivel) {
  transform: scale(0.98);
}
.toque {
  position: absolute;
  inset: 0;
  z-index: 1;
  border: 0;
  border-radius: inherit;
  background: none;
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
}
.toque:focus {
  outline: none;
}
.toque:disabled {
  cursor: not-allowed;
}
.foto-card {
  position: relative;
  display: block;
  height: 120px;
  padding: 8px;
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
}
.indisponivel .foto-card :deep(.foto),
.indisponivel .nome,
.indisponivel .preco {
  opacity: 0.4;
}
.contador {
  position: absolute;
  top: 8px;
  right: 8px;
  min-width: 26px;
  height: 26px;
  padding: 0 6px;
  border-radius: 13px;
  background: var(--cor-destaque);
  color: var(--cor-destaque-texto);
  font-size: 13px;
  font-weight: 700;
  display: grid;
  place-items: center;
}
.selo {
  position: absolute;
  left: 8px;
  top: 8px;
  padding: 3px 8px;
  border-radius: 8px;
  background: var(--cor-painel);
  color: var(--cor-perigo);
  font-size: 12px;
  font-weight: 600;
}
.restam {
  position: absolute;
  left: 8px;
  top: 8px;
  padding: 3px 8px;
  border-radius: 8px;
  background: var(--cor-painel);
  color: var(--cor-alerta);
  font-size: 12px;
  font-weight: 700;
}
.nome {
  min-height: 36px;
  font-size: 14px;
  font-weight: 600;
  line-height: 1.3;
}
.rodape {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.preco {
  font-size: 15px;
  font-weight: 600;
  color: var(--cor-preco);
}
.mais {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: var(--cor-painel-2);
  display: grid;
  place-items: center;
}
.indisponivel .mais {
  visibility: hidden;
}
.passo-card {
  position: relative;
  z-index: 2;
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 2px;
  border-radius: 10px;
  background: var(--cor-painel-2);
}
.passo-card button {
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto);
  font-size: 18px;
}
.passo-card button:active {
  background: var(--cor-linha);
}
.passo-card b {
  min-width: 18px;
  text-align: center;
  font-size: 14px;
}
.filtro-categoria {
  display: none;
}

@media (max-width: 700px) {
  .catalogo-produtos {
    gap: 14px;
  }
  .filtro-categoria {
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
  .filtro-categoria:active {
    background: var(--cor-painel-2);
  }
  .cat-nome {
    flex: 1;
    min-width: 0;
    font-size: 15px;
    font-weight: 600;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .cat-qtd {
    font-size: 13px;
    color: var(--cor-texto-apagado);
  }
  .cat-seta {
    flex: none;
    color: var(--cor-texto-apagado);
  }
  .grade {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
  .produto {
    gap: 8px;
    padding: 8px 8px 10px;
  }
  .foto-card {
    height: 108px;
  }
  .nome {
    min-height: 34px;
    font-size: 13px;
  }
  .preco {
    font-size: 14px;
  }
  /* com o item no pedido, o preço fica em cima e o −/+ ocupa a largura toda embaixo */
  .rodape.com-passo {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }
  .com-passo .passo-card {
    justify-content: space-between;
    padding: 3px;
  }
  .com-passo .passo-card button {
    width: 40px;
    height: 34px;
    font-size: 20px;
  }
  .com-passo .passo-card b {
    font-size: 15px;
  }
}
</style>
