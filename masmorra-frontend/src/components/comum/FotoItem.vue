<script setup lang="ts">
import { ref, watch } from 'vue'
import { urlFoto } from '@/services/estoque/estoque'

const props = defineProps<{ chave: string | null | undefined; alt?: string }>()
const falhou = ref(false)
watch(() => props.chave, () => (falhou.value = false))
</script>

<template>
  <img v-if="chave && !falhou" :src="urlFoto(chave)!" :alt="alt ?? ''" class="foto" loading="lazy" @error="falhou = true" />
  <div v-else class="foto sem-foto" role="img" :aria-label="alt ? `${alt} (sem foto)` : 'Sem foto'">
    <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="3" y="5" width="18" height="14" rx="2" /><circle cx="9" cy="10" r="1.6" /><path d="M21 16l-5-5-8 8" /></svg>
  </div>
</template>

<style scoped>
.foto {
  width: 100%;
  height: 100%;
  object-fit: contain;
  border-radius: 6px;
}
.sem-foto {
  display: grid;
  place-items: center;
  color: var(--cor-texto-apagado);
  opacity: 0.5;
}
.sem-foto svg {
  width: min(40%, 40px);
  height: min(40%, 40px);
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
}
</style>
