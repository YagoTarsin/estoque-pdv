<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { NOMES_METODO, trocoDaVenda, type VendaDetalhe } from '@/services/vendas/vendas'
import { prenderVoltar } from '@/utils/voltar'
import { moeda } from '@/utils/formatacao'

/** Confirmação da venda no celular: o troco em destaque, para o operador não errar na hora de devolver. */
const props = withDefaults(defineProps<{ venda: VendaDetalhe; titulo?: string; rotuloNova?: string; mostrarUltimas?: boolean }>(), {
  titulo: 'Venda registrada',
  rotuloNova: 'Nova venda',
  mostrarUltimas: true,
})
const emit = defineEmits<{ nova: []; ultimas: [] }>()

const troco = computed(() => trocoDaVenda(props.venda))
const quantidade = computed(() => props.venda.itens.reduce((s, i) => s + i.quantidade, 0))
const metodos = computed(() => [...new Set(props.venda.pagamentos.map((p) => NOMES_METODO[p.metodo] ?? p.metodo))].join(' + '))
const recebidoDinheiro = computed(() => props.venda.pagamentos.filter((p) => p.metodo === 'DINHEIRO').reduce((s, p) => s + (p.valorRecebido ?? p.valor), 0))

let soltar: (() => void) | null = null
onMounted(() => (soltar = prenderVoltar(() => emit('nova'))))
onBeforeUnmount(() => soltar?.())
</script>

<template>
  <Teleport to="body">
    <section class="tela numeros" role="dialog" aria-modal="true" :aria-label="titulo">
      <div class="meio">
        <div class="selo">
          <svg width="44" height="44" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
        </div>
        <div class="titulo">
          <h1>{{ titulo }}</h1>
          <span>Nº {{ venda.numero }} · {{ quantidade }} {{ quantidade === 1 ? 'item' : 'itens' }} · {{ metodos }}</span>
        </div>

        <div v-if="troco > 0" class="destaque">
          <span>Troco para o cliente</span>
          <strong>{{ moeda(troco) }}</strong>
        </div>
        <div v-else class="destaque neutro">
          <span>Total pago</span>
          <strong>{{ moeda(venda.total) }}</strong>
        </div>

        <div class="resumo">
          <div v-if="venda.desconto > 0" class="linha"><span>Desconto</span><b>− {{ moeda(venda.desconto) }}</b></div>
          <div class="linha"><span>Total</span><b>{{ moeda(venda.total) }}</b></div>
          <div v-if="recebidoDinheiro > 0" class="linha"><span>Recebido em dinheiro</span><b>{{ moeda(recebidoDinheiro) }}</b></div>
        </div>
      </div>

      <div class="acoes">
        <button type="button" class="nova" autofocus @click="emit('nova')">{{ rotuloNova }}</button>
        <button v-if="mostrarUltimas" type="button" class="ultimas" @click="emit('ultimas')">Ver últimas vendas</button>
      </div>
    </section>
  </Teleport>
</template>

<style scoped>
.tela {
  position: fixed;
  inset: 0;
  z-index: 85;
  display: flex;
  flex-direction: column;
  padding: env(safe-area-inset-top) 20px 0;
  background: var(--cor-fundo);
  color: var(--cor-texto);
}
.meio {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 18px;
  text-align: center;
}
.selo {
  width: 84px;
  height: 84px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 16%, var(--cor-fundo));
  animation: surgir 320ms ease-out;
}
@keyframes surgir {
  from {
    transform: scale(0.6);
    opacity: 0;
  }
}
.titulo {
  display: grid;
  gap: 6px;
}
h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
}
.titulo span {
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.destaque {
  width: 100%;
  margin-top: 8px;
  padding: 22px 20px;
  border-radius: 22px;
  display: grid;
  gap: 6px;
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 14%, var(--cor-fundo));
}
.destaque.neutro {
  color: var(--cor-texto);
  background: var(--cor-painel);
}
.destaque span {
  font-size: 15px;
  font-weight: 600;
}
.destaque strong {
  font-size: 44px;
  letter-spacing: -0.02em;
}
.resumo {
  width: 100%;
  padding: 16px 18px;
  border-radius: 18px;
  background: var(--cor-painel);
  display: grid;
  gap: 10px;
  font-size: 14px;
}
.linha {
  display: flex;
  justify-content: space-between;
}
.linha span {
  color: var(--cor-texto-apagado);
}
.acoes {
  display: grid;
  gap: 6px;
  padding: 14px 0 calc(18px + env(safe-area-inset-bottom));
}
.nova {
  height: 56px;
  border: 0;
  border-radius: 16px;
  background: var(--cor-destaque);
  color: var(--cor-destaque-texto);
  font-size: 16px;
  font-weight: 700;
}
.ultimas {
  height: 44px;
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
  font-size: 14px;
}
</style>
