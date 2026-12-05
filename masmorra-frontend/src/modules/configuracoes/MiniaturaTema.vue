<script setup lang="ts">
/** Miniatura do caixa com as cores do tema (cópia do _Amostra de dialogs_aparencia.py, 176×104). */
defineProps<{ t: Record<string, string> }>()
const w = 176
const h = 104
</script>

<template>
  <svg :viewBox="`0 0 ${w} ${h}`" width="176" height="104" aria-hidden="true">
    <rect x="0.5" y="0.5" :width="w - 1" :height="h - 1" rx="6" :fill="t.bg" :stroke="t.line" />
    <!-- barra lateral -->
    <rect x="1" y="1" width="38" :height="h - 2" rx="5" :fill="t.side" />
    <rect x="7" y="8" width="14" height="10" rx="2" :fill="t.acc" />
    <rect x="5" y="26" width="30" height="8" rx="2" :fill="t.acc" />
    <rect v-for="i in 3" :key="i" x="7" :y="40 + (i - 1) * 11" width="26" height="4" rx="2" :fill="t.sidemut" fill-opacity="0.59" />
    <rect x="5" :y="h - 16" width="30" height="8" rx="2" :fill="t.danger" />
    <!-- carrinho -->
    <rect :x="w - 47" y="1" width="46" :height="h - 2" rx="5" :fill="t.cart" />
    <rect :x="w - 43" y="8" width="38" height="14" rx="2" :fill="t.panel" />
    <rect :x="w - 43" y="26" width="38" height="14" rx="2" :fill="t.panel" />
    <rect :x="w - 43" :y="h - 38" width="26" height="5" rx="2" :fill="t.fg" fill-opacity="0.78" />
    <rect :x="w - 43" :y="h - 26" width="38" height="14" rx="3" :fill="t.acc" />
    <rect :x="w - 34" :y="h - 21" width="20" height="4" rx="2" :fill="t.accfg" fill-opacity="0.86" />
    <!-- título, categorias e cartões -->
    <rect x="46" y="9" width="34" height="6" rx="2" :fill="t.fg" fill-opacity="0.82" />
    <rect x="46" y="22" width="20" height="7" rx="3" :fill="t.acc" />
    <rect x="69" y="22" width="20" height="7" rx="3" :fill="t.panel2" />
    <rect x="92" y="22" width="20" height="7" rx="3" :fill="t.panel2" />
    <g v-for="i in 2" :key="`c${i}`">
      <rect :x="46 + (i - 1) * 41" y="37" width="37" height="44" rx="3" :fill="t.panel" :stroke="t.line" />
      <rect :x="47 + (i - 1) * 41" y="38" width="35" height="20" :fill="t.acc" fill-opacity="0.24" />
      <rect :x="50 + (i - 1) * 41" y="63" width="24" height="4" rx="2" :fill="t.fg" fill-opacity="0.59" />
      <rect :x="50 + (i - 1) * 41" y="71" width="14" height="5" rx="2" :fill="t.price" />
    </g>
  </svg>
</template>
