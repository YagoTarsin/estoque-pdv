<script setup lang="ts">
import { useAvisoStore } from '@/stores/aviso'

const aviso = useAvisoStore()
</script>

<template>
  <div class="avisos" role="status" aria-live="polite">
    <TransitionGroup name="aviso">
      <button v-for="a in aviso.avisos" :key="a.id" type="button" class="aviso" :class="a.tipo" @click="aviso.fechar(a.id)">
        {{ a.texto }}
      </button>
    </TransitionGroup>
  </div>
</template>

<style scoped>
.avisos {
  position: fixed;
  right: 24px;
  bottom: 24px;
  z-index: 1000;
  display: flex;
  flex-direction: column;
  gap: 8px;
  align-items: flex-end;
}
.aviso {
  padding: 14px 20px;
  border-radius: var(--raio-card);
  border: 1px solid var(--cor-linha);
  background: var(--cor-painel);
  color: var(--cor-texto);
  font-weight: 700;
  box-shadow: 0 8px 24px var(--cor-sombra);
  cursor: pointer;
  max-width: 420px;
  text-align: left;
}
.aviso.sucesso {
  border-left: 4px solid var(--cor-sucesso);
}
.aviso.erro {
  border-left: 4px solid var(--cor-perigo);
}
.aviso.info {
  border-left: 4px solid var(--cor-info);
}
.aviso-enter-active,
.aviso-leave-active {
  transition: opacity var(--transicao), transform var(--transicao);
}
.aviso-enter-from,
.aviso-leave-to {
  opacity: 0;
  transform: translateY(8px);
}
</style>
