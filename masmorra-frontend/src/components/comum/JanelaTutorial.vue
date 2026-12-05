<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import ModalBase from './ModalBase.vue'

/**
 * Moldura dos tutoriais ("?" das telas): índice dos passos, barra de progresso no celular, Voltar/Próximo (e setas do
 * teclado) e "Mostrar na tela", que só aparece quando o elemento apontado existe agora na tela. O conteúdo de cada
 * passo vem pelo slot, que recebe o id do passo atual.
 */
export interface Destaque {
  alvo: string
  titulo: string
  texto: string
  /** Aba que a tela precisa mostrar para o elemento existir (a tela decide o que fazer com isso). */
  aba?: string
}
export interface PassoTutorial {
  id: string
  titulo: string
  destaque?: Destaque
}
const props = withDefaults(defineProps<{ titulo: string; passos: PassoTutorial[]; passo: number; largura?: string }>(), { largura: '900px' })
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()

const atual = computed(() => props.passos[props.passo] ?? props.passos[0])
const ultimo = computed(() => props.passo === props.passos.length - 1)
function ir(n: number) {
  if (n >= 0 && n < props.passos.length) emit('update:passo', n)
}

// sem aba: o elemento precisa estar na tela agora; com aba: a tela troca de aba antes, então basta a aba existir
const temAlvo = ref(false)
watch(atual, async (p) => {
  await nextTick()
  temAlvo.value = !!p.destaque && (!!p.destaque.aba || !!document.querySelector(p.destaque.alvo))
}, { immediate: true })

function tecla(e: KeyboardEvent) {
  const el = e.target as HTMLElement | null
  if (el && ['INPUT', 'SELECT', 'TEXTAREA'].includes(el.tagName)) return
  if (e.key === 'ArrowRight') ir(props.passo + 1)
  if (e.key === 'ArrowLeft') ir(props.passo - 1)
}
onMounted(() => window.addEventListener('keydown', tecla))
onBeforeUnmount(() => window.removeEventListener('keydown', tecla))
</script>

<template>
  <ModalBase :titulo="titulo" :subtitulo="`Passo ${passo + 1} de ${passos.length} · ${atual.titulo}`" :largura="largura" @fechar="emit('fechar')">
    <div class="tutorial">
      <nav class="indice" aria-label="Passos do tutorial">
        <button v-for="(p, i) in passos" :key="p.id" type="button" :class="{ ativo: i === passo, feito: i < passo }" :aria-current="i === passo ? 'step' : undefined" @click="ir(i)">
          <span class="n">{{ i < passo ? '✓' : i + 1 }}</span>{{ p.titulo }}
        </button>
      </nav>
      <div class="progresso" aria-hidden="true"><span :style="{ width: `${((passo + 1) / passos.length) * 100}%` }" /></div>
      <section class="conteudo" aria-live="polite">
        <slot :id="atual.id" />
      </section>
    </div>

    <template #rodape>
      <button v-if="atual.destaque" type="button" class="bt acao mostrar" :disabled="!temAlvo" :title="temAlvo ? undefined : 'Essa parte não está na tela agora'" @click="emit('mostrar', atual.destaque!)">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="3" /><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z" /></svg>
        Mostrar na tela
      </button>
      <span class="espaco" />
      <button type="button" class="bt acao" :disabled="passo === 0" @click="ir(passo - 1)">Voltar</button>
      <button v-if="!ultimo" type="button" class="bt bt-primario acao" @click="ir(passo + 1)">Próximo</button>
      <button v-else type="button" class="bt bt-primario acao" @click="emit('fechar')">Concluir</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.tutorial {
  display: grid;
  grid-template-columns: 210px minmax(0, 1fr);
  gap: 24px;
  min-height: 430px;
}
.indice {
  display: grid;
  align-content: start;
  gap: 2px;
  padding-right: 16px;
  border-right: 1px solid var(--cor-linha);
}
.indice button {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 38px;
  padding: 0 10px;
  border: 0;
  border-radius: 10px;
  background: none;
  color: var(--cor-texto-apagado);
  font-family: inherit;
  font-size: 13.5px;
  text-align: left;
  cursor: pointer;
}
.indice button:hover {
  background: var(--cor-painel-2);
}
.indice .n {
  flex: none;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: var(--cor-painel-2);
  font-size: 11.5px;
  font-weight: 700;
}
.indice .ativo {
  color: var(--cor-texto);
  font-weight: 600;
  background: var(--cor-painel-2);
}
.indice .ativo .n {
  background: var(--cor-chopp);
  color: var(--cor-fundo);
}
.indice .feito .n {
  color: var(--cor-chopp);
}
.progresso {
  display: none;
}
.conteudo {
  display: grid;
  align-content: start;
  gap: 14px;
  min-width: 0;
}
.acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
.mostrar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-width: 0;
  padding: 0 16px;
}
.espaco {
  flex: 1;
}
@media (max-width: 760px) {
  .tutorial {
    grid-template-columns: minmax(0, 1fr);
    gap: 14px;
    min-height: 0;
  }
  .indice {
    display: none;
  }
  .progresso {
    display: block;
    height: 4px;
    border-radius: 999px;
    background: var(--cor-painel-2);
    overflow: hidden;
  }
  .progresso span {
    display: block;
    height: 100%;
    background: var(--cor-chopp);
    transition: width 0.2s ease;
  }
  .acao {
    min-width: 0;
    flex: 1;
  }
  .mostrar {
    flex: none;
    width: 46px;
    padding: 0;
    font-size: 0;
  }
}
@media (prefers-reduced-motion: reduce) {
  .progresso span {
    transition: none;
  }
}
</style>
