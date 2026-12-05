<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'

defineProps<{ titulo: string }>()
const emit = defineEmits<{ fechar: [] }>()

function tecla(e: KeyboardEvent) {
  if (e.key === 'Escape') emit('fechar')
}
onMounted(() => window.addEventListener('keydown', tecla))
onBeforeUnmount(() => window.removeEventListener('keydown', tecla))
</script>

<template>
  <div class="veu" @click.self="emit('fechar')">
    <aside class="painel" role="dialog" aria-modal="true" :aria-label="titulo">
      <header class="cabecalho">
        <h2>{{ titulo }}</h2>
        <button type="button" class="btn btn-texto" aria-label="Fechar" @click="emit('fechar')">✕</button>
      </header>
      <div class="corpo"><slot /></div>
      <footer class="rodape"><slot name="rodape" /></footer>
    </aside>
  </div>
</template>

<style scoped>
.veu {
  position: fixed;
  inset: 0;
  z-index: 80;
  background: var(--cor-sombra);
  display: flex;
  justify-content: flex-end;
}
.painel {
  width: min(520px, 100vw);
  height: 100%;
  display: flex;
  flex-direction: column;
  background: var(--cor-painel);
  border-left: 1px solid var(--cor-linha);
}
.cabecalho {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 16px 20px;
  border-bottom: 1px solid var(--cor-linha);
}
.cabecalho h2 {
  margin: 0;
  font-size: 16px;
  text-transform: uppercase;
}
.corpo {
  flex: 1;
  overflow: auto;
  padding: 20px;
  display: grid;
  gap: 14px;
  align-content: start;
}
.rodape {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding: 16px 20px;
  border-top: 1px solid var(--cor-linha);
}
</style>
