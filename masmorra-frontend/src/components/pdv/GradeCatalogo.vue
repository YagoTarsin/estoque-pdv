<script setup lang="ts">
import { computed, ref } from 'vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import type { Catalogo, ItemCatalogo } from '@/services/vendas/vendas'
import { moeda } from '@/utils/formatacao'

const props = withDefaults(defineProps<{ catalogo: Catalogo | null; busca?: string; compacto?: boolean; quantidades?: Record<string, number> }>(), { busca: '', compacto: false })
const emit = defineEmits<{ escolher: [item: ItemCatalogo]; diminuir: [item: ItemCatalogo] }>()

const categoria = ref<string | null>(null)

const itens = computed(() => {
  const termo = props.busca.trim().toLowerCase()
  const categorias = new Map((props.catalogo?.categorias ?? []).map((c) => [c.id, c.nome.toLowerCase()]))
  return (props.catalogo?.itens ?? []).filter((i) => {
    if (categoria.value && i.categoriaId !== categoria.value) return false
    if (!termo) return true
    return i.nome.toLowerCase().includes(termo) || (i.categoriaId ? categorias.get(i.categoriaId)?.includes(termo) : false)
  })
})

const chave = (i: ItemCatalogo) => `${i.tipo}:${i.id}`
</script>

<template>
  <div class="grade-catalogo" :class="{ compacto }">
    <div class="pills" role="tablist" aria-label="Categorias">
      <button type="button" class="pill" :class="{ ativa: categoria === null }" @click="categoria = null">Todos os produtos</button>
      <button v-for="c in catalogo?.categorias ?? []" :key="c.id" type="button" class="pill" :class="{ ativa: categoria === c.id }" @click="categoria = c.id">
        {{ c.nome }}
      </button>
    </div>
    <p v-if="catalogo && !itens.length" class="apagado vazio">Nenhum produto encontrado.</p>
    <div class="cards">
      <article v-for="i in itens" :key="chave(i)" class="card-produto" :class="{ indisponivel: !i.disponivel, escolhido: (quantidades?.[chave(i)] ?? 0) > 0 }">
        <button type="button" class="area" :disabled="!i.disponivel" :aria-label="`Adicionar ${i.nome}`" @click="emit('escolher', i)">
          <div class="foto"><FotoItem :chave="i.fotoKey" :alt="i.nome" /></div>
          <span v-if="!i.disponivel" class="selo">{{ i.motivo }}</span>
          <strong class="nome">{{ i.nome }}</strong>
        </button>
        <div class="rodape">
          <span class="preco">{{ moeda(i.precoVenda) }}</span>
          <span v-if="compacto && (quantidades?.[chave(i)] ?? 0) > 0" class="contador">
            <button type="button" class="mais" aria-label="Diminuir" @click="emit('diminuir', i)">−</button>
            <b>{{ quantidades?.[chave(i)] }}</b>
          </span>
          <button type="button" class="mais" :disabled="!i.disponivel" aria-label="Adicionar" @click="emit('escolher', i)">+</button>
        </div>
      </article>
    </div>
  </div>
</template>

<style scoped>
.grade-catalogo {
  display: grid;
  gap: 18px;
  align-content: start;
}
.pills {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  justify-content: center;
}
.pill {
  padding: 10px 20px;
  border-radius: var(--raio-pill);
  border: 1px solid var(--cor-linha);
  background: transparent;
  font-weight: 700;
  font-size: 13px;
  text-transform: uppercase;
  cursor: pointer;
}
.pill.ativa {
  background: var(--cor-destaque);
  border-color: var(--cor-destaque);
  color: var(--cor-destaque-texto);
}
.cards {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 18px;
}
.compacto .cards {
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
  gap: 12px;
}
.card-produto {
  display: flex;
  flex-direction: column;
  padding: 12px;
  background: var(--cor-painel);
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-card);
  transition: border-color var(--transicao);
}
.card-produto:hover {
  border-color: var(--cor-destaque);
}
.card-produto.escolhido {
  border-color: var(--cor-destaque);
}
.area {
  position: relative;
  display: grid;
  gap: 12px;
  padding: 0;
  border: 0;
  background: none;
  text-align: left;
  cursor: pointer;
}
.area:disabled {
  cursor: not-allowed;
}
.foto {
  height: 125px;
}
.compacto .foto {
  height: 80px;
}
.selo {
  position: absolute;
  top: 8px;
  left: 50%;
  transform: translateX(-50%);
  padding: 4px 10px;
  border-radius: var(--raio-pill);
  background: var(--cor-perigo-acao);
  color: var(--cor-perigo-acao-texto);
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
}
.indisponivel .foto,
.indisponivel .nome,
.indisponivel .preco {
  opacity: 0.45;
}
.nome {
  font-size: 13px;
  text-transform: uppercase;
  min-height: 34px;
}
.rodape {
  margin-top: auto;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  padding-top: 10px;
}
.preco {
  color: var(--cor-preco);
  font-weight: 800;
}
.mais {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  border: 0;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-size: 20px;
  font-weight: 800;
  cursor: pointer;
}
.mais:hover:not(:disabled) {
  background: var(--cor-destaque);
  color: var(--cor-destaque-texto);
}
.mais:disabled {
  opacity: 0.3;
  cursor: not-allowed;
}
.contador {
  display: flex;
  align-items: center;
  gap: 6px;
}
.vazio {
  text-align: center;
}
</style>
