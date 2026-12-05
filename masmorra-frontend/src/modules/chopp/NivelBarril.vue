<script setup lang="ts">
import { computed } from 'vue'
import { litros } from './chopp'

/**
 * O barril desenhado: o líquido vai até o que deve ter de verdade (estimado) e a faixa listrada acima dele é o que a
 * conta do sistema ainda mostra (volume - vendido) mas deve virar espuma e limpeza. Sem barril: casco vazio, tracejado.
 */
const props = withDefaults(defineProps<{ volumeMl?: number; estimadoMl?: number; restanteMl?: number; altura?: number; alerta?: boolean }>(), {
  volumeMl: 0,
  estimadoMl: 0,
  restanteMl: 0,
  altura: 132,
  alerta: false,
})
const vazio = computed(() => !props.volumeMl)
const nivel = (ml: number) => (props.volumeMl ? Math.max(0, Math.min(100, (ml / props.volumeMl) * 100)) : 0)
const estimado = computed(() => nivel(props.estimadoMl))
const teorico = computed(() => Math.max(estimado.value, nivel(props.restanteMl)))
const rotulo = computed(() =>
  vazio.value ? 'Sem barril na torneira' : `Cerca de ${litros(props.estimadoMl)} litros de ${litros(props.volumeMl)} no barril`,
)
</script>

<template>
  <div class="barril" :class="{ vazio, alerta }" role="img" :aria-label="rotulo" :style="{ '--alt': `${altura}px` }">
    <div class="corpo">
      <template v-if="!vazio">
        <div class="teorico" :style="{ height: `${teorico}%` }" />
        <div class="liquido" :style="{ height: `${estimado}%` }"><i v-if="estimado > 2" class="espuma" /></div>
      </template>
      <span class="aro a1" />
      <span class="aro a2" />
    </div>
  </div>
</template>

<style scoped>
.barril {
  flex: none;
  width: calc(var(--alt) * 0.58);
  height: var(--alt);
  padding: 0 3px;
}
.corpo {
  position: relative;
  height: 100%;
  border: 2px solid color-mix(in srgb, var(--cor-texto) 22%, transparent);
  border-radius: 14px / 10px;
  background: var(--cor-painel-2);
  overflow: hidden;
}
.vazio .corpo {
  border-style: dashed;
  background: transparent;
}
.alerta .corpo {
  border-color: var(--cor-alerta);
}
.teorico,
.liquido {
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  transition: height 400ms ease;
}
/* o que a conta do sistema ainda tem, mas deve virar espuma e limpeza */
.teorico {
  background: repeating-linear-gradient(135deg, color-mix(in srgb, var(--cor-chopp) 34%, transparent) 0 3px, transparent 3px 7px);
}
.liquido {
  background: linear-gradient(180deg, color-mix(in srgb, var(--cor-chopp) 88%, #fff) 0%, var(--cor-chopp) 30%, color-mix(in srgb, var(--cor-chopp) 82%, #000) 100%);
}
.espuma {
  position: absolute;
  left: 0;
  right: 0;
  top: 0;
  height: 5px;
  background: color-mix(in srgb, #fff 82%, var(--cor-chopp));
  opacity: 0.85;
}
/* os aros de metal do barril */
.aro {
  position: absolute;
  left: -2px;
  right: -2px;
  height: 2px;
  background: color-mix(in srgb, var(--cor-texto) 22%, transparent);
}
.a1 {
  top: 22%;
}
.a2 {
  bottom: 22%;
}
.vazio .aro {
  opacity: 0.5;
}
@media (prefers-reduced-motion: reduce) {
  .teorico,
  .liquido {
    transition: none;
  }
}
</style>
