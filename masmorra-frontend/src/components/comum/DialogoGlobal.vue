<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useDialogoStore } from '@/stores/dialogo'

const dialogo = useDialogoStore()
const d = computed(() => dialogo.fila.at(-1))
const texto = ref('')
const campo = ref<HTMLInputElement | null>(null)
const botaoOk = ref<HTMLButtonElement | null>(null)

watch(
  () => dialogo.fila.at(-1),
  async (d) => {
    texto.value = ''
    await nextTick()
    if (d?.tipo === 'texto') campo.value?.focus()
    else botaoOk.value?.focus()
  },
)

function ok() {
  const d = dialogo.fila.at(-1)
  if (!d) return
  if (d.tipo === 'texto') {
    if (!texto.value.trim()) return
    d.responder(texto.value.trim())
  } else d.responder(true)
}

function cancelar() {
  const d = dialogo.fila.at(-1)
  if (!d) return
  d.responder(d.tipo === 'texto' ? null : false)
}
</script>

<template>
  <div v-if="d" class="veu" @mousedown.self="cancelar" @keydown.esc="cancelar">
    <section class="caixa" role="alertdialog" :aria-label="d.titulo">
      <h2>{{ d.titulo }}</h2>
      <p v-if="d.mensagem" class="mensagem">{{ d.mensagem }}</p>
      <template v-if="d.tipo === 'texto'">
        <label class="rotulo">{{ d.rotulo }}</label>
        <input ref="campo" v-model="texto" class="entrada" :placeholder="d.placeholder" maxlength="60" @keydown.enter.prevent="ok" />
      </template>
      <footer>
        <template v-if="d.tipo === 'confirmar'">
          <button type="button" class="btn" @click="cancelar">Não</button>
          <button ref="botaoOk" type="button" class="btn btn-primario" @click="ok">Sim</button>
        </template>
        <template v-else-if="d.tipo === 'texto'">
          <button type="button" class="btn" @click="cancelar">Cancelar</button>
          <button type="button" class="btn btn-primario" :disabled="!texto.trim()" @click="ok">{{ d.textoOk }}</button>
        </template>
        <button v-else ref="botaoOk" type="button" class="btn btn-primario" @click="ok">OK</button>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.veu {
  position: fixed;
  inset: 0;
  z-index: 120;
  display: grid;
  place-items: center;
  background: var(--cor-sombra);
  padding: 12px;
}
.caixa {
  width: min(420px, 96vw);
  display: grid;
  gap: 14px;
  padding: 22px 24px 18px;
  background: var(--cor-painel);
  border: 1px solid var(--cor-linha);
  border-radius: 8px;
  box-shadow: 0 20px 50px var(--cor-sombra);
}
h2 {
  margin: 0;
  font-size: 16px;
}
.mensagem {
  margin: 0;
  white-space: pre-line;
  color: var(--cor-texto);
  line-height: 1.5;
}
.rotulo {
  font-size: 12px;
  font-weight: 700;
  color: var(--cor-texto-apagado);
}
footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}
footer .btn {
  min-width: 90px;
}
</style>
