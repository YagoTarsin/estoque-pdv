<script lang="ts">
/** Áreas de foto abertas, da mais antiga para a mais nova (compartilhado entre todas). */
const pilha: symbol[] = []
</script>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useCelular } from '@/composables/useCelular'
import { urlFoto } from '@/services/estoque/estoque'

/**
 * Área de foto: clique para escolher, arraste um arquivo para cá ou cole (Ctrl+V) uma imagem copiada
 * (print, imagem copiada do navegador…). Mostra a foto atual (`chave`) ou a escolhida.
 * Só emite o arquivo: quem usa decide quando enviar.
 */
const props = withDefaults(defineProps<{ chave?: string | null; carregando?: boolean; removivel?: boolean; altura?: string }>(), {
  chave: null,
  carregando: false,
  removivel: false,
  altura: '180px',
})
const emit = defineEmits<{ escolhido: [arquivo: File]; remover: [] }>()
const celular = useCelular()

const entrada = ref<HTMLInputElement | null>(null)
const previa = ref<string | null>(urlFoto(props.chave))
const arrastando = ref(false)
const recusado = ref('')
let urlLocal: string | null = null

watch(
  () => props.chave,
  (c) => {
    if (urlLocal && c === null) {
      URL.revokeObjectURL(urlLocal)
      urlLocal = null
    }
    if (!urlLocal || c) previa.value = urlFoto(c) ?? previa.value
    if (!c && !urlLocal) previa.value = null
  },
)

const TIPOS = /^image\/(png|jpe?g|webp|gif|bmp)$/

function usar(arquivo: File | undefined | null) {
  recusado.value = ''
  if (!arquivo) return
  if (!TIPOS.test(arquivo.type)) {
    recusado.value = 'Use uma imagem PNG, JPG ou WEBP.'
    return
  }
  if (urlLocal) URL.revokeObjectURL(urlLocal)
  urlLocal = URL.createObjectURL(arquivo)
  previa.value = urlLocal
  emit('escolhido', arquivo)
}

function soltar(e: DragEvent) {
  arrastando.value = false
  usar(e.dataTransfer?.files?.[0])
}

function remover() {
  if (urlLocal) URL.revokeObjectURL(urlLocal)
  urlLocal = null
  previa.value = null
  emit('remover')
}

/* Ctrl+V: só a área aberta por último recebe a imagem colada (janelas por cima de janelas). */
const eu = Symbol('imagem')
function aoColar(e: ClipboardEvent) {
  if (pilha[pilha.length - 1] !== eu) return
  const item = [...(e.clipboardData?.items ?? [])].find((i) => i.kind === 'file' && i.type.startsWith('image/'))
  if (!item) return // texto colado num campo segue normal
  e.preventDefault()
  const arq = item.getAsFile()
  // imagem colada vem sem nome: dá um, para o envio
  usar(arq ? new File([arq], `colada.${arq.type.split('/')[1] || 'png'}`, { type: arq.type }) : null)
}
onMounted(() => {
  pilha.push(eu)
  document.addEventListener('paste', aoColar)
})
onBeforeUnmount(() => {
  pilha.splice(pilha.indexOf(eu), 1)
  document.removeEventListener('paste', aoColar)
  if (urlLocal) URL.revokeObjectURL(urlLocal)
})
</script>

<template>
  <div class="imagem-drop">
    <button
      type="button"
      class="area"
      :class="{ arrastando, com: !!previa }"
      :style="{ height: altura }"
      aria-label="Escolher foto: clique, arraste uma imagem ou cole com Ctrl+V"
      @click="entrada?.click()"
      @dragover.prevent="arrastando = true"
      @dragleave="arrastando = false"
      @drop.prevent="soltar"
    >
      <img v-if="previa" :src="previa" alt="" />
      <span v-else class="vazio">
        <svg width="34" height="34" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="3" y="4" width="18" height="16" rx="3" /><circle cx="9" cy="10" r="1.8" /><path d="M21 16l-5-5-8 9" /></svg>
        <strong>Adicionar foto</strong>
        <small v-if="celular">Toque para tirar ou escolher uma foto</small>
        <small v-else>Clique, arraste a imagem<br />ou cole com Ctrl+V</small>
      </span>
      <span v-if="carregando" class="carregando">Enviando…</span>
      <span v-else-if="arrastando" class="carregando">Solte a imagem aqui</span>
    </button>
    <div v-if="previa" class="acoes">
      <button type="button" class="link" @click="entrada?.click()">Trocar</button>
      <button v-if="removivel" type="button" class="link perigo" @click="remover">Remover</button>
      <span v-if="!celular" class="dica">ou cole (Ctrl+V)</span>
    </div>
    <p v-if="recusado" class="erro">{{ recusado }}</p>
    <input ref="entrada" type="file" accept="image/png,image/jpeg,image/webp" hidden @change="usar(($event.target as HTMLInputElement).files?.[0]); ($event.target as HTMLInputElement).value = ''" />
  </div>
</template>

<style scoped>
.imagem-drop {
  display: grid;
  gap: 8px;
  width: 100%;
}
.area {
  position: relative;
  width: 100%;
  display: grid;
  place-items: center;
  padding: 10px;
  border: 1.5px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel-2);
  color: var(--cor-texto-apagado);
  font-family: inherit;
  cursor: pointer;
  overflow: hidden;
  transition: border-color var(--transicao), background-color var(--transicao);
}
.area.com {
  border-style: solid;
}
.area:hover,
.area:focus-visible,
.arrastando {
  border-color: var(--cor-texto-apagado);
  outline: none;
}
.arrastando {
  border-color: var(--cor-destaque);
  background: color-mix(in srgb, var(--cor-destaque) 8%, var(--cor-painel-2));
}
.vazio {
  display: grid;
  justify-items: center;
  gap: 6px;
  text-align: center;
}
.vazio strong {
  color: var(--cor-texto);
  font-size: 14px;
}
.vazio small {
  font-size: 12px;
  line-height: 1.4;
}
img {
  max-width: 100%;
  max-height: 100%;
  object-fit: contain;
}
.carregando {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  background: color-mix(in srgb, var(--cor-fundo) 70%, transparent);
  color: var(--cor-texto);
  font-size: 13px;
  font-weight: 600;
}
.acoes {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 13px;
}
.link {
  padding: 0;
  border: 0;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.link.perigo {
  color: var(--cor-perigo);
}
.dica {
  margin-left: auto;
  color: var(--cor-texto-apagado);
  font-size: 12px;
}
.erro {
  margin: 0;
  font-size: 12px;
  color: var(--cor-perigo);
}
</style>
