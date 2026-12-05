<script setup lang="ts">
import Trilho from '@/components/painel/Trilho.vue'
</script>

<template>
  <div class="painel">
    <aside class="coluna">
      <Trilho />
    </aside>
    <main class="conteudo">
      <RouterView />
    </main>
  </div>
</template>

<style scoped>
.painel {
  display: grid;
  grid-template-columns: var(--largura-trilho) 1fr;
  height: 100%;
}
.coluna {
  height: 100vh;
  position: sticky;
  top: 0;
  z-index: 20;
}
.conteudo {
  min-width: 0;
  height: 100vh;
  overflow: auto;
}
@media (max-width: 700px) {
  .painel {
    grid-template-columns: 1fr;
  }
  /* no celular o trilho vira barra inferior fixa */
  .coluna {
    position: fixed;
    inset: auto 0 0 0;
    height: auto;
    z-index: 40;
  }
  .conteudo {
    height: auto;
    min-height: 100vh;
    padding-bottom: calc(var(--altura-barra-celular) + env(safe-area-inset-bottom));
  }
}
</style>
