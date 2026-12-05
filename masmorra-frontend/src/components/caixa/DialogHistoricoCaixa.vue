<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { ehCelular } from '@/composables/useCelular'
import { caixaApi, type CaixaDetalhe } from '@/services/caixa/caixa'
import { prenderVoltar } from '@/utils/voltar'
import { diaCurto, hora, moeda } from '@/utils/formatacao'
import { classeDiferenca, textoDiferenca } from './conferencia'
import ResumoCaixa from './ResumoCaixa.vue'

/** Turnos dos últimos 7 dias em cartões (dia, horário, operador, vendido, conferência do dinheiro); tocar abre o resumo. */
const emit = defineEmits<{ fechar: [] }>()

const lista = ref<CaixaDetalhe[]>([])
const carregando = ref(true)
const erro = ref('')
const selecionado = ref<CaixaDetalhe | null>(null)

const titulo = computed(() => (selecionado.value ? `Caixa de ${diaCurto(selecionado.value.turno.abertoEm)}` : 'Caixas anteriores'))
const subtitulo = computed(() =>
  selecionado.value ? `${hora(selecionado.value.turno.abertoEm)} → ${selecionado.value.turno.fechadoEm ? hora(selecionado.value.turno.fechadoEm) : 'em aberto'} · ${selecionado.value.turno.operador}` : 'Turnos dos últimos 7 dias',
)

onMounted(async () => {
  try {
    lista.value = await caixaApi.historico()
  } catch (e) {
    erro.value = mensagemDeErro(e)
  } finally {
    carregando.value = false
  }
})

// no celular o "voltar" do aparelho sai do resumo e volta para a lista (em vez de fechar a janela)
let soltarDetalhe: (() => void) | null = null
watch(selecionado, (atual, antes) => {
  if (atual && !antes && ehCelular()) soltarDetalhe = prenderVoltar(() => (selecionado.value = null))
  if (!atual && soltarDetalhe) {
    soltarDetalhe()
    soltarDetalhe = null
  }
})
onBeforeUnmount(() => soltarDetalhe?.())

const minuscula = (t: string) => t.charAt(0).toLowerCase() + t.slice(1)

function voltarOuFechar() {
  if (selecionado.value) selecionado.value = null
  else emit('fechar')
}
</script>

<template>
  <ModalBase :titulo="titulo" :subtitulo="subtitulo" largura="820px" @fechar="voltarOuFechar">
    <ResumoCaixa v-if="selecionado" :caixa="selecionado" />
    <template v-else>
      <p v-if="carregando" class="apagado">Carregando…</p>
      <p v-else-if="erro" class="erro">{{ erro }}</p>
      <p v-else-if="!lista.length" class="apagado">Nenhum caixa nos últimos 7 dias.</p>
      <div v-else class="lista numeros">
        <button v-for="c in lista" :key="c.turno.id" type="button" class="turno" @click="selecionado = c">
          <span class="dia">
            <strong>{{ diaCurto(c.turno.abertoEm) }}</strong>
            <small>{{ hora(c.turno.abertoEm) }} → {{ c.turno.fechadoEm ? hora(c.turno.fechadoEm) : 'agora' }}</small>
          </span>
          <span class="quem">
            <small>Operador</small>
            <b>{{ c.turno.operador }}</b>
          </span>
          <span class="vendido">
            <small>{{ c.resumo.quantidadeVendas }} {{ c.resumo.quantidadeVendas === 1 ? 'venda' : 'vendas' }}</small>
            <b>{{ moeda(c.resumo.totalVendas) }}</b>
          </span>
          <span class="estado">
            <span v-if="c.turno.situacao === 'ABERTO'" class="selo aberto"><i aria-hidden="true" />Aberto</span>
            <span v-else class="selo" :class="classeDiferenca(c.resumo.dinheiro.diferenca)">{{ c.resumo.dinheiro.diferenca === null ? 'Fechado' : `Dinheiro: ${minuscula(textoDiferenca(c.resumo.dinheiro.diferenca))}` }}</span>
          </span>
          <svg class="seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
        </button>
      </div>
    </template>
    <template #rodape>
      <button v-if="selecionado" type="button" class="bt acao" @click="selecionado = null">Voltar à lista</button>
      <button type="button" class="bt bt-primario acao" @click="emit('fechar')">Fechar</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.apagado {
  margin: 0;
  color: var(--cor-texto-apagado);
}
.erro {
  margin: 0;
  color: var(--cor-perigo);
}
.lista {
  display: grid;
  gap: 8px;
}
.turno {
  display: grid;
  grid-template-columns: 1.2fr 1fr 1fr auto 18px;
  align-items: center;
  gap: 16px;
  padding: 14px 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--transicao);
}
.turno:hover {
  border-color: var(--cor-texto-apagado);
}
.turno > span {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.turno small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.dia strong {
  font-size: 15px;
  text-transform: capitalize;
}
.vendido b {
  font-size: 16px;
}
.estado {
  justify-items: end;
}
.selo {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 12px;
  font-weight: 700;
  color: var(--cor-texto-apagado);
  white-space: nowrap;
}
.selo i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--cor-sucesso);
}
.selo.aberto {
  color: var(--cor-sucesso);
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
.seta {
  color: var(--cor-texto-apagado);
}
.acao {
  min-width: 140px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
/* celular: cartão em duas linhas — dia e situação em cima; operador e vendido embaixo */
@media (max-width: 700px) {
  .turno {
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas: 'dia estado' 'quem vendido';
    gap: 12px;
    padding: 14px;
  }
  .dia {
    grid-area: dia;
  }
  .estado {
    grid-area: estado;
    align-self: start;
  }
  .quem {
    grid-area: quem;
  }
  .vendido {
    grid-area: vendido;
    justify-items: end;
  }
  .seta {
    display: none;
  }
  .acao {
    min-width: 0;
  }
}
</style>
