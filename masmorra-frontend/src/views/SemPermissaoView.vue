<template>
  <section class="vazio">
    <h1 class="titulo-tela">Sem permissão</h1>
    <p class="subtitulo-tela">Seu perfil não tem acesso a esta tela. Peça ao administrador para liberar.</p>
    <RouterLink to="/painel" class="btn">Voltar</RouterLink>
  </section>
</template>

<style scoped>
.vazio {
  padding: 32px;
  display: grid;
  gap: 16px;
  justify-items: start;
}
a.btn {
  text-decoration: none;
}
</style>
