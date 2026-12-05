<script setup lang="ts">
import { ref } from 'vue'

/** Anterior / Próxima com "1–20 de 54". Some quando cabe tudo numa página. */
const props = defineProps<{ pagina: number; paginas: number; de: number; ate: number; total: number; rotulo?: string }>()
const emit = defineEmits<{ 'update:pagina': [n: number] }>()
const raiz = ref<HTMLElement | null>(null)

function ir(n: number) {
  if (n < 1 || n > props.paginas) return
  emit('update:pagina', n)
  // volta ao começo da lista (o componente fica logo abaixo dela)
  const lista = raiz.value?.previousElementSibling as HTMLElement | null
  lista?.scrollIntoView({ block: 'start', behavior: 'smooth' })
}
</script>

<template>
  <nav v-if="paginas > 1" ref="raiz" class="paginacao numeros" :aria-label="rotulo ?? 'Páginas'">
    <button type="button" class="bt" :disabled="pagina <= 1" aria-label="Página anterior" @click="ir(pagina - 1)">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
      <span class="txt">Anterior</span>
    </button>
    <span class="info" aria-live="polite"><b>{{ de }}–{{ ate }}</b> de {{ total }}<small> · página {{ pagina }} de {{ paginas }}</small></span>
    <button type="button" class="bt" :disabled="pagina >= paginas" aria-label="Próxima página" @click="ir(pagina + 1)">
      <span class="txt">Próxima</span>
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M9 5l7 7-7 7" /></svg>
    </button>
  </nav>
</template>

<style scoped>
.paginacao {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 4px 0;
}
.bt {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 42px;
  padding: 0 16px;
  border-radius: 12px;
  font-weight: 600;
}
.bt:disabled {
  opacity: 0.4;
  cursor: default;
}
.info {
  font-size: 14px;
  color: var(--cor-texto-apagado);
  text-align: center;
}
.info b {
  color: var(--cor-texto);
}
@media (max-width: 700px) {
  .bt {
    width: 44px;
    padding: 0;
    justify-content: center;
  }
  .txt,
  .info small {
    display: none;
  }
}
</style>
