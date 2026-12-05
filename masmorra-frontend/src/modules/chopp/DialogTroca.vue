<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { estoqueApi, type Chopp, type MotivoTroca, type Troca, type TrocaForm } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { hora, lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import { AVALIACAO, fila, litros, litrosCurto, paraLocal, pct, torneira } from './chopp'

/**
 * Troca do barril, em uma tela: o que aconteceu, quando, qual barril entra; embaixo, a prévia do fechamento
 * (rendimento e desperdício) antes de confirmar. Depois de confirmar, mostra o resultado.
 */
const props = defineProps<{ chopp: Chopp }>()
const emit = defineEmits<{ fechar: []; feito: [] }>()
const aviso = useAvisoStore()

const t = computed(() => torneira(props.chopp)!)
const naFila = computed(() => fila(props.chopp))

const motivo = ref<MotivoTroca>('SECOU')
const observacao = ref('')
const medirPor = ref<'litros' | 'peso'>('litros')
const sobra = ref('')
const quando = ref<'agora' | 'antes'>(props.chopp.resumo.passouDoVolume ? 'antes' : 'agora')
const umaHora = new Date(Date.now() - 3600_000)
const aberturaMs = t.value.abertoEm ? new Date(t.value.abertoEm).getTime() : 0
const horario = ref(paraLocal(new Date(Math.max(umaHora.getTime(), aberturaMs + 60_000))))
const proximo = ref<string>(naFila.value[0]?.id ?? 'novo')
const novoVolume = ref(litrosCurto(props.chopp.barrilVolumeMl))
const novoCusto = ref(paraCampo(props.chopp.barrilCusto))

const previa = ref<Troca | null>(null)
const erroPrevia = ref('')
const resultado = ref<Troca | null>(null)
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const trocadoEm = computed(() => (quando.value === 'antes' && horario.value ? new Date(horario.value).toISOString() : null))
const proximoNumero = computed(() => naFila.value.find((b) => b.id === proximo.value)?.numero ?? null)
const MOTIVOS: { id: MotivoTroca; titulo: string; texto: string }[] = [
  { id: 'SECOU', titulo: 'Secou', texto: 'O barril acabou' },
  { id: 'PROBLEMA', titulo: 'Deu problema', texto: 'Vazou, estragou, chopp ruim' },
  { id: 'RETIRAR', titulo: 'Tirar da torneira', texto: 'Ainda tem chopp, volta depois' },
]

let espera: ReturnType<typeof setTimeout> | undefined
async function carregarPrevia() {
  try {
    previa.value = await estoqueApi.previaTroca(props.chopp.id, motivo.value, trocadoEm.value, proximo.value === 'nenhum')
    erroPrevia.value = ''
  } catch (e) {
    previa.value = null
    erroPrevia.value = mensagemDeErro(e)
  }
}
watch([motivo, trocadoEm, proximo], () => {
  clearTimeout(espera)
  espera = setTimeout(carregarPrevia, 250)
}, { immediate: true })
onBeforeUnmount(() => clearTimeout(espera))

const avaliacao = computed(() => (previa.value ? AVALIACAO[previa.value.avaliacao] : null))

async function confirmar() {
  erros.value = {}
  const f: TrocaForm = { motivo: motivo.value, observacao: observacao.value.trim() || null, trocadoEm: trocadoEm.value }
  if (motivo.value === 'RETIRAR' && sobra.value.trim()) {
    const n = lerNumero(sobra.value)
    if (n === null || n < 0) {
      erros.value.sobra = 'Número inválido.'
      return
    }
    if (medirPor.value === 'peso') f.pesoKg = n
    else f.restanteMl = Math.round(n * 1000)
  }
  if (proximo.value === 'nenhum') f.semProximo = true
  else if (proximo.value === 'novo') {
    const vol = lerNumero(novoVolume.value)
    if (!vol || vol <= 0) {
      erros.value.novoVolume = 'Informe os litros.'
      return
    }
    f.novoBarril = { volumeMl: Math.round(vol * 1000), custo: lerNumero(novoCusto.value) ?? 0 }
  } else f.proximoId = proximo.value
  salvando.value = true
  try {
    resultado.value = await estoqueApi.trocar(props.chopp.id, f)
    emit('feito')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase :titulo="resultado ? 'Troca registrada' : `Trocar barril · ${chopp.nome}`" :subtitulo="resultado ? chopp.nome : `Barril nº ${t.numero} na torneira`" largura="580px" @fechar="emit('fechar')">
    <!-- resultado -->
    <div v-if="resultado" class="resultado numeros">
      <template v-if="resultado.motivo === 'RETIRAR'">
        <p class="grande">Barril nº {{ resultado.numero }} na reserva</p>
        <p class="explica">Ele volta para a torneira quando for o próximo da fila<template v-if="resultado.desperdicioMl !== null">; até aqui ele perdeu {{ litros(resultado.desperdicioMl) }} L além dos copos ({{ pct(resultado.rendimento) }} de rendimento)</template>.</p>
      </template>
      <template v-else>
        <p class="grande">{{ pct(resultado.rendimento) }} <small>de rendimento</small></p>
        <span class="selo" :class="AVALIACAO[resultado.avaliacao].tom">
          <svg v-if="AVALIACAO[resultado.avaliacao].tom === 'ok'" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5" /></svg>
          <svg v-else width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" aria-hidden="true"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
          {{ AVALIACAO[resultado.avaliacao].rotulo }}
        </span>
        <dl class="contas">
          <div><dt>Barril nº {{ resultado.numero }}</dt><dd>{{ litrosCurto(resultado.volumeMl) }} L</dd></div>
          <div><dt>Vendido em copos</dt><dd>{{ litros(resultado.vendidoMl) }} L</dd></div>
          <div v-if="(resultado.desperdicioMl ?? 0) > 0"><dt>Espuma e limpeza (normal)</dt><dd>{{ litros(resultado.perdaNormalMl) }} L</dd></div>
          <div v-if="(resultado.perdaExcessoMl ?? 0) > 0" class="forte"><dt>{{ resultado.motivo === 'PROBLEMA' ? 'Perdido com o problema' : 'Desperdício acima do normal' }}</dt><dd>{{ litros(resultado.perdaExcessoMl) }} L</dd></div>
          <div v-if="(resultado.desperdicioMl ?? 0) > 0"><dt>Custo do que não virou copo</dt><dd>{{ moeda(resultado.custoDesperdicio) }}</dd></div>
          <div v-if="(resultado.receitaPerdida ?? 0) > 0"><dt>Deixou de vender</dt><dd>{{ moeda(resultado.receitaPerdida) }}</dd></div>
        </dl>
        <p class="explica">{{ AVALIACAO[resultado.avaliacao].explica }}</p>
      </template>
      <p v-if="resultado.movidoMl > 0" class="explica">{{ litros(resultado.movidoMl) }} L vendidos depois da troca foram para o barril nº {{ resultado.proximoNumero }}.</p>
      <p class="explica">{{ resultado.proximoNumero ? `O barril nº ${resultado.proximoNumero} está na torneira.` : 'A torneira ficou sem barril.' }} Errou? Use "Desfazer última troca" no menu do chopp.</p>
    </div>

    <!-- formulário -->
    <form v-else class="troca" @submit.prevent="confirmar">
      <section class="bloco">
        <h3>O que aconteceu?</h3>
        <div class="opcoes-aj tres" role="radiogroup" aria-label="O que aconteceu com o barril">
          <button v-for="m in MOTIVOS" :key="m.id" type="button" role="radio" :aria-checked="motivo === m.id" :class="{ ativa: motivo === m.id }" @click="motivo = m.id">
            <strong>{{ m.titulo }}</strong><small>{{ m.texto }}</small>
          </button>
        </div>
        <label v-if="motivo === 'PROBLEMA'" class="campo">
          <span class="campo-rotulo">O que houve <i>(opcional)</i></span>
          <input v-model="observacao" class="entrada" maxlength="200" placeholder="Ex.: vazou pela válvula, chopp azedo" />
        </label>
        <div v-if="motivo === 'RETIRAR'" class="campo">
          <span class="campo-rotulo">Quanto sobrou no barril <i>(opcional)</i></span>
          <div class="linha-sobra">
            <div v-if="chopp.taraKg !== null" class="seg" role="radiogroup" aria-label="Medir por">
              <button type="button" :class="{ ativa: medirPor === 'litros' }" @click="medirPor = 'litros'">Litros</button>
              <button type="button" :class="{ ativa: medirPor === 'peso' }" @click="medirPor = 'peso'">Peso</button>
            </div>
            <input v-model="sobra" class="entrada" inputmode="decimal" :placeholder="medirPor === 'peso' ? 'kg na balança' : 'litros'" :aria-invalid="!!(erros.sobra || erros.restanteMl || erros.pesoKg)" />
          </div>
          <span v-if="erros.sobra || erros.restanteMl || erros.pesoKg" class="campo-erro">{{ erros.sobra || erros.restanteMl || erros.pesoKg }}</span>
        </div>
      </section>

      <section class="bloco">
        <h3>Quando trocou?</h3>
        <div class="seg largo" role="radiogroup" aria-label="Quando trocou">
          <button type="button" :class="{ ativa: quando === 'agora' }" @click="quando = 'agora'">Agora</button>
          <button type="button" :class="{ ativa: quando === 'antes' }" @click="quando = 'antes'">Mais cedo</button>
        </div>
        <template v-if="quando === 'antes'">
          <input v-model="horario" type="datetime-local" class="entrada" :min="t.abertoEm ? paraLocal(new Date(t.abertoEm)) : undefined" :max="paraLocal(new Date())" aria-label="Horário da troca" :aria-invalid="!!erros.trocadoEm" />
          <span v-if="erros.trocadoEm" class="campo-erro">{{ erros.trocadoEm }}</span>
          <p class="dica">As vendas registradas depois desse horário passam para o barril que entrou.</p>
        </template>
      </section>

      <section class="bloco">
        <h3>Qual barril entra na torneira?</h3>
        <div class="escolhas" role="radiogroup" aria-label="Próximo barril">
          <button v-for="b in naFila" :key="b.id" type="button" role="radio" :aria-checked="proximo === b.id" :class="{ ativa: proximo === b.id }" @click="proximo = b.id">
            <span class="marca" aria-hidden="true" />
            <span><strong>Barril nº {{ b.numero }}</strong><small>{{ b.situacao === 'RESERVA' ? `aberto, ≈ ${litros(b.estimadoMl)} L` : `cheio, ${litrosCurto(b.volumeMl)} L` }}</small></span>
          </button>
          <button type="button" role="radio" :aria-checked="proximo === 'novo'" :class="{ ativa: proximo === 'novo' }" @click="proximo = 'novo'">
            <span class="marca" aria-hidden="true" />
            <span><strong>Chegou um barril novo</strong><small>entra no estoque agora</small></span>
          </button>
          <button type="button" role="radio" :aria-checked="proximo === 'nenhum'" :class="{ ativa: proximo === 'nenhum' }" @click="proximo = 'nenhum'">
            <span class="marca" aria-hidden="true" />
            <span><strong>Nenhum</strong><small>a torneira fica sem chopp</small></span>
          </button>
        </div>
        <div v-if="proximo === 'novo'" class="duas-aj">
          <label class="campo">
            <span class="campo-rotulo">Litros</span>
            <input v-model="novoVolume" class="entrada" inputmode="decimal" :aria-invalid="!!(erros.novoVolume || erros.volumeMl)" />
            <span v-if="erros.novoVolume || erros.volumeMl" class="campo-erro">{{ erros.novoVolume || erros.volumeMl }}</span>
          </label>
          <label class="campo">
            <span class="campo-rotulo">Custo do barril</span>
            <input v-model="novoCusto" v-dinheiro class="entrada" />
          </label>
        </div>
      </section>

      <!-- prévia do fechamento -->
      <section class="previa numeros" aria-live="polite">
        <p v-if="erroPrevia" class="campo-erro">{{ erroPrevia }}</p>
        <template v-else-if="previa && motivo === 'RETIRAR'">
          <p class="prev-tit">Barril nº {{ previa.numero }} vai para a reserva</p>
          <p class="prev-txt">Ele não é fechado agora: as contas do desperdício saem quando ele secar. {{ litros(previa.vendidoMl) }} L vendidos até aqui.</p>
        </template>
        <template v-else-if="previa">
          <div class="prev-cab">
            <p class="prev-tit">{{ pct(previa.rendimento) }} <small>de rendimento</small></p>
            <span class="selo" :class="avaliacao!.tom">{{ avaliacao!.rotulo }}</span>
          </div>
          <div class="barra" aria-hidden="true">
            <i class="vend" :style="{ width: `${Math.min(100, previa.rendimento ?? 0)}%` }" />
            <i class="norm" :style="{ width: `${Math.min(100, ((previa.perdaNormalMl ?? 0) / previa.volumeMl) * 100)}%` }" />
          </div>
          <p class="prev-txt">
            {{ litros(previa.vendidoMl) }} L vendidos de {{ litrosCurto(previa.volumeMl) }} L.
            <template v-if="(previa.desperdicioMl ?? 0) > 0">
              Não viraram copo {{ litros(previa.desperdicioMl) }} L: {{ litros(previa.perdaNormalMl) }} L de espuma e limpeza (normal até {{ pct(previa.perdaPct) }})<template v-if="(previa.perdaExcessoMl ?? 0) > 0"> e <b>{{ litros(previa.perdaExcessoMl) }} L {{ motivo === 'PROBLEMA' ? 'perdidos com o problema' : 'acima do normal' }}</b></template>, {{ moeda(previa.custoDesperdicio) }} de custo.
            </template>
            <template v-else-if="(previa.desperdicioMl ?? 0) < 0">Os copos passam do volume em {{ litros(-(previa.desperdicioMl ?? 0)) }} L.</template>
          </p>
          <p v-if="previa.movidoMl > 0" class="prev-txt">{{ litros(previa.movidoMl) }} L vendidos depois das {{ hora(trocadoEm) }} vão para o barril {{ proximo === 'novo' ? 'novo' : `nº ${proximoNumero}` }}.</p>
        </template>
        <p v-else class="prev-txt">Calculando…</p>
      </section>
      <button type="submit" hidden></button>
    </form>

    <template #rodape>
      <button v-if="resultado" type="button" class="bt bt-primario acao" @click="emit('fechar')">Pronto</button>
      <template v-else>
        <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="confirmar">Confirmar troca</button>
      </template>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="./dialogos.css"></style>
<style scoped>
.troca {
  display: grid;
  gap: 20px;
}
.tres {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
.linha-sobra {
  display: flex;
  gap: 8px;
}
.linha-sobra .entrada {
  flex: 1;
}
.dica {
  margin: 0;
  font-size: 12.5px;
  color: var(--cor-texto-apagado);
}
.escolhas {
  display: grid;
  gap: 6px;
}
.escolhas button {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 12px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.escolhas button > span:last-child {
  display: grid;
  gap: 1px;
}
.escolhas strong {
  font-size: 14px;
}
.escolhas small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.escolhas .marca {
  flex: none;
  width: 18px;
  height: 18px;
  border: 2px solid var(--cor-linha);
  border-radius: 50%;
}
.escolhas button.ativa {
  border-color: var(--cor-texto);
}
.escolhas button.ativa .marca {
  border: 5px solid var(--cor-texto);
}
.previa {
  display: grid;
  gap: 8px;
  padding: 14px;
  border-radius: var(--raio-m);
  background: var(--cor-carrinho);
}
.prev-cab {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}
.prev-tit {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
}
.prev-tit small {
  white-space: nowrap;
  font-size: 13px;
  font-weight: 400;
  color: var(--cor-texto-apagado);
}
.prev-txt {
  margin: 0;
  font-size: 13px;
  line-height: 1.45;
  color: var(--cor-texto-apagado);
}
.prev-txt b {
  color: var(--cor-texto);
}
.barra {
  display: flex;
  height: 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  overflow: hidden;
}
.barra i {
  flex: none;
  height: 100%;
}
.barra .vend {
  background: var(--cor-chopp);
}
.barra .norm {
  margin-left: 2px;
  background: repeating-linear-gradient(135deg, color-mix(in srgb, var(--cor-chopp) 45%, transparent) 0 3px, transparent 3px 6px);
}
.resultado {
  display: grid;
  gap: 12px;
  justify-items: start;
}
.grande {
  margin: 0;
  font-size: 34px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.grande small {
  font-size: 15px;
  font-weight: 400;
  color: var(--cor-texto-apagado);
}
.contas {
  width: 100%;
  margin: 0;
  display: grid;
  gap: 0;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  overflow: hidden;
}
.contas div {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 14px;
  font-size: 14px;
}
.contas div + div {
  border-top: 1px solid var(--cor-linha);
}
.contas dt {
  color: var(--cor-texto-apagado);
}
.contas dd {
  margin: 0;
  font-weight: 700;
}
.contas .forte dt,
.contas .forte dd {
  color: var(--cor-alerta);
}
@media (max-width: 700px) {
  .tres {
    grid-template-columns: minmax(0, 1fr);
  }
  .tres button {
    display: flex;
    align-items: baseline;
    gap: 8px;
  }
}
</style>
