<script setup lang="ts">
import { ref } from 'vue'

/**
 * O "?" que abre o tutorial de uma tela ou janela. Até a pessoa abrir pela primeira vez, mostra um pontinho
 * (lembrado neste navegador pela chave). Pequeno (36px) para o cabeçalho das janelas; `grande` (44px) no topo das telas.
 */
const props = defineProps<{ chave: string; rotulo: string; grande?: boolean }>()
const emit = defineEmits<{ abrir: [] }>()

const nunca = ref(false)
try {
  nunca.value = localStorage.getItem(`masmorra.tutorial.${props.chave}`) !== '1'
} catch {
  nunca.value = false
}
function abrir() {
  nunca.value = false
  try {
    localStorage.setItem(`masmorra.tutorial.${props.chave}`, '1')
  } catch {
    /* navegador sem armazenamento: só não lembra */
  }
  emit('abrir')
}
</script>

<template>
  <button type="button" class="ajuda" :class="{ grande, 'nao-visto': nunca }" :aria-label="`${rotulo} (tutorial)`" :title="rotulo" @click="abrir">
    <svg :width="grande ? 20 : 18" :height="grande ? 20 : 18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M9.6 9.3a2.5 2.5 0 0 1 4.8.9c0 1.7-2.4 2.2-2.4 3.6" /><path d="M12 17.2v.01" /></svg>
  </button>
</template>

<style scoped>
.ajuda {
  position: relative;
  flex: none;
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 50%;
  background: var(--cor-painel-2);
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.ajuda:hover {
  color: var(--cor-texto);
}
.ajuda.grande {
  width: 44px;
  height: 44px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel);
}
.nao-visto::after {
  content: '';
  position: absolute;
  top: 4px;
  right: 4px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--cor-chopp);
  box-shadow: 0 0 0 2px var(--cor-painel);
}
.grande.nao-visto::after {
  top: 7px;
  right: 7px;
}
@media (max-width: 700px) {
  .ajuda {
    width: 44px;
    height: 44px;
    border-radius: 14px;
  }
}
</style>
