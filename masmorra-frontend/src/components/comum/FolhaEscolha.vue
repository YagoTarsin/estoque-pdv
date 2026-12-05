<script setup lang="ts">
import FolhaBase from './FolhaBase.vue'

/** Escolha de uma opção no celular (ex.: categoria do Caixa): folha com a lista, a atual marcada. */
export interface OpcaoFolha {
  id: string
  rotulo: string
  detalhe?: string
}

defineProps<{ titulo: string; subtitulo?: string; opcoes: OpcaoFolha[]; selecionada: string }>()
const emit = defineEmits<{ fechar: []; escolher: [id: string] }>()
</script>

<template>
  <FolhaBase :titulo="titulo" :subtitulo="subtitulo" @fechar="emit('fechar')">
    <div class="lista" role="radiogroup" :aria-label="titulo">
      <button
        v-for="o in opcoes"
        :key="o.id"
        type="button"
        role="radio"
        class="opcao"
        :class="{ ativa: o.id === selecionada }"
        :aria-checked="o.id === selecionada"
        @click="emit('escolher', o.id)"
      >
        <span class="rotulo">{{ o.rotulo }}</span>
        <span v-if="o.detalhe" class="detalhe">{{ o.detalhe }}</span>
        <span class="marca" aria-hidden="true">
          <svg v-if="o.id === selecionada" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
        </span>
      </button>
    </div>
  </FolhaBase>
</template>

<style scoped>
.lista {
  display: grid;
  gap: 4px;
}
.opcao {
  display: flex;
  align-items: center;
  gap: 12px;
  min-height: 56px;
  padding: 0 12px 0 14px;
  border: 0;
  border-radius: 14px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
}
.opcao:active {
  background: var(--cor-painel-2);
}
.opcao.ativa {
  background: var(--cor-painel-2);
}
.rotulo {
  flex: 1;
  min-width: 0;
  font-size: 16px;
  font-weight: 600;
}
.detalhe {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.marca {
  flex: none;
  width: 28px;
  height: 28px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  border: 2px solid var(--cor-linha);
}
.ativa .marca {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
</style>
