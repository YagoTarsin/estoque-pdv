<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import TutorialSimples from '@/components/comum/TutorialSimples.vue'
import { useTutorial } from '@/composables/useTutorial'
import { terminaisApi, type Terminal } from '@/services/config/terminais'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { useTerminalStore } from '@/stores/terminal'
import { hora } from '@/utils/formatacao'
import { TUTORIAL_IMPRESSORA } from './tutoriais'

/**
 * Configurar impressora deste computador (como no app desktop): a principal (comprovante, ficha de consumo e comanda
 * geral) e a da cozinha. A lista vem do agente de impressão instalado neste PC.
 */
const emit = defineEmits<{ fechar: [] }>()
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial()
const terminal = useTerminalStore()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()

const NENHUMA = '(nenhuma impressora encontrada neste computador)'
const atual = ref<Terminal | null>(null)
const principal = ref({ habilitada: true, nome: '' })
const cozinha = ref({ habilitada: false, nome: '' })
const salvando = ref(false)
const token = ref<string | null>(null)
const copiado = ref(false)

async function copiar() {
  try {
    await navigator.clipboard.writeText(`token=${token.value}`)
    copiado.value = true
    setTimeout(() => (copiado.value = false), 2000)
  } catch {
    aviso.erro('Não foi possível copiar: selecione e copie o texto')
  }
}

function opcoes(escolhida: string) {
  const nomes = [...(atual.value?.impressorasDisponiveis ?? [])]
  if (escolhida && !nomes.includes(escolhida)) nomes.unshift(escolhida) // mantém a configurada mesmo se não detectada agora
  return nomes.length ? nomes : [NENHUMA]
}
const opcoesPrincipal = computed(() => opcoes(principal.value.nome))
const opcoesCozinha = computed(() => opcoes(cozinha.value.nome))

const agente = computed(() => {
  const t = atual.value
  if (!t?.temToken) return { ok: false, texto: 'Instale o agente para imprimir.' }
  const visto = t.vistoEm ? Date.now() - new Date(t.vistoEm).getTime() < 90_000 : false
  return visto
    ? { ok: true, texto: `Visto às ${hora(t.vistoEm)}.` }
    : { ok: false, texto: t.vistoEm ? `Visto por último às ${hora(t.vistoEm)}.` : 'Ainda não se conectou.' }
})

async function carregar() {
  atual.value = await terminaisApi.porCodigo(terminal.codigo)
  const t = atual.value
  principal.value = { habilitada: t?.imprimePrincipal ?? true, nome: t?.impressoraPrincipal ?? '' }
  cozinha.value = { habilitada: t?.imprimeCozinha ?? false, nome: t?.impressoraCozinha ?? '' }
  if (!principal.value.nome) principal.value.nome = opcoesPrincipal.value[0]
  if (!cozinha.value.nome) cozinha.value.nome = opcoesCozinha.value[0]
}

const nomeValido = (n: string) => (n && n !== NENHUMA ? n : null)

async function gravar() {
  atual.value = await terminaisApi.configurarImpressoras(terminal.codigo, {
    imprimePrincipal: principal.value.habilitada, impressoraPrincipal: nomeValido(principal.value.nome),
    imprimeCozinha: cozinha.value.habilitada, impressoraCozinha: nomeValido(cozinha.value.nome),
  })
}

async function salvar() {
  salvando.value = true
  try {
    await gravar()
    emit('fechar')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function gerarToken() {
  if (atual.value?.temToken && !(await dialogo.confirmar('Novo token', 'Gerar um novo token desconecta o agente que está usando o atual. Continuar?'))) return
  try {
    if (!atual.value) await gravar()
    token.value = await terminaisApi.gerarToken(atual.value!.id)
    await carregar()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}

async function testar() {
  try {
    await gravar()
    await terminaisApi.teste(atual.value!.id)
    aviso.sucesso('Página de teste enviada para a impressora principal')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}

onMounted(carregar)
</script>

<template>
  <ModalBase titulo="Impressoras" :subtitulo="`Deste computador · terminal ${terminal.codigo}`" largura="600px" @fechar="emit('fechar')">
    <template #acoes><BotaoAjuda chave="impressoras" rotulo="Como usar as impressoras" @abrir="abrirTutorial" /></template>
    <div class="gerenciador">
      <!-- agente de impressão -->
      <section class="agente" data-tutorial="imp-agente" :class="agente.ok ? 'ligado' : 'desligado'">
        <span class="status" aria-hidden="true"><i /></span>
        <span class="agente-texto">
          <strong>{{ agente.ok ? 'Agente conectado' : atual?.temToken ? 'Agente desligado' : 'Agente não instalado' }}</strong>
          <small>{{ agente.texto }} No sistema web, quem imprime é o agente instalado neste computador.</small>
        </span>
        <span class="agente-acoes">
          <button type="button" class="bt pequeno" @click="gerarToken">{{ atual?.temToken ? 'Novo token' : 'Instalar agente' }}</button>
          <button type="button" data-tutorial="imp-teste" class="bt pequeno" :disabled="!atual" @click="testar">Imprimir teste</button>
        </span>
      </section>

      <!-- principal -->
      <section class="impressora" data-tutorial="imp-principal">
        <label class="chave-aj">
          <span><strong>Impressora principal</strong><small>Comprovante, ficha de consumo e comanda geral</small></span>
          <input v-model="principal.habilitada" type="checkbox" />
          <span class="trilho-chave" aria-hidden="true"><i /></span>
        </label>
        <label class="campo" :class="{ apagada: !principal.habilitada }">
          <span class="campo-rotulo">Impressora</span>
          <select v-model="principal.nome" class="entrada" :disabled="!principal.habilitada"><option v-for="n in opcoesPrincipal" :key="n" :value="n">{{ n }}</option></select>
        </label>
      </section>

      <!-- cozinha -->
      <section class="impressora">
        <label class="chave-aj">
          <span><strong>Impressora da cozinha</strong><small>Só a comanda dos itens de cozinha. Desligada ou fora do ar, essa comanda sai na principal.</small></span>
          <input v-model="cozinha.habilitada" type="checkbox" />
          <span class="trilho-chave" aria-hidden="true"><i /></span>
        </label>
        <label class="campo" :class="{ apagada: !cozinha.habilitada }">
          <span class="campo-rotulo">Impressora</span>
          <select v-model="cozinha.nome" class="entrada" :disabled="!cozinha.habilitada"><option v-for="n in opcoesCozinha" :key="n" :value="n">{{ n }}</option></select>
        </label>
      </section>
    </div>

    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">Salvar</button>
    </template>

    <ModalBase v-if="token" titulo="Token do agente" subtitulo="Copie agora: ele não aparece de novo" largura="560px" @fechar="token = null">
      <div class="gerenciador">
        <div class="token">
          <code>token={{ token }}</code>
          <button type="button" class="bt pequeno" @click="copiar">{{ copiado ? 'Copiado ✓' : 'Copiar' }}</button>
        </div>
        <ol class="passos">
          <li>No computador deste terminal, abra a pasta <b>agente-impressao</b> do backend.</li>
          <li>Copie <b>agente.properties.exemplo</b> para <b>agente.properties</b>.</li>
          <li>Cole a linha acima no arquivo e rode <b>iniciar-agente.bat</b>.</li>
          <li>Em até 1 minuto as impressoras deste computador aparecem na lista.</li>
        </ol>
      </div>
      <template #rodape>
        <button type="button" class="bt bt-primario acao" @click="token = null">Pronto</button>
      </template>
    </ModalBase>
  </ModalBase>
  <TutorialSimples v-if="tutorialAberto" v-model:passo="passoTutorial" titulo="Impressoras" :passos="TUTORIAL_IMPRESSORA" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
  <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
</template>

<style scoped src="./ajustes.css"></style>
<style scoped>
.agente {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.status {
  flex: none;
  display: grid;
  place-items: center;
  width: 36px;
  height: 36px;
  border-radius: 12px;
  background: var(--cor-painel-2);
}
.status i {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--cor-texto-apagado);
}
.ligado .status i {
  background: var(--cor-sucesso);
  box-shadow: 0 0 0 4px color-mix(in srgb, var(--cor-sucesso) 22%, transparent);
}
.agente-texto {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.agente-texto strong {
  font-size: 14px;
}
.ligado .agente-texto strong {
  color: var(--cor-sucesso);
}
.agente-texto small {
  font-size: 12px;
  line-height: 1.4;
  color: var(--cor-texto-apagado);
}
.agente-acoes {
  flex: none;
  display: grid;
  gap: 6px;
}
.bt.pequeno {
  height: 34px;
  padding: 0 14px;
  border-radius: 10px;
  font-size: 13px;
  font-weight: 600;
}
.impressora {
  display: grid;
  gap: 10px;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
}
.impressora .campo {
  padding: 0 10px 10px;
}
.apagada {
  opacity: 0.5;
}
.token {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border-radius: var(--raio-m);
  background: var(--cor-carrinho);
}
.token code {
  flex: 1;
  min-width: 0;
  font-size: 13px;
  user-select: all;
  word-break: break-all;
}
.passos {
  margin: 0;
  padding-left: 20px;
  display: grid;
  gap: 8px;
  font-size: 14px;
  line-height: 1.45;
  color: var(--cor-texto-apagado);
}
.passos b {
  color: var(--cor-texto);
  font-weight: 600;
}
@media (max-width: 700px) {
  .agente {
    flex-wrap: wrap;
  }
  .agente-acoes {
    flex: 1 1 100%;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
