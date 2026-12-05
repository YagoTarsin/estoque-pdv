<script setup lang="ts">
import { computed, ref } from 'vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import type { AdicionalPdv, ItemCatalogo } from '@/services/vendas/vendas'
import { moeda } from '@/utils/formatacao'

/** Antes de pôr no pedido um item que tem adicionais: marcar Bacon extra, Dose dupla, Sem gelo... (ou nenhum). */
const props = defineProps<{ item: ItemCatalogo }>()
const emit = defineEmits<{ fechar: []; confirmar: [escolhidos: AdicionalPdv[]] }>()

const marcados = ref<Set<string>>(new Set())
const opcoes = computed(() => props.item.adicionais ?? [])
const total = computed(() => props.item.precoVenda + opcoes.value.filter((a) => marcados.value.has(a.id)).reduce((s, a) => s + a.precoVenda, 0))

function alternar(id: string) {
  const n = new Set(marcados.value)
  if (n.has(id)) n.delete(id)
  else n.add(id)
  marcados.value = n
}
</script>

<template>
  <ModalBase :titulo="item.nome" subtitulo="Escolha os adicionais" largura="420px" @fechar="emit('fechar')">
    <ul class="opcoes numeros">
      <li v-for="a in opcoes" :key="a.id">
        <label class="opcao" :class="{ marcada: marcados.has(a.id) }">
          <input type="checkbox" :checked="marcados.has(a.id)" @change="alternar(a.id)" />
          <span class="caixa" aria-hidden="true"><svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg></span>
          <span class="nome">{{ a.nome }}</span>
          <span class="preco">{{ a.precoVenda > 0 ? `+ ${moeda(a.precoVenda)}` : 'grátis' }}</span>
        </label>
      </li>
    </ul>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" @click="emit('confirmar', opcoes.filter((a) => marcados.has(a.id)))">Adicionar · {{ moeda(total) }}</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.opcoes {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 6px;
}
.opcao {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 52px;
  padding: 0 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
  cursor: pointer;
}
.opcao input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}
.caixa {
  flex: none;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border: 2px solid var(--cor-linha);
  border-radius: 6px;
  color: transparent;
}
.marcada {
  border-color: var(--cor-texto);
}
.marcada .caixa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.opcao:has(input:focus-visible) {
  outline: 2px solid var(--cor-texto);
  outline-offset: 2px;
}
.nome {
  flex: 1;
  font-size: 15px;
  font-weight: 600;
}
.preco {
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.acao {
  min-width: 130px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
</style>
