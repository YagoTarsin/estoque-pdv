<script setup lang="ts">
import { computed } from 'vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import type { Chopp } from '@/services/estoque/estoque'
import { moeda, tempoDesde } from '@/utils/formatacao'
import NivelBarril from './NivelBarril.vue'
import { aberto, fila, litros, litrosCurto, pct, torneira } from './chopp'

/** Um chopp na tela de torneiras: o barril que está saindo, a fila e a troca, que é a ação do dia a dia. */
const props = defineProps<{ chopp: Chopp; podeOperar: boolean; podeBarris: boolean }>()
const emit = defineEmits<{ trocar: []; barris: []; medir: []; menu: [alvo: HTMLElement] }>()

const t = computed(() => torneira(props.chopp))
const naFila = computed(() => fila(props.chopp))
const r = computed(() => props.chopp.resumo)
const meta = computed(() => 100 - props.chopp.perdaPct)
const copos = computed(() => props.chopp.doses.map((d) => `${Math.round(d.ml)} ml ${moeda(d.precoVenda)}`))
const rendimentoBaixo = computed(() => r.value.rendimentoMedio !== null && r.value.rendimentoMedio < meta.value - 1)
</script>

<template>
  <article class="cartao numeros" :class="{ alerta: r.passouDoVolume }">
    <header class="cab">
      <span class="foto"><FotoItem :chave="chopp.fotoKey" :alt="chopp.nome" /></span>
      <div class="nome">
        <h2>{{ chopp.nome }}</h2>
        <p v-if="copos.length">{{ copos.join('  ·  ') }}</p>
        <p v-else class="sem-copo">Sem copo cadastrado</p>
      </div>
      <button type="button" data-tutorial="menu" class="mais" aria-label="Mais opções do chopp" aria-haspopup="menu" @click="emit('menu', $event.currentTarget as HTMLElement)">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><circle cx="5" cy="12" r="1.8" /><circle cx="12" cy="12" r="1.8" /><circle cx="19" cy="12" r="1.8" /></svg>
      </button>
    </header>

    <p v-if="r.passouDoVolume && t" class="aviso" role="status">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
      <span>Os copos já somam {{ litros(t.vendidoMl) }} L num barril de {{ litrosCurto(t.volumeMl) }} L. <b>Ele já foi trocado?</b> Registre a troca com o horário em que aconteceu.</span>
    </p>

    <div class="meio" data-tutorial="nivel">
      <NivelBarril :volume-ml="t?.volumeMl" :estimado-ml="t?.estimadoMl" :restante-ml="t?.restanteMl" :alerta="r.passouDoVolume" />
      <div v-if="t" class="dados">
        <p class="barril-nome">Barril nº {{ t.numero }} <small>na torneira {{ aberto(t.abertoEm) }}</small></p>
        <p class="litros"><b>≈ {{ litros(t.estimadoMl) }} L</b> <small>de {{ litrosCurto(t.volumeMl) }} L</small></p>
        <p class="linha">{{ litros(t.vendidoMl) }} L vendidos em copos</p>
        <p v-if="t.ultimaMedicao" class="linha">
          Medido {{ tempoDesde(t.ultimaMedicao.medidoEm) }}: {{ litros(t.ultimaMedicao.restanteMl) }} L
          <span v-if="t.ultimaMedicao.desperdicioMl > 0">· {{ litros(t.ultimaMedicao.desperdicioMl) }} L perdidos até ali</span>
        </p>
      </div>
      <div v-else class="dados">
        <p class="barril-nome">Sem barril na torneira</p>
        <p class="linha">{{ naFila.length ? 'O próximo da fila entra sozinho na primeira venda, ou registre a troca.' : 'Lance o barril que chegou para voltar a vender.' }}</p>
      </div>
    </div>

    <div class="fila">
      <span class="rot">Fila</span>
      <span v-for="b in naFila" :key="b.id" class="ficha" :class="{ reserva: b.situacao === 'RESERVA' }" :title="b.situacao === 'RESERVA' ? 'Aberto, fora da torneira' : 'Cheio'">
        nº {{ b.numero }} · {{ b.situacao === 'RESERVA' ? `≈ ${litros(b.estimadoMl)} L` : `${litrosCurto(b.volumeMl)} L` }}
      </span>
      <span v-if="!naFila.length" class="vazia">vazia</span>
      <button v-if="podeBarris" type="button" data-tutorial="barril" class="add" @click="emit('barris')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
        Barril
      </button>
    </div>

    <p class="rend" :class="{ baixo: rendimentoBaixo }">
      <template v-if="r.rendimentoMedio !== null">
        Rendimento <b>{{ pct(r.rendimentoMedio) }}</b> nos últimos {{ r.barrisNoRendimento }} {{ r.barrisNoRendimento === 1 ? 'barril' : 'barris' }}
        <span>· o normal é {{ pct(meta) }}</span>
      </template>
      <template v-else>Rendimento aparece depois da primeira troca · o normal é {{ pct(meta) }}</template>
    </p>

    <div v-if="podeOperar" class="acoes">
      <button v-if="t" type="button" data-tutorial="trocar" class="bt bt-primario trocar" @click="emit('trocar')">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 8h13l-3-3M20 16H7l3 3" /></svg>
        Trocar barril
      </button>
      <button v-else-if="podeBarris" type="button" class="bt bt-primario trocar" @click="emit('barris')">Lançar barril</button>
      <button v-if="t" type="button" data-tutorial="medir" class="bt medir" @click="emit('medir')">Medir</button>
    </div>
  </article>
</template>

<style scoped>
.cartao {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  min-width: 0;
}
.cartao.alerta {
  border-color: color-mix(in srgb, var(--cor-alerta) 60%, var(--cor-linha));
}
.cab {
  display: flex;
  align-items: center;
  gap: 12px;
}
.foto {
  flex: none;
  width: 44px;
  height: 44px;
  padding: 3px;
  border-radius: 12px;
  background: var(--cor-painel-2);
  overflow: hidden;
}
.nome {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.nome p {
  margin: 0;
  font-size: 12.5px;
  color: var(--cor-texto-apagado);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.sem-copo {
  color: var(--cor-alerta) !important;
}
.mais {
  flex: none;
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  border: 0;
  border-radius: 10px;
  background: none;
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.mais:hover {
  background: var(--cor-painel-2);
  color: var(--cor-texto);
}
.aviso {
  display: flex;
  gap: 10px;
  margin: 0;
  padding: 10px 12px;
  border-radius: var(--raio-m);
  background: color-mix(in srgb, var(--cor-alerta) 13%, transparent);
  color: var(--cor-texto);
  font-size: 13px;
  line-height: 1.4;
}
.aviso svg {
  flex: none;
  margin-top: 1px;
  color: var(--cor-alerta);
}
.meio {
  display: flex;
  align-items: center;
  gap: 16px;
}
.dados {
  min-width: 0;
  display: grid;
  gap: 4px;
}
.dados p {
  margin: 0;
}
.barril-nome {
  font-size: 14px;
  font-weight: 600;
}
.barril-nome small {
  font-weight: 400;
  color: var(--cor-texto-apagado);
}
.litros b {
  font-size: 30px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.litros small {
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.linha {
  font-size: 13px;
  color: var(--cor-texto-apagado);
  line-height: 1.4;
}
.fila {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}
.rot {
  margin-right: 2px;
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.ficha {
  display: inline-flex;
  align-items: center;
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--cor-chopp) 18%, var(--cor-painel-2));
  font-size: 12px;
  font-weight: 600;
}
.ficha.reserva {
  background: none;
  border: 1px dashed color-mix(in srgb, var(--cor-chopp) 70%, var(--cor-linha));
}
.vazia {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.add {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 26px;
  padding: 0 10px;
  border: 1px solid var(--cor-linha);
  border-radius: 999px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}
.add:hover {
  background: var(--cor-painel-2);
}
.rend {
  margin: 0;
  padding-top: 12px;
  border-top: 1px solid var(--cor-linha);
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.rend b {
  color: var(--cor-texto);
}
.rend.baixo b {
  color: var(--cor-alerta);
}
.acoes {
  display: flex;
  gap: 8px;
  margin-top: auto;
}
.trocar {
  flex: 1;
  gap: 8px;
  height: 46px;
  border-radius: 12px;
  font-weight: 700;
}
.medir {
  height: 46px;
  padding: 0 18px;
  border-radius: 12px;
  font-weight: 600;
}
</style>
