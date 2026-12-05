<script setup lang="ts">
import { computed } from 'vue'
import FotoItem from '@/components/comum/FotoItem.vue'
import { pct, qtd, type Receita } from '@/services/estoque/receitas'
import { moeda } from '@/utils/formatacao'

/** Drink, porção ou pré-preparo: o que vai em cada um (em kg/L), quantas dá para fazer com o estoque e o custo. */
const props = defineProps<{ receita: Receita; podeProduzir: boolean }>()
const emit = defineEmits<{ abrir: []; produzir: [] }>()

const r = computed(() => props.receita)
const preparo = computed(() => r.value.tipo === 'PREPARO')
const estado = computed(() => {
  const n = r.value.podeFazer
  if (n === null) return { tom: 'neutro', texto: 'Sem ingredientes' }
  if (n <= 0) return { tom: 'perigo', texto: `Falta ${r.value.limitante}` }
  if (n <= 5) return { tom: 'alerta', texto: `Só dá para ${n}` }
  return { tom: 'ok', texto: `Dá para ${n}` }
})
const ultima = computed(() => r.value.producoes[0] ?? null)

// tamanho fixo: no máximo 3 linhas de ingredientes e uma de adicionais; o resto fica no "+ N" (a ficha completa abre no clique)
const LINHAS = 3
const visiveis = computed(() => (r.value.itens.length > LINHAS ? r.value.itens.slice(0, LINHAS - 1) : r.value.itens))
const escondidos = computed(() => r.value.itens.length - visiveis.value.length)
const adVisiveis = computed(() => r.value.adicionais.slice(0, 2))
const adEscondidos = computed(() => r.value.adicionais.length - adVisiveis.value.length)
</script>

<template>
  <article class="cartao numeros" data-tutorial="receita" role="button" tabindex="0" @click="emit('abrir')" @keydown.enter.self="emit('abrir')">
    <header class="cab">
      <span class="foto"><FotoItem :chave="receita.fotoKey" :alt="receita.nome" /></span>
      <div class="nome">
        <h2>{{ receita.nome }}</h2>
        <p v-if="preparo">Rende {{ qtd(receita.rendimento, receita.unidade) }}<template v-if="receita.validadeDias !== null"> · {{ receita.validadeDias }} {{ receita.validadeDias === 1 ? 'dia' : 'dias' }}</template></p>
        <p v-else>{{ moeda(receita.precoVenda) }}<template v-if="receita.categoriaNome"> · {{ receita.categoriaNome }}</template></p>
      </div>
      <span class="estado" data-tutorial="estado" :class="estado.tom" :title="preparo ? 'Receitas que dá para produzir com os ingredientes' : 'Quantas saem com o estoque'">
        <svg v-if="estado.tom === 'ok'" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
        <svg v-else-if="estado.tom !== 'neutro'" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
        {{ estado.texto }}
      </span>
    </header>

    <div v-if="preparo" class="saldo">
      <b>{{ qtd(receita.saldo, receita.unidade) }}</b> <small>pronto no estoque</small>
      <small v-if="ultima" class="ult">· feito {{ new Date(ultima.produzidoEm).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' }) }}<template v-if="ultima.validade">, vence {{ ultima.validade.slice(8, 10) }}/{{ ultima.validade.slice(5, 7) }}</template></small>
    </div>

    <ul class="ingredientes" :title="receita.itens.map((i) => `${qtd(i.quantidade, i.unidade)} ${i.nome}`).join('\n')">
      <li v-for="i in visiveis" :key="i.insumoId" :class="{ falta: i.daPara === 0 }">
        <span class="q">{{ qtd(i.quantidade, i.unidade) }}</span>
        <span class="n">{{ i.nome }}<small v-if="i.fator > 1"> · sai {{ qtd(i.bruta, i.unidade) }}</small></span>
      </li>
      <li v-if="escondidos" class="mais"><span class="q">+ {{ escondidos }}</span><span class="n">{{ escondidos === 1 ? 'ingrediente' : 'ingredientes' }}</span></li>
      <li v-if="!receita.itens.length" class="mais"><span class="q">—</span><span class="n">sem ingredientes</span></li>
    </ul>

    <div class="pe">
      <span>Custo <b>{{ moeda(receita.custo) }}</b><template v-if="preparo && receita.custoUnidade !== null"> a receita</template></span>
      <span v-if="!preparo">Margem <b :class="{ baixa: (receita.margem ?? 0) < 60 }">{{ pct(receita.margem) }}</b></span>
    </div>
    <div v-if="!preparo" class="adicionais">
      <span v-for="a in adVisiveis" :key="a.id" class="ad">+ {{ a.nome }}</span>
      <span v-if="adEscondidos" class="ad mais-ad">+{{ adEscondidos }}</span>
      <span v-if="!receita.adicionais.length" class="sem-ad">Sem adicionais</span>
    </div>
    <button v-if="preparo && podeProduzir" type="button" class="bt bt-primario produzir" @click.stop="emit('produzir')">Produzir</button>
  </article>
</template>

<style scoped>
.cartao {
  display: flex;
  flex-direction: column;
  gap: 12px;
  padding: 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  cursor: pointer;
  min-width: 0;
  text-align: left;
}
.cartao:hover {
  border-color: color-mix(in srgb, var(--cor-texto) 30%, var(--cor-linha));
}
.cartao:focus-visible {
  outline: 2px solid var(--cor-texto);
  outline-offset: 2px;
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
  font-size: 16px;
  font-weight: 700;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.nome p {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.estado {
  flex: none;
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
  background: var(--cor-painel-2);
  color: var(--cor-texto-apagado);
  max-width: 50%;
  overflow: hidden;
  text-overflow: ellipsis;
}
.estado.ok {
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 14%, transparent);
}
.estado.alerta {
  color: var(--cor-alerta);
  background: color-mix(in srgb, var(--cor-alerta) 14%, transparent);
}
.estado.perigo {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
}
.saldo b {
  font-size: 22px;
  font-weight: 700;
}
.saldo small {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.ingredientes {
  margin: 0;
  padding: 10px 12px;
  list-style: none;
  display: grid;
  grid-template-rows: repeat(3, 20px);
  gap: 6px;
  border-radius: var(--raio-m);
  background: var(--cor-carrinho);
}
.ingredientes li {
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr);
  align-items: center;
  gap: 10px;
  font-size: 13.5px;
  line-height: 20px;
}
.ingredientes .q {
  font-weight: 700;
  text-align: right;
}
.ingredientes .n {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.ingredientes .mais .q,
.ingredientes .mais .n {
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.ingredientes small {
  color: var(--cor-texto-apagado);
}
.ingredientes .falta .q,
.ingredientes .falta .n {
  color: var(--cor-perigo);
}
.pe {
  margin-top: auto;
  display: flex;
  justify-content: space-between;
  gap: 10px;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.pe b {
  color: var(--cor-texto);
}
.pe b.baixa {
  color: var(--cor-alerta);
}
.adicionais {
  display: flex;
  gap: 4px;
  height: 24px;
  overflow: hidden;
}
.ad {
  flex: none;
  max-width: 45%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mais-ad {
  color: var(--cor-texto-apagado);
}
.sem-ad {
  align-self: center;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.ad {
  height: 24px;
  padding: 0 9px;
  display: inline-block;
  line-height: 24px;
  align-items: center;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 12px;
  font-weight: 600;
}
.produzir {
  height: 44px;
  border-radius: 12px;
  font-weight: 700;
}
</style>
