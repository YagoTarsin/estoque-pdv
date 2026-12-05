<script setup lang="ts">
import { computed } from 'vue'
import type { CaixaDetalhe, Conferencia } from '@/services/caixa/caixa'
import { dataHora, hora, moeda } from '@/utils/formatacao'
import { classeDiferenca, textoDiferenca } from './conferencia'

/**
 * Resumo de um turno de caixa (atual ou anterior), em cartões:
 * dinheiro esperado na gaveta (com a conta), vendas por forma de pagamento, conferência do fechamento e sangrias/reforços.
 * Duas colunas no computador, uma no celular.
 */
const props = defineProps<{ caixa: CaixaDetalhe }>()

const r = computed(() => props.caixa.resumo)
const t = computed(() => props.caixa.turno)
const fechado = computed(() => t.value.situacao === 'FECHADO')
const ticket = computed(() => (r.value.quantidadeVendas > 0 ? r.value.totalVendas / r.value.quantidadeVendas : 0))
const pct = (v: number) => (r.value.totalVendas > 0 ? Math.round((v / r.value.totalVendas) * 100) : 0)

const formas = computed(() => [
  { id: 'dinheiro', nome: 'Dinheiro', valor: r.value.vendasDinheiro, detalhe: '' },
  { id: 'cartao', nome: 'Cartão', valor: r.value.vendasCartao, detalhe: `Débito ${moeda(r.value.vendasDebito)} · Crédito ${moeda(r.value.vendasCredito)}` },
  { id: 'pix', nome: 'Pix', valor: r.value.vendasPix, detalhe: '' },
])

const conferencia = computed(() =>
  ([['Dinheiro', r.value.dinheiro], ['Cartão', r.value.cartao], ['Pix', r.value.pix]] as [string, Conferencia][]).map(([nome, c]) => ({ nome, ...c })),
)
const diferencaTotal = computed(() => {
  const ds = conferencia.value.map((c) => c.diferenca)
  if (ds.some((d) => d === null)) return null
  return Math.round(ds.reduce<number>((soma, d) => soma + (d ?? 0), 0) * 100) / 100
})
</script>

<template>
  <div class="resumo numeros">
    <div class="cab">
      <span class="situacao" :class="{ aberto: !fechado }"><i aria-hidden="true" />{{ fechado ? 'Fechado' : 'Aberto' }}</span>
      <span>Aberto {{ dataHora(t.abertoEm) }} por {{ t.abertoPor }}</span>
      <span v-if="t.operador !== t.abertoPor">· operador {{ t.operador }}</span>
      <span v-if="t.fechadoEm">· fechado {{ dataHora(t.fechadoEm) }} por {{ t.fechadoPor }}</span>
    </div>

    <div class="grade">
      <!-- dinheiro na gaveta -->
      <section class="cartao gaveta">
        <p class="rotulo">{{ fechado ? 'Dinheiro esperado no fechamento' : 'Dinheiro esperado na gaveta' }}</p>
        <strong class="grande">{{ moeda(r.dinheiro.esperado) }}</strong>
        <ul class="conta">
          <li><span>Troco inicial</span><b>{{ moeda(r.trocoInicial) }}</b></li>
          <li><span>Vendas em dinheiro</span><b class="mais">+ {{ moeda(r.vendasDinheiro) }}</b></li>
          <li><span>Sangrias</span><b class="menos">− {{ moeda(r.sangrias) }}</b></li>
          <li><span>Reforços</span><b class="mais">+ {{ moeda(r.reforcos) }}</b></li>
        </ul>
      </section>

      <!-- vendas -->
      <section class="cartao vendas">
        <p class="rotulo">Total vendido</p>
        <strong class="grande">{{ moeda(r.totalVendas) }}</strong>
        <p class="apagado">{{ r.quantidadeVendas }} {{ r.quantidadeVendas === 1 ? 'venda' : 'vendas' }} · ticket médio {{ moeda(ticket) }}<template v-if="r.descontos > 0"> · {{ moeda(r.descontos) }} em descontos</template></p>
        <div class="formas">
          <div v-for="f in formas" :key="f.id" class="forma" :class="`f-${f.id}`">
            <div class="linha-forma">
              <span><i aria-hidden="true" />{{ f.nome }}</span>
              <b>{{ moeda(f.valor) }} <small>{{ pct(f.valor) }}%</small></b>
            </div>
            <div class="barra" aria-hidden="true"><span :style="{ width: `${pct(f.valor)}%` }" /></div>
            <small v-if="f.detalhe" class="apagado">{{ f.detalhe }}</small>
          </div>
        </div>
      </section>

      <!-- conferência do fechamento -->
      <section class="cartao">
        <p class="rotulo">Conferência</p>
        <template v-if="fechado">
          <div v-for="c in conferencia" :key="c.nome" class="conf">
            <span class="nome">{{ c.nome }}</span>
            <span class="valores">
              <small>esperado {{ moeda(c.esperado) }}</small>
              <small>contado {{ c.declarado === null ? '—' : moeda(c.declarado) }}</small>
            </span>
            <span class="selo" :class="classeDiferenca(c.diferenca)">{{ textoDiferenca(c.diferenca) || '—' }}</span>
          </div>
          <div v-if="diferencaTotal !== null" class="conf total">
            <span class="nome">Diferença total</span>
            <span class="selo" :class="classeDiferenca(diferencaTotal)">{{ textoDiferenca(diferencaTotal) }}</span>
          </div>
        </template>
        <p v-else class="apagado vazio">A conferência é feita ao fechar o caixa: conte o dinheiro da gaveta e confira a maquininha e o Pix.</p>
      </section>

      <!-- sangrias e reforços -->
      <section class="cartao">
        <p class="rotulo">Sangrias e reforços</p>
        <p v-if="!caixa.movimentos.length" class="apagado vazio">Nenhuma retirada ou reforço neste turno.</p>
        <div v-for="m in caixa.movimentos" :key="m.id" class="mov">
          <span class="icone" :class="m.tipo === 'SANGRIA' ? 'menos' : 'mais'" aria-hidden="true">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path v-if="m.tipo === 'SANGRIA'" d="M12 19V5M6 11l6-6 6 6" /><path v-else d="M12 5v14M6 13l6 6 6-6" /></svg>
          </span>
          <span class="mov-texto">
            <strong>{{ m.tipo === 'SANGRIA' ? 'Sangria' : 'Reforço' }}<template v-if="m.motivo"> · {{ m.motivo }}</template></strong>
            <small>{{ hora(m.registradoEm) }} · {{ m.usuario }}</small>
          </span>
          <b :class="m.tipo === 'SANGRIA' ? 'menos' : 'mais'">{{ m.tipo === 'SANGRIA' ? '−' : '+' }} {{ moeda(m.valor) }}</b>
        </div>
      </section>
    </div>

    <p v-if="t.observacao" class="obs"><span class="rotulo">Observação</span>{{ t.observacao }}</p>
  </div>
</template>

<style scoped>
.resumo {
  display: grid;
  gap: 16px;
}
.cab {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 8px;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.situacao {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-weight: 600;
}
.situacao i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--cor-texto-apagado);
}
.situacao.aberto i {
  background: var(--cor-sucesso);
}
.grade {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.cartao {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 18px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
  min-width: 0;
}
.rotulo {
  margin: 0;
  font-size: 12px;
  font-weight: 600;
  letter-spacing: 0.02em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.grande {
  font-size: 32px;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.1;
}
.gaveta .grande {
  color: var(--cor-sucesso);
}
.apagado {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.vazio {
  line-height: 1.5;
}
.conta {
  margin: 4px 0 0;
  padding: 12px 0 0;
  list-style: none;
  display: grid;
  gap: 8px;
  border-top: 1px dashed var(--cor-linha);
  font-size: 14px;
}
.conta li {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}
.conta span {
  color: var(--cor-texto-apagado);
}
.mais {
  color: var(--cor-sucesso);
}
.menos {
  color: var(--cor-perigo);
}
.formas {
  display: grid;
  gap: 12px;
  margin-top: 4px;
}
.forma {
  display: grid;
  gap: 6px;
}
.linha-forma {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: 10px;
  font-size: 14px;
}
.linha-forma span {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}
.linha-forma i {
  width: 9px;
  height: 9px;
  border-radius: 3px;
  background: var(--cor-forma);
}
.linha-forma small {
  margin-left: 4px;
  font-weight: 500;
  color: var(--cor-texto-apagado);
}
.barra {
  height: 6px;
  border-radius: 3px;
  background: var(--cor-linha);
  overflow: hidden;
}
.barra span {
  display: block;
  height: 100%;
  border-radius: 3px;
  background: var(--cor-forma);
}
.forma.f-dinheiro {
  --cor-forma: var(--cor-sucesso);
}
.forma.f-cartao {
  --cor-forma: var(--cor-info);
}
.forma.f-pix {
  --cor-forma: var(--cor-pix);
}
.conf {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px solid var(--cor-linha);
}
.conf:last-child {
  border-bottom: 0;
}
.conf .nome {
  width: 76px;
  font-weight: 600;
  font-size: 14px;
}
.conf.total .nome {
  flex: 1;
  width: auto;
}
.valores {
  flex: 1;
  display: grid;
  gap: 2px;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.selo {
  flex: none;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 12px;
  font-weight: 700;
  color: var(--cor-texto-apagado);
}
.selo.ok {
  color: var(--cor-sucesso);
  background: color-mix(in srgb, var(--cor-sucesso) 14%, var(--cor-carrinho));
}
.selo.falta {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 14%, var(--cor-carrinho));
}
.selo.sobra {
  color: var(--cor-info);
  background: color-mix(in srgb, var(--cor-info) 14%, var(--cor-carrinho));
}
.mov {
  display: flex;
  align-items: center;
  gap: 12px;
}
.icone {
  flex: none;
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--cor-painel-2);
}
.mov-texto {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.mov-texto strong {
  font-size: 14px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.mov-texto small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.obs {
  margin: 0;
  display: grid;
  gap: 4px;
  padding: 14px 18px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
  font-size: 14px;
}
@media (max-width: 700px) {
  .grade {
    grid-template-columns: minmax(0, 1fr);
  }
  .cartao {
    padding: 16px;
  }
  .grande {
    font-size: 30px;
  }
}
</style>
