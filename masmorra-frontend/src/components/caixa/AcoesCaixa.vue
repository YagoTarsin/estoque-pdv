<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import FolhaAcoes, { type AcaoFolha } from '@/components/comum/FolhaAcoes.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { caixaApi } from '@/services/caixa/caixa'
import { useAuthStore } from '@/stores/auth'
import { useAvisoStore } from '@/stores/aviso'
import { useCaixaStore } from '@/stores/caixa'
import { useTerminalStore } from '@/stores/terminal'
import { hora, lerNumero } from '@/utils/formatacao'
import DialogFecharCaixa from './DialogFecharCaixa.vue'
import DialogHistoricoCaixa from './DialogHistoricoCaixa.vue'
import DialogMovimento from './DialogMovimento.vue'
import ResumoCaixa from './ResumoCaixa.vue'

/**
 * Controle do caixa no cabeçalho do Caixa.
 * - `botao` (computador): "Abrir caixa" ou o botão "Caixa ▾" com lista suspensa.
 * - `status`: a própria linha de status ("● Aberto às 18:00 · admin ▾") é o botão do caixa. No computador abre uma
 *   lista suspensa com as ações descritas (e mostra "Abrir caixa" ao lado quando fechado); no celular, a folha de ações.
 * Cada ação abre a sua tela: resumo, sangria/reforço, fechamento e caixas anteriores.
 */
const props = withDefaults(defineProps<{ variante?: 'botao' | 'status' }>(), { variante: 'botao' })
const celular = useCelular()
const caixa = useCaixaStore()
const terminal = useTerminalStore()
const auth = useAuthStore()
const aviso = useAvisoStore()
const { pode } = usePermissao()

type Dialogo = 'abrir' | 'movimento' | 'fechar' | 'ver' | 'historico' | null
const dialogo = ref<Dialogo>(null)
const enviando = ref(false)
const erro = ref('')
const troco = ref('')
const operador = ref('')

const aberto = computed(() => caixa.atual)
const menuAberto = ref(false)
const textoStatus = computed(() => {
  const t = caixa.atual?.turno
  const base = t ? `Aberto às ${hora(t.abertoEm)} · ${t.operador}` : 'Caixa fechado'
  return celular.value ? base : `${base} · Terminal ${terminal.codigo}`
})
/** Mesmas ações da lista suspensa, para a folha do celular. */
const acoesFolha = computed<AcaoFolha[]>(() => {
  const lista: AcaoFolha[] = []
  if (!aberto.value && pode('CAIXA_ABRIR')) lista.push({ id: 'abrir', rotulo: 'Abrir caixa', descricao: 'Informe o troco inicial da gaveta', icone: 'abrir', destaque: true })
  if (pode('CAIXA_VER') && aberto.value) lista.push({ id: 'ver', rotulo: 'Ver resumo do caixa', descricao: 'Vendas e dinheiro esperado na gaveta', icone: 'resumo' })
  if (pode('CAIXA_MOVIMENTAR') && aberto.value) lista.push({ id: 'movimento', rotulo: 'Sangria / reforço', descricao: 'Retirar ou colocar dinheiro na gaveta', icone: 'movimento' })
  if (pode('CAIXA_HISTORICO')) lista.push({ id: 'historico', rotulo: 'Caixas anteriores', descricao: 'Turnos dos últimos 7 dias', icone: 'historico' })
  if (aberto.value && pode('CAIXA_FECHAR')) lista.push({ id: 'fechar', rotulo: 'Fechar caixa', descricao: 'Conferir os valores e encerrar o turno', icone: 'fechar', perigo: true })
  return lista
})
const subtituloFolha = computed(() => {
  const t = caixa.atual?.turno
  return t ? `Aberto às ${hora(t.abertoEm)} por ${t.operador}` : 'Nenhum caixa aberto neste momento'
})

const ancora = ref<HTMLElement | null>(null)
function fora(e: MouseEvent) {
  if (menuAberto.value && ancora.value && !ancora.value.contains(e.target as Node)) menuAberto.value = false
}
onMounted(() => document.addEventListener('mousedown', fora))
onBeforeUnmount(() => document.removeEventListener('mousedown', fora))

async function abrirDialogo(d: Dialogo) {
  menuAberto.value = false
  erro.value = ''
  if (d === 'abrir') {
    troco.value = ''
    operador.value = auth.nome
  }
  // resumo, sangria e fechamento usam os números do momento
  if ((d === 'ver' || d === 'movimento' || d === 'fechar') && aberto.value) await caixa.recarregar()
  if (d === 'ver' && !aberto.value) {
    if (pode('CAIXA_HISTORICO')) d = 'historico'
    else return aviso.mostrar('Não há caixa aberto no momento.', 'info')
  }
  dialogo.value = d
}

async function concluido(mensagem: string) {
  dialogo.value = null
  await caixa.recarregar()
  aviso.sucesso(mensagem)
}

async function abrirCaixa() {
  enviando.value = true
  erro.value = ''
  try {
    await caixaApi.abrir(lerNumero(troco.value) ?? 0, operador.value)
    await concluido('Caixa aberto')
  } catch (e) {
    erro.value = mensagemDeErro(e)
  } finally {
    enviando.value = false
  }
}
</script>

<template>
  <div ref="ancora" class="controle" :class="{ 'em-status': props.variante === 'status' }">
    <template v-if="props.variante === 'status'">
      <button type="button" class="status-caixa" :class="{ ativo: menuAberto && !celular }" :aria-expanded="menuAberto" aria-haspopup="menu" @click="menuAberto = !menuAberto">
        <i :class="{ aberto }" aria-hidden="true" />
        <span class="texto-status">{{ textoStatus }}</span>
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M6 9l6 6 6-6" /></svg>
      </button>
      <button v-if="!celular && !aberto && pode('CAIXA_ABRIR')" type="button" class="bt bt-primario" @click="abrirDialogo('abrir')">Abrir caixa</button>
    </template>
    <template v-else>
      <button v-if="!aberto && pode('CAIXA_ABRIR')" type="button" class="bt bt-primario" @click="abrirDialogo('abrir')">Abrir caixa</button>
      <button v-else type="button" class="bt" :aria-expanded="menuAberto" @click="menuAberto = !menuAberto">
        Caixa
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" aria-hidden="true"><path d="M6 9l6 6 6-6" /></svg>
      </button>
    </template>
    <!-- computador: lista suspensa com as mesmas ações (e descrições) da folha do celular -->
    <div v-if="menuAberto && !celular" class="pop" role="menu">
      <p class="cab-pop">{{ subtituloFolha }}</p>
      <button
        v-for="a in acoesFolha"
        :key="a.id"
        type="button"
        role="menuitem"
        :class="{ perigo: a.perigo, destaque: a.destaque }"
        :disabled="a.desativado"
        @click="abrirDialogo(a.id as Dialogo)"
      >
        <strong>{{ a.rotulo }}</strong>
        <small v-if="a.descricao">{{ a.descricao }}</small>
      </button>
    </div>
  </div>

  <FolhaAcoes v-if="menuAberto && celular" titulo="Caixa" :subtitulo="subtituloFolha" :acoes="acoesFolha" @fechar="menuAberto = false" @escolher="(id) => abrirDialogo(id as Dialogo)" />

  <ModalBase v-if="dialogo === 'abrir'" titulo="Abrir caixa" largura="380px" @fechar="dialogo = null">
    <p class="sub-caixa">Informe o dinheiro que já está na gaveta (troco inicial).</p>
    <form class="form-linhas" @submit.prevent="abrirCaixa">
      <label for="cx-troco" class="campo-rotulo">TROCO INICIAL (R$):</label>
      <input id="cx-troco" v-model="troco" v-dinheiro class="entrada" inputmode="decimal" placeholder="R$ 0,00" autofocus />
      <span class="campo-rotulo">OPERADOR:</span>
      <strong>{{ operador || '—' }}</strong>
      <button type="submit" hidden></button>
    </form>
    <p v-if="erro" class="erro">{{ erro }}</p>
    <template #rodape>
      <button type="button" class="btn" @click="dialogo = null">CANCELAR</button>
      <button type="button" class="btn btn-primario" :disabled="enviando" @click="abrirCaixa">ABRIR CAIXA</button>
    </template>
  </ModalBase>

  <ModalBase v-if="dialogo === 'ver' && aberto" titulo="Resumo do caixa" :subtitulo="`Turno aberto às ${hora(aberto.turno.abertoEm)} por ${aberto.turno.operador}`" largura="860px" @fechar="dialogo = null">
    <ResumoCaixa :caixa="aberto" />
    <template #rodape>
      <button v-if="pode('CAIXA_HISTORICO')" type="button" class="bt acao" @click="abrirDialogo('historico')">Caixas anteriores</button>
      <button type="button" class="bt bt-primario acao" @click="dialogo = null">Fechar</button>
    </template>
  </ModalBase>

  <DialogMovimento v-if="dialogo === 'movimento' && aberto" :caixa="aberto" @fechar="dialogo = null" @concluido="concluido" />
  <DialogFecharCaixa v-if="dialogo === 'fechar' && aberto" :caixa="aberto" @fechar="dialogo = null" @concluido="concluido" />
  <DialogHistoricoCaixa v-if="dialogo === 'historico'" @fechar="dialogo = null" />
</template>

<style scoped>
.status-caixa {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  max-width: 100%;
  height: 42px;
  padding: 0 12px 0 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel);
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 14px;
  font-weight: 500;
  white-space: nowrap;
  cursor: pointer;
  transition: border-color var(--transicao);
}
.status-caixa:hover,
.status-caixa.ativo {
  border-color: var(--cor-texto-apagado);
}
.texto-status {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}
.status-caixa svg {
  flex: none;
  width: 16px;
  height: 16px;
  color: var(--cor-texto-apagado);
}
.status-caixa:active {
  background: var(--cor-painel-2);
}
.status-caixa i {
  flex: none;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--cor-perigo);
}
.status-caixa i.aberto {
  background: var(--cor-sucesso);
}
.controle {
  position: relative;
}
.controle.em-status {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.pop {
  position: absolute;
  right: 0;
  top: 48px;
  z-index: 30;
  width: 290px;
  padding: 6px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel);
  box-shadow: 0 16px 40px var(--cor-sombra);
}
.em-status .pop {
  left: 0;
  right: auto;
}
.cab-pop {
  margin: 0;
  padding: 8px 10px 6px;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.pop button {
  display: grid;
  gap: 2px;
  width: 100%;
  padding: 10px;
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto);
  text-align: left;
  font-size: 14px;
  cursor: pointer;
}
.pop button:hover:not(:disabled) {
  background: var(--cor-painel-2);
}
.pop button:disabled {
  opacity: 0.45;
}
.pop strong {
  font-weight: 600;
}
.pop small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.pop .perigo {
  color: var(--cor-perigo);
}
.pop .destaque strong {
  color: var(--cor-destaque);
}
.erro {
  margin: 0;
  min-height: 18px;
  color: var(--cor-perigo);
}
.sub-caixa {
  margin: 0;
  color: var(--cor-texto-apagado);
  font-size: 12px;
}
.form-linhas {
  display: grid;
  grid-template-columns: auto 1fr;
  gap: 10px 12px;
  align-items: center;
}
.acao {
  min-width: 140px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .acao {
    min-width: 0;
  }
}
</style>
