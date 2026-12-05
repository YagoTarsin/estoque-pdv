<script setup lang="ts">
import { onBeforeUnmount, onMounted } from 'vue'
import { prenderVoltar } from '@/utils/voltar'

/**
 * Folha que sobe de baixo no celular (padrão do app do condomínio): fundo escuro, alça, título e X.
 * Fecha tocando fora, no X ou com o "voltar" do aparelho. O conteúdo vem no slot.
 */
defineProps<{ titulo: string; subtitulo?: string }>()
const emit = defineEmits<{ fechar: [] }>()

let soltar: (() => void) | null = null
onMounted(() => (soltar = prenderVoltar(() => emit('fechar'))))
onBeforeUnmount(() => soltar?.())
</script>

<template>
  <Teleport to="body">
    <div class="raiz" @click.self="emit('fechar')">
      <section class="folha" role="dialog" aria-modal="true" :aria-label="titulo">
        <span class="alca" aria-hidden="true" />
        <header>
          <div class="titulos">
            <h2>{{ titulo }}</h2>
            <p v-if="subtitulo">{{ subtitulo }}</p>
          </div>
          <button type="button" class="fechar" aria-label="Fechar" @click="emit('fechar')">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
          </button>
        </header>
        <div class="conteudo"><slot /></div>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.raiz {
  position: fixed;
  inset: 0;
  z-index: 95;
  display: flex;
  align-items: flex-end;
  background: var(--cor-sombra);
}
.folha {
  width: 100%;
  max-height: 85dvh;
  display: flex;
  flex-direction: column;
  padding: 10px 0 calc(14px + env(safe-area-inset-bottom));
  border-radius: 24px 24px 0 0;
  background: var(--cor-painel);
  color: var(--cor-texto);
  animation: subir 200ms ease-out;
}
@keyframes subir {
  from {
    transform: translateY(40px);
    opacity: 0;
  }
}
.alca {
  align-self: center;
  width: 40px;
  height: 4px;
  border-radius: 2px;
  background: var(--cor-linha);
}
header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 20px 8px;
}
.titulos {
  display: grid;
  gap: 3px;
  min-width: 0;
}
h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 700;
}
.titulos p {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.fechar {
  flex: none;
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 12px;
  background: none;
  color: var(--cor-texto);
}
.conteudo {
  min-height: 0;
  overflow-y: auto;
  padding: 6px 12px 0;
}
</style>
