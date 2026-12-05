<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import TutorialSimples from '@/components/comum/TutorialSimples.vue'
import { useTutorial } from '@/composables/useTutorial'
import { estoqueApi, type TipoPerda } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { TUTORIAL_TIPOS_PERDA } from './tutoriais'

/** Motivos de perda usados no Estoque e no "fechar conta como perda". Os do sistema não podem ser excluídos. */
const emit = defineEmits<{ fechar: [] }>()
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial()
const dialogo = useDialogoStore()
const aviso = useAvisoStore()
const tipos = ref<TipoPerda[]>([])
const carregou = ref(false)
const novo = ref<{ nome: string; consumoProprio: boolean } | null>(null)
const salvando = ref(false)

async function atualizarLista() {
  tipos.value = await estoqueApi.tiposPerda()
  carregou.value = true
}

async function criar() {
  const n = novo.value!
  if (!n.nome.trim()) return
  salvando.value = true
  try {
    await estoqueApi.criarTipoPerda(n.nome.trim(), n.consumoProprio)
    aviso.sucesso('Tipo de perda criado')
    novo.value = null
    await atualizarLista()
  } catch (e) {
    aviso.erro(mensagemDeErro(e) || 'Este tipo já existe.')
  } finally {
    salvando.value = false
  }
}

async function excluir(t: TipoPerda) {
  if (!(await dialogo.confirmar('Excluir tipo de perda', `Excluir "${t.nome}"? As perdas já registradas com ele continuam no histórico.`))) return
  try {
    await estoqueApi.excluirTipoPerda(t.id)
    aviso.sucesso('Tipo excluído')
    await atualizarLista()
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}

onMounted(atualizarLista)
</script>

<template>
  <ModalBase titulo="Tipos de perda" subtitulo="Motivos para registrar perdas e consumo da casa" largura="560px" @fechar="emit('fechar')">
    <template #acoes><BotaoAjuda chave="tipos-perda" rotulo="Como usar os tipos de perda" @abrir="abrirTutorial" /></template>
    <div class="gerenciador">
      <div class="barra">
        <span class="contagem">{{ tipos.length }} {{ tipos.length === 1 ? 'tipo' : 'tipos' }}</span>
        <button type="button" data-tutorial="perda-novo" class="bt bt-primario novo" @click="novo = { nome: '', consumoProprio: false }">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
          Novo tipo
        </button>
      </div>

      <ul v-if="tipos.length" class="lista-aj">
        <li v-for="t in tipos" :key="t.id" class="linha-aj">
          <span class="avatar" :class="{ casa: t.consumoProprio }" aria-hidden="true">
            <svg v-if="t.consumoProprio" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linejoin="round"><path d="M4 11l8-7 8 7v9H4z" /><path d="M10 20v-6h4v6" /></svg>
            <svg v-else width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
          </span>
          <span class="texto-aj">
            <strong>{{ t.nome }}</strong>
            <small>{{ t.consumoProprio ? 'Consumo da casa — não conta como prejuízo' : 'Conta como perda (prejuízo)' }}</small>
          </span>
          <span v-if="t.codigoSistema" class="chip-aj" title="Usado automaticamente pelo sistema">Do sistema</span>
          <button v-else type="button" class="icone-aj perigo" :aria-label="`Excluir ${t.nome}`" title="Excluir" @click="excluir(t)">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
          </button>
        </li>
      </ul>
      <div v-else-if="carregou" class="vazio-aj"><strong>Nenhum tipo cadastrado</strong></div>
      <p class="explica">Os tipos "Do sistema" são usados sozinhos (sobra de barril, quebra de inventário) e não podem ser excluídos.</p>
    </div>

    <template #rodape>
      <button type="button" class="bt bt-primario acao" @click="emit('fechar')">Concluir</button>
    </template>

    <ModalBase v-if="novo" titulo="Novo tipo de perda" largura="460px" @fechar="novo = null">
      <form class="form-aj" @submit.prevent="criar">
        <label class="campo">
          <span class="campo-rotulo">Nome</span>
          <input v-model="novo.nome" class="entrada grande" maxlength="60" autocomplete="off" placeholder="Ex.: Calote, Cortesia" autofocus />
        </label>
        <label class="chave-aj">
          <span><strong>É consumo da casa</strong><small>O que a equipe consome ou cortesias: aparece à parte, não como prejuízo</small></span>
          <input v-model="novo.consumoProprio" type="checkbox" />
          <span class="trilho-chave" aria-hidden="true"><i /></span>
        </label>
        <button type="submit" hidden></button>
      </form>
      <template #rodape>
        <button type="button" class="bt acao" @click="novo = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvando || !novo.nome.trim()" @click="criar">Criar tipo</button>
      </template>
    </ModalBase>
  </ModalBase>
  <TutorialSimples v-if="tutorialAberto" v-model:passo="passoTutorial" titulo="Tipos de perda" :passos="TUTORIAL_TIPOS_PERDA" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
  <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
</template>

<style scoped src="./ajustes.css"></style>
<style scoped>
.avatar {
  color: var(--cor-alerta);
}
.avatar.casa {
  color: var(--cor-texto-apagado);
}
</style>
