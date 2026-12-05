<script setup lang="ts">
import type { Destaque, PassoTutorial } from './JanelaTutorial.vue'
import JanelaTutorial from './JanelaTutorial.vue'

/**
 * Tutorial curto para as telas de ajuste: cada passo é texto (com **negrito**), um "para que serve", uma lista e uma
 * dica, sem demonstrações. Mesma moldura e mesmo "Mostrar na tela" dos tutoriais do chopp e das receitas.
 */
export interface PassoSimples extends PassoTutorial {
  serve?: string
  texto?: string[]
  itens?: string[]
  /** Exemplo visual: linhas "rótulo → valor" numa caixa. */
  exemplo?: { titulo: string; linhas: [string, string][] }
  dica?: string
}
defineProps<{ titulo: string; passos: PassoSimples[]; passo: number }>()
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()

/** "texto com **negrito**" → pedaços, sem v-html. */
function partes(t: string) {
  return t.split(/(\*\*[^*]+\*\*)/).filter(Boolean).map((p) => (p.startsWith('**') ? { b: true, t: p.slice(2, -2) } : { b: false, t: p }))
}
</script>

<template>
  <JanelaTutorial :titulo="titulo" :passos="passos" :passo="passo" largura="820px" @update:passo="(n) => emit('update:passo', n)" @fechar="emit('fechar')" @mostrar="(d) => emit('mostrar', d)">
    <template #default="{ id }">
      <template v-for="p in passos" :key="p.id">
        <template v-if="p.id === id">
          <h2>{{ p.titulo }}</h2>
          <div v-if="p.serve" class="serve">
            <small v-if="!p.titulo.startsWith('Para que serv')">Para que serve</small>
            <p><template v-for="(x, i) in partes(p.serve)" :key="i"><b v-if="x.b">{{ x.t }}</b><template v-else>{{ x.t }}</template></template></p>
          </div>
          <p v-for="(t, k) in p.texto ?? []" :key="k" class="lead"><template v-for="(x, i) in partes(t)" :key="i"><b v-if="x.b">{{ x.t }}</b><template v-else>{{ x.t }}</template></template></p>
          <ul v-if="p.itens?.length" class="pontos">
            <li v-for="(t, k) in p.itens" :key="k"><template v-for="(x, i) in partes(t)" :key="i"><b v-if="x.b">{{ x.t }}</b><template v-else>{{ x.t }}</template></template></li>
          </ul>
          <div v-if="p.exemplo" class="demo exemplo">
            <small>{{ p.exemplo.titulo }}</small>
            <dl class="numeros-demo">
              <div v-for="([r, v], k) in p.exemplo.linhas" :key="k"><dt>{{ r }}</dt><dd>{{ v }}</dd></div>
            </dl>
          </div>
          <p v-if="p.dica" class="dica"><template v-for="(x, i) in partes(p.dica)" :key="i"><b v-if="x.b">{{ x.t }}</b><template v-else>{{ x.t }}</template></template></p>
        </template>
      </template>
    </template>
  </JanelaTutorial>
</template>

<style scoped src="./tutorial.css"></style>
<style scoped>
.serve {
  display: grid;
  gap: 4px;
  padding: 12px 14px;
  border-left: 3px solid var(--cor-chopp);
  border-radius: 0 10px 10px 0;
  background: var(--cor-painel-2);
}
.serve small {
  font-size: 12px;
  font-weight: 700;
  color: var(--cor-chopp);
}
.serve p {
  margin: 0;
  font-size: 15px;
  line-height: 1.5;
}
.exemplo {
  display: grid;
  gap: 10px;
}
.exemplo small {
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
</style>
