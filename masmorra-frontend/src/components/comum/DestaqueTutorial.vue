<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'

/**
 * Aponta um elemento de verdade da tela (achado por seletor): escurece o resto, recorta o elemento e mostra um balão
 * com a explicação. Usado pelos tutoriais ("Mostrar na tela"). Esc, clique fora ou o botão voltam ao tutorial.
 */
const props = defineProps<{ alvo: string; titulo: string; texto: string }>()
const emit = defineEmits<{ voltar: [] }>()

const caixa = ref<{ top: number; left: number; width: number; height: number } | null>(null)
const balao = ref<HTMLElement | null>(null)
const alturaBalao = ref(160)
const FOLGA = 8

function medir() {
  const el = document.querySelector(props.alvo) as HTMLElement | null
  if (!el) {
    caixa.value = null
    return
  }
  const r = el.getBoundingClientRect()
  caixa.value = { top: r.top - FOLGA, left: r.left - FOLGA, width: r.width + FOLGA * 2, height: r.height + FOLGA * 2 }
  if (balao.value) alturaBalao.value = balao.value.offsetHeight
}

/** Balão abaixo do elemento; se não couber, acima; preso dentro da tela. */
const posBalao = computed(() => {
  const vw = window.innerWidth
  const vh = window.innerHeight
  const largura = Math.min(340, vw - 24)
  if (!caixa.value) return { top: `${vh / 2 - 80}px`, left: `${(vw - largura) / 2}px`, width: `${largura}px` }
  const c = caixa.value
  const abaixo = c.top + c.height + 12
  const top = abaixo + alturaBalao.value < vh - 12 ? abaixo : Math.max(12, c.top - alturaBalao.value - 12)
  const left = Math.min(Math.max(12, c.left + c.width / 2 - largura / 2), vw - largura - 12)
  return { top: `${top}px`, left: `${left}px`, width: `${largura}px` }
})
const setaAcima = computed(() => !!caixa.value && parseFloat(posBalao.value.top) > caixa.value.top)
const setaX = computed(() => (caixa.value ? caixa.value.left + caixa.value.width / 2 - parseFloat(posBalao.value.left) : 0))

function tecla(e: KeyboardEvent) {
  if (e.key === 'Escape') {
    e.stopPropagation()
    emit('voltar')
  }
}
let quadro = 0
function acompanhar() {
  cancelAnimationFrame(quadro)
  quadro = requestAnimationFrame(medir)
}
onMounted(async () => {
  const el = document.querySelector(props.alvo) as HTMLElement | null
  el?.scrollIntoView({ block: 'center', behavior: 'instant' as ScrollBehavior })
  await nextTick()
  medir()
  requestAnimationFrame(medir) // de novo depois do balão ter altura
  window.addEventListener('resize', acompanhar)
  window.addEventListener('scroll', acompanhar, true)
  window.addEventListener('keydown', tecla, true)
  balao.value?.querySelector('button')?.focus()
})
onBeforeUnmount(() => {
  cancelAnimationFrame(quadro)
  window.removeEventListener('resize', acompanhar)
  window.removeEventListener('scroll', acompanhar, true)
  window.removeEventListener('keydown', tecla, true)
})
</script>

<template>
  <Teleport to="body">
    <div class="destaque" @click.self="emit('voltar')">
      <div v-if="caixa" class="buraco" :style="{ top: `${caixa.top}px`, left: `${caixa.left}px`, width: `${caixa.width}px`, height: `${caixa.height}px` }" aria-hidden="true" />
      <div v-else class="veu" aria-hidden="true" @click="emit('voltar')" />
      <div ref="balao" class="balao" role="dialog" aria-modal="true" :aria-label="titulo" :style="posBalao">
        <span v-if="caixa" class="seta" :class="setaAcima ? 'em-cima' : 'em-baixo'" :style="{ left: `${Math.min(Math.max(setaX, 18), 322)}px` }" aria-hidden="true" />
        <strong>{{ titulo }}</strong>
        <p>{{ caixa ? texto : 'Esta parte não está na tela agora.' }}</p>
        <button type="button" class="bt bt-primario" @click="emit('voltar')">Voltar ao tutorial</button>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.destaque {
  position: fixed;
  inset: 0;
  z-index: 300;
}
.buraco {
  position: fixed;
  border-radius: 14px;
  box-shadow: 0 0 0 4px var(--cor-chopp), 0 0 0 9999px var(--cor-veu-destaque);
  pointer-events: none;
  transition: top 0.2s ease, left 0.2s ease, width 0.2s ease, height 0.2s ease;
  animation: pulsa 1.6s ease-in-out infinite;
}
.veu {
  position: fixed;
  inset: 0;
  background: var(--cor-veu-destaque);
}
@keyframes pulsa {
  50% {
    box-shadow: 0 0 0 8px color-mix(in srgb, var(--cor-chopp) 55%, transparent), 0 0 0 9999px var(--cor-veu-destaque);
  }
}
.balao {
  position: fixed;
  display: grid;
  gap: 8px;
  padding: 16px;
  border: 1px solid var(--cor-linha);
  border-radius: 16px;
  background: var(--cor-painel);
  box-shadow: 0 18px 40px var(--cor-sombra);
}
.balao strong {
  font-size: 15px;
}
.balao p {
  margin: 0;
  font-size: 14px;
  line-height: 1.45;
  color: var(--cor-texto-apagado);
}
.balao .bt {
  justify-self: end;
  height: 40px;
  padding: 0 16px;
  border-radius: 10px;
  font-weight: 600;
}
.seta {
  position: absolute;
  width: 14px;
  height: 14px;
  margin-left: -7px;
  background: var(--cor-painel);
  border: 1px solid var(--cor-linha);
  transform: rotate(45deg);
}
.seta.em-cima {
  top: -8px;
  border-right: 0;
  border-bottom: 0;
}
.seta.em-baixo {
  bottom: -8px;
  border-left: 0;
  border-top: 0;
}
@media (prefers-reduced-motion: reduce) {
  .buraco {
    animation: none;
    transition: none;
  }
}
</style>
