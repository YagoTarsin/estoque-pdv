<script setup lang="ts">
import { partesNome } from '@/services/vendas/vendas'
import { onBeforeUnmount, onMounted } from 'vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import { prenderVoltar } from '@/utils/voltar'
import { moeda } from '@/utils/formatacao'

/** Pedido no celular (estilo iFood): tela cheia com os itens, totais e o botão de pagamento ao alcance do polegar. */
export interface ItemPedidoCelular {
  chave: string
  nome: string
  fotoKey: string | null
  preco: number
  quantidade: number
}

const props = withDefaults(
  defineProps<{ itens: ItemPedidoCelular[]; total: number; podeDesconto: boolean; podePagar: boolean; titulo?: string; rotuloAcao?: string; enviando?: boolean }>(),
  { titulo: 'Pedido atual', rotuloAcao: 'Pagamento', enviando: false },
)
const emit = defineEmits<{ fechar: []; alterar: [chave: string, delta: number]; limpar: []; pagar: []; desconto: [] }>()

const quantidade = () => props.itens.reduce((s, i) => s + i.quantidade, 0)

let soltar: (() => void) | null = null
onMounted(() => (soltar = prenderVoltar(() => emit('fechar'))))
onBeforeUnmount(() => soltar?.())
</script>

<template>
  <Teleport to="body">
    <section class="tela numeros" role="dialog" aria-modal="true" aria-label="Pedido atual">
      <header class="topo">
        <button type="button" class="voltar" aria-label="Voltar ao catálogo" @click="emit('fechar')">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
        </button>
        <div class="titulo">
          <h1>{{ titulo }}</h1>
          <span>{{ quantidade() }} {{ quantidade() === 1 ? 'item' : 'itens' }}</span>
        </div>
        <button v-if="itens.length" type="button" class="limpar" @click="emit('limpar')">Limpar</button>
      </header>

      <div class="lista">
        <div v-if="!itens.length" class="vazio">
          <svg width="34" height="34" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 4h2l2.4 11.2a2 2 0 0 0 2 1.6h7.7a2 2 0 0 0 2-1.5L21 8H6" /><circle cx="10" cy="20" r="1.4" /><circle cx="17" cy="20" r="1.4" /></svg>
          O pedido está vazio
        </div>
        <div v-for="i in itens" :key="i.chave" class="item">
          <span class="mini"><FotoItem :chave="i.fotoKey" :alt="i.nome" /></span>
          <span class="info">
            <strong>{{ partesNome(i.nome).base }}</strong><small v-if="partesNome(i.nome).extras" class="extras">{{ partesNome(i.nome).extras }}</small>
            <span>{{ moeda(i.preco) }} cada</span>
            <b>{{ moeda(i.preco * i.quantidade) }}</b>
          </span>
          <span class="passo">
            <button type="button" :aria-label="i.quantidade === 1 ? `Remover ${i.nome}` : `Diminuir ${i.nome}`" @click="emit('alterar', i.chave, -1)">
              <svg v-if="i.quantidade === 1" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
              <template v-else>−</template>
            </button>
            <b>{{ i.quantidade }}</b>
            <button type="button" :aria-label="`Aumentar ${i.nome}`" @click="emit('alterar', i.chave, 1)">+</button>
          </span>
        </div>
        <button type="button" class="mais-itens" @click="emit('fechar')">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
          Adicionar mais itens
        </button>
      </div>

      <footer class="fim">
        <div v-if="podeDesconto" class="linha"><span>Subtotal</span><span>{{ moeda(total) }}</span></div>
        <div v-if="podeDesconto" class="linha">
          <span>Desconto</span>
          <button v-if="podeDesconto" type="button" class="link" :disabled="!itens.length || !podePagar" @click="emit('desconto')">Adicionar</button>
        </div>
        <div class="linha total"><span>Total</span><strong>{{ moeda(total) }}</strong></div>
        <button type="button" class="pagar" :disabled="!itens.length || !podePagar || enviando" @click="emit('pagar')">
          {{ rotuloAcao }}
          <span>{{ moeda(total) }}</span>
        </button>
      </footer>
    </section>
  </Teleport>
</template>

<style scoped>
.tela {
  position: fixed;
  inset: 0;
  z-index: 80;
  display: flex;
  flex-direction: column;
  background: var(--cor-fundo);
  color: var(--cor-texto);
}
.topo {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: calc(12px + env(safe-area-inset-top)) 16px 12px;
  border-bottom: 1px solid var(--cor-linha);
}
.voltar {
  flex: none;
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 14px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
}
.titulo {
  flex: 1;
  display: grid;
  gap: 2px;
}
h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 700;
}
.titulo span {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.limpar,
.link {
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
  font-size: 14px;
  padding: 8px 4px;
}
.link {
  color: var(--cor-texto);
  padding: 0;
}
.link:disabled {
  opacity: 0.4;
}
.lista {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.vazio {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 40px 16px;
  color: var(--cor-texto-apagado);
}
.item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px;
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}
.mini {
  flex: none;
  display: block;
  width: 60px;
  height: 60px;
  padding: 5px;
  border-radius: 12px;
  background: var(--cor-painel-2);
}
.info {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.info strong {
  font-size: 15px;
  line-height: 1.25;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.info span {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.info b {
  font-size: 15px;
}
.passo {
  flex: none;
  display: flex;
  align-items: center;
  gap: 2px;
  padding: 3px;
  border-radius: 12px;
  background: var(--cor-painel-2);
}
.passo button {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 10px;
  background: none;
  color: var(--cor-texto);
  font-size: 20px;
}
.passo button:active {
  background: var(--cor-linha);
}
.passo b {
  min-width: 22px;
  text-align: center;
  font-size: 15px;
}
.mais-itens {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  height: 50px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  background: none;
  color: var(--cor-texto-apagado);
  font-size: 14px;
  font-weight: 600;
}
.fim {
  display: grid;
  gap: 10px;
  padding: 16px 16px calc(16px + env(safe-area-inset-bottom));
  border-radius: 22px 22px 0 0;
  background: var(--cor-painel);
  box-shadow: 0 -12px 32px var(--cor-sombra);
}
.linha {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.total {
  color: var(--cor-texto);
}
.total span {
  font-size: 15px;
  font-weight: 600;
}
.total strong {
  font-size: 30px;
  letter-spacing: -0.02em;
}
.pagar {
  margin-top: 4px;
  height: 56px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border: 0;
  border-radius: 16px;
  background: var(--cor-destaque);
  color: var(--cor-destaque-texto);
  font-size: 17px;
  font-weight: 700;
}
.pagar span {
  font-size: 15px;
  font-weight: 600;
  opacity: 0.9;
}
.pagar:disabled {
  opacity: 0.45;
}
.extras {
  display: block;
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-destaque);
  white-space: normal;
}
</style>
