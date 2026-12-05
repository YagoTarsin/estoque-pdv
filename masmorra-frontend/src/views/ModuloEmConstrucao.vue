<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'

const rota = useRoute()
const titulo = computed(() => rota.meta.titulo ?? 'Módulo')
</script>

<template>
  <section class="construcao">
    <h1 class="titulo-tela">{{ titulo }}</h1>
    <div class="card aviso">
      <strong>Em construção</strong>
      <p class="apagado">Este módulo está sendo portado do sistema antigo e entra numa das próximas etapas.</p>
    </div>
  </section>
</template>

<style scoped>
.construcao {
  padding: 32px;
  display: grid;
  gap: 24px;
  align-content: start;
}
.aviso {
  padding: 24px;
  max-width: 560px;
}
.aviso p {
  margin: 8px 0 0;
}
</style>
