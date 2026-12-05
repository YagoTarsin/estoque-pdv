<script lang="ts">
/** Janelas abertas umas sobre as outras: o Esc fecha só a de cima. */
const pilha: symbol[] = []
</script>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { ehCelular } from '@/composables/useCelular'
import { prenderVoltar } from '@/utils/voltar'

const props = withDefaults(defineProps<{ titulo: string; subtitulo?: string; largura?: string; altura?: string }>(), { largura: '520px', altura: undefined, subtitulo: undefined })
const emit = defineEmits<{ fechar: [] }>()
const eu = Symbol('modal')
const janela = ref<HTMLElement | null>(null)
/** No celular: janela larga vira tela cheia; janela pequena vira folha que sobe de baixo. */
const cheia = computed(() => (parseInt(props.largura, 10) || 0) >= 560)
let soltarVoltar: (() => void) | null = null

function tecla(e: KeyboardEvent) {
  if (e.key === 'Escape' && pilha.at(-1) === eu && !document.querySelector('[role=alertdialog]')) emit('fechar')
}
onMounted(async () => {
  pilha.push(eu)
  window.addEventListener('keydown', tecla)
  // no celular o teclado virtual cobriria a janela: não foca sozinho, e o "voltar" do aparelho fecha a janela
  if (ehCelular()) {
    soltarVoltar = prenderVoltar(() => emit('fechar'))
    return
  }
  // o atributo autofocus não vale para elementos criados depois da página: foca aqui o campo marcado (ou o primeiro)
  await nextTick()
  const alvo = janela.value?.querySelector<HTMLElement>('[autofocus]') ?? janela.value?.querySelector<HTMLElement>('.corpo input:not([type=checkbox]):not([type=hidden]), .corpo select')
  alvo?.focus()
})
onBeforeUnmount(() => {
  pilha.splice(pilha.indexOf(eu), 1)
  window.removeEventListener('keydown', tecla)
  soltarVoltar?.()
})
</script>

<template>
  <!-- no <body>: dentro da barra lateral (position: sticky) a janela ficava por baixo do conteúdo da tela -->
  <Teleport to="body">
  <div class="veu" @mousedown.self="emit('fechar')">
    <section ref="janela" class="modal" :class="cheia ? 'cheia' : 'folha'" role="dialog" aria-modal="true" :aria-label="titulo" :style="{ width: `min(${largura}, 96vw)`, height: altura ? `min(${altura}, 94vh)` : undefined }">
      <header class="cabecalho">
        <div class="titulos">
          <h2>{{ titulo }}</h2>
          <p v-if="subtitulo">{{ subtitulo }}</p>
        </div>
        <slot name="acoes" />
        <button type="button" class="fechar" aria-label="Fechar" @click="emit('fechar')">
          <svg class="x" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
          <svg class="seta" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
        </button>
      </header>
      <div class="corpo"><slot /></div>
      <footer v-if="$slots.rodape" class="rodape"><slot name="rodape" /></footer>
    </section>
  </div>
  </Teleport>
</template>

<style scoped>
.veu {
  position: fixed;
  inset: 0;
  z-index: 90;
  display: grid;
  place-items: center;
  background: var(--cor-sombra);
  padding: 12px;
}
.veu {
  backdrop-filter: blur(2px);
}
.modal {
  max-height: 94vh;
  display: flex;
  flex-direction: column;
  background: var(--cor-painel);
  border: 1px solid var(--cor-linha);
  border-radius: 20px;
  box-shadow: 0 24px 64px var(--cor-sombra);
}
.cabecalho {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 20px 24px 18px;
  border-bottom: 1px solid var(--cor-linha);
}
.titulos {
  flex: 1;
  display: grid;
  gap: 3px;
  min-width: 0;
}
.cabecalho h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: -0.01em;
}
.titulos p {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.fechar {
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
.fechar:hover {
  color: var(--cor-texto);
}
.corpo {
  flex: 1;
  min-height: 0;
  padding: 20px 24px;
  overflow: auto;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.corpo > :deep(*) {
  flex-shrink: 0;
}
.rodape {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding: 16px 24px 20px;
  border-top: 1px solid var(--cor-linha);
  flex-wrap: wrap;
}
.seta {
  display: none;
}

/* celular */
@media (max-width: 700px) {
  .veu {
    padding: 0;
    backdrop-filter: none;
  }
  .modal {
    max-width: 100vw;
    border: 0;
    box-shadow: none;
  }
  /* janela grande: ocupa a tela toda, com "voltar" à esquerda do título */
  .modal.cheia {
    width: 100vw !important;
    height: 100dvh !important;
    max-height: none;
    border-radius: 0;
    background: var(--cor-fundo);
  }
  .cheia .cabecalho {
    justify-content: flex-start;
    padding: calc(12px + env(safe-area-inset-top)) 16px 12px;
  }
  .cheia .fechar {
    order: -1;
    width: 44px;
    height: 44px;
    border-radius: 14px;
    color: var(--cor-texto);
  }
  .cheia .x {
    display: none;
  }
  .cheia .seta {
    display: block;
  }
  /* janela pequena: folha que sobe de baixo */
  .veu:has(.folha) {
    place-items: end stretch;
  }
  .modal.folha {
    width: 100vw !important;
    max-height: 92dvh;
    border-radius: 22px 22px 0 0;
  }
  .cabecalho {
    padding: 16px 16px 14px;
  }
  .corpo {
    padding: 16px;
  }
  .rodape {
    display: grid;
    grid-auto-flow: column;
    grid-auto-columns: minmax(0, 1fr);
    padding: 12px 16px calc(14px + env(safe-area-inset-bottom));
  }
  .rodape > :deep(*) {
    min-height: 50px;
  }
}
</style>
