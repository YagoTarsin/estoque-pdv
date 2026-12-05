<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import { estoqueApi, type BarrilFechado, type Chopp, type HistoricoChopp } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { moeda } from '@/utils/formatacao'
import { AVALIACAO, litros, litrosCurto, pct } from './chopp'

/** Barris já trocados: rendimento de cada um contra o normal, desperdício em litros e em dinheiro, e os cascos. */
const props = defineProps<{ chopps: Chopp[]; podeOperar: boolean; celular: boolean }>()
const aviso = useAvisoStore()

const PERIODOS = [
  { id: 30, rotulo: '30 dias' },
  { id: 90, rotulo: '90 dias' },
  { id: 365, rotulo: '1 ano' },
]
const dias = ref(30)
const choppId = ref<string>('')
const dados = ref<HistoricoChopp | null>(null)
const erro = ref('')
const DATA = new Intl.DateTimeFormat('pt-BR', { day: '2-digit', month: '2-digit', timeZone: 'America/Sao_Paulo' })

async function carregar() {
  const ate = new Date(Date.now() + 86400_000).toISOString()
  const de = new Date(Date.now() - dias.value * 86400_000).toISOString()
  try {
    dados.value = await estoqueApi.historicoChopp(de, ate, choppId.value || null)
    erro.value = ''
  } catch (e) {
    erro.value = mensagemDeErro(e)
  }
}
watch([dias, choppId], carregar, { immediate: true })
defineExpose({ carregar })

const duracao = (b: BarrilFechado) => {
  if (!b.abertoEm) return ''
  const d = Math.max(0, Math.round((new Date(b.trocadoEm).getTime() - new Date(b.abertoEm).getTime()) / 86400_000))
  return d === 0 ? 'no mesmo dia' : `${d} ${d === 1 ? 'dia' : 'dias'}`
}
const metaDe = (b: BarrilFechado) => (b.perdaPct === null ? null : 100 - b.perdaPct)
const acima = computed(() => dados.value?.barris.filter((b) => b.avaliacao === 'ACIMA' || b.avaliacao === 'PROBLEMA').length ?? 0)

async function alternarCasco(b: BarrilFechado) {
  const devolvido = !b.cascoDevolvidoEm
  try {
    await estoqueApi.casco(b.id, devolvido)
    b.cascoDevolvidoEm = devolvido ? new Date().toISOString() : null
    if (dados.value) dados.value.cascosPendentes += devolvido ? -1 : 1
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
</script>

<template>
  <section class="historico numeros">
    <div class="filtros">
      <div class="seg" role="radiogroup" aria-label="Período">
        <button v-for="p in PERIODOS" :key="p.id" type="button" role="radio" :aria-checked="dias === p.id" :class="{ ativa: dias === p.id }" @click="dias = p.id">{{ p.rotulo }}</button>
      </div>
      <select v-model="choppId" class="entrada qual" aria-label="Chopp">
        <option value="">Todos os chopps</option>
        <option v-for="c in props.chopps" :key="c.id" :value="c.id">{{ c.nome }}</option>
      </select>
    </div>

    <p v-if="erro" class="campo-erro">{{ erro }}</p>
    <template v-else-if="dados">
      <div class="kpis">
        <div><small>Rendimento</small><b>{{ pct(dados.rendimentoMedio) }}</b><span>{{ litros(dados.vendidoMl) }} L em copos de {{ litrosCurto(dados.compradoMl) }} L</span></div>
        <div><small>Não virou copo</small><b>{{ litros(dados.desperdicioMl) }} L</b><span>{{ litros(dados.perdaNormalMl) }} L normais · {{ litros(dados.perdaExcessoMl) }} L acima</span></div>
        <div><small>Custo do desperdício</small><b>{{ moeda(dados.custoDesperdicio) }}</b><span>{{ dados.receitaPerdida > 0 ? `${moeda(dados.receitaPerdida)} que deixou de vender` : `${dados.quantidade} ${dados.quantidade === 1 ? 'barril trocado' : 'barris trocados'}` }}</span></div>
        <div><small>Cascos a devolver</small><b>{{ dados.cascosPendentes }}</b><span>{{ acima ? `${acima} ${acima === 1 ? 'barril' : 'barris'} acima do normal no período` : 'nenhum barril acima do normal' }}</span></div>
      </div>

      <ul v-if="dados.barris.length" class="barris">
        <li v-for="b in dados.barris" :key="b.id" class="barril">
          <div class="quem">
            <strong>{{ b.choppNome }} <span>nº {{ b.numero }}</span></strong>
            <small>{{ DATA.format(new Date(b.trocadoEm)) }} · {{ litrosCurto(b.volumeMl) }} L<template v-if="duracao(b)"> · {{ duracao(b) }}</template><template v-if="b.observacao"> · {{ b.observacao }}</template></small>
          </div>
          <div class="rend">
            <div class="trilho" :aria-label="`Rendimento ${pct(b.rendimento)}${metaDe(b) !== null ? `, o normal é ${pct(metaDe(b))}` : ''}`" role="img">
              <i class="cheio" :style="{ width: `${Math.min(100, b.rendimento ?? 0)}%` }" />
              <i v-if="metaDe(b) !== null" class="meta" :style="{ left: `${metaDe(b)}%` }" />
            </div>
            <span class="num">{{ pct(b.rendimento) }}</span>
          </div>
          <div class="desp">
            <b>{{ (b.desperdicioMl ?? 0) > 0 ? `${litros(b.desperdicioMl)} L` : '—' }}</b>
            <small>{{ (b.custoDesperdicio ?? 0) > 0 ? moeda(b.custoDesperdicio) : '' }}</small>
          </div>
          <span class="selo" :class="AVALIACAO[b.avaliacao].tom" :title="AVALIACAO[b.avaliacao].explica">
            <svg v-if="AVALIACAO[b.avaliacao].tom === 'ok'" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
            <svg v-else-if="AVALIACAO[b.avaliacao].tom !== 'neutro'" width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
            {{ AVALIACAO[b.avaliacao].rotulo }}
          </span>
          <button type="button" class="casco" :class="{ devolvido: b.cascoDevolvidoEm }" :disabled="!podeOperar" :aria-pressed="!!b.cascoDevolvidoEm" @click="alternarCasco(b)">
            {{ b.cascoDevolvidoEm ? 'Casco devolvido' : 'Devolver casco' }}
          </button>
        </li>
      </ul>
      <p v-else class="vazio-aj"><strong>Nenhum barril trocado no período.</strong>O rendimento de cada barril aparece aqui depois da troca.</p>
    </template>
    <p v-else class="explica">Carregando…</p>
  </section>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="./dialogos.css"></style>
<style scoped>
.historico {
  display: grid;
  gap: 16px;
}
.filtros {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}
.qual {
  width: auto;
  min-width: 200px;
  height: 42px;
}
.kpis {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
}
.kpis > div {
  display: grid;
  gap: 4px;
  padding: 14px 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  min-width: 0;
}
.kpis small {
  font-size: 12.5px;
  color: var(--cor-texto-apagado);
}
.kpis b {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.kpis span {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.barris {
  margin: 0;
  padding: 4px;
  list-style: none;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}
.barril {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(140px, 1fr) 96px 170px 140px;
  align-items: center;
  gap: 16px;
  padding: 10px 12px;
}
.barril + .barril {
  border-top: 1px solid var(--cor-linha);
}
.quem {
  min-width: 0;
  display: grid;
  gap: 2px;
}
.quem strong {
  font-size: 14.5px;
}
.quem strong span {
  font-weight: 500;
  color: var(--cor-texto-apagado);
}
.quem small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.rend {
  display: flex;
  align-items: center;
  gap: 10px;
}
.trilho {
  position: relative;
  flex: 1;
  height: 8px;
  border-radius: 999px;
  background: var(--cor-painel-2);
}
.trilho .cheio {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: 999px;
  background: var(--cor-chopp);
}
/* marca do rendimento normal (100 - perda normal) */
.trilho .meta {
  position: absolute;
  top: -4px;
  bottom: -4px;
  width: 2px;
  margin-left: -1px;
  background: var(--cor-texto);
}
.num {
  width: 52px;
  font-size: 14px;
  font-weight: 700;
  text-align: right;
}
.desp {
  display: grid;
  text-align: right;
}
.desp b {
  font-size: 14px;
}
.desp small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.barril .selo {
  justify-self: start;
}
.casco {
  white-space: nowrap;
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--cor-linha);
  border-radius: 999px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
}
.casco.devolvido {
  border-color: transparent;
  color: var(--cor-texto-apagado);
}
.casco:disabled {
  cursor: default;
}
.vazio-aj {
  display: grid;
}
@media (max-width: 1100px) {
  .kpis {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .barril {
    grid-template-columns: minmax(0, 1fr) 96px;
    grid-template-areas: 'quem desp' 'rend rend' 'selo casco';
    gap: 8px 12px;
  }
  .quem {
    grid-area: quem;
  }
  .desp {
    grid-area: desp;
  }
  .rend {
    grid-area: rend;
  }
  .barril .selo {
    grid-area: selo;
  }
  .casco {
    grid-area: casco;
    justify-self: end;
  }
}
@media (max-width: 700px) {
  .filtros .seg {
    flex: 1 1 100%;
    display: flex;
  }
  .filtros .seg button {
    flex: 1;
  }
  .qual {
    flex: 1 1 100%;
  }
  .kpis {
    gap: 8px;
  }
  .kpis > div {
    padding: 12px;
  }
  .kpis b {
    font-size: 20px;
  }
}
</style>
