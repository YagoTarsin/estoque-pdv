<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { usePermissao } from '@/composables/usePermissao'
import { acessoApi, type Perfil, type Usuario } from '@/services/acesso/acesso'
import { useAuthStore } from '@/stores/auth'
import { useDialogoStore } from '@/stores/dialogo'

const props = defineProps<{ usuario: Usuario | null; perfis: Perfil[] }>()
const emit = defineEmits<{ fechar: []; salvo: [texto: string] }>()

const { pode } = usePermissao()
const auth = useAuthStore()
const novo = computed(() => props.usuario === null)
const ehVoce = computed(() => props.usuario?.id === auth.usuarioId)

const form = reactive({
  nome: props.usuario?.nome ?? '',
  login: props.usuario?.login ?? '',
  senha: '',
  perfilId: props.usuario?.perfilId ?? props.perfis.find((p) => !p.permissoesFixas)?.id ?? '',
  situacao: props.usuario?.situacao ?? 'ATIVO',
})
const erros = ref<Record<string, string>>({})
const erroGeral = ref('')
const salvando = ref(false)
const verSenha = ref(false)
const dialogo = useDialogoStore()

async function pedirExclusao() {
  if (await dialogo.confirmar('Excluir usuário', `Excluir ${props.usuario?.nome}? Ele não vai mais conseguir entrar.`)) await excluir()
}

async function salvar() {
  salvando.value = true
  erros.value = {}
  erroGeral.value = ''
  try {
    if (novo.value) {
      await acessoApi.criarUsuario({ ...form })
      emit('salvo', 'Usuário cadastrado')
    } else {
      await acessoApi.atualizarUsuario(props.usuario!.id, { ...form, version: props.usuario!.version })
      emit('salvo', 'Usuário atualizado')
    }
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) erroGeral.value = mensagemDeErro(e)
  } finally {
    salvando.value = false
  }
}

async function excluir() {
  salvando.value = true
  try {
    await acessoApi.excluirUsuario(props.usuario!.id)
    emit('salvo', 'Usuário excluído')
  } catch (e) {
    erroGeral.value = mensagemDeErro(e)
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase :titulo="novo ? 'Novo usuário' : 'Editar usuário'" :subtitulo="novo ? 'Quem vai entrar no sistema' : usuario?.login" largura="560px" @fechar="emit('fechar')">
    <form id="form-usuario" class="form-aj" novalidate @submit.prevent="salvar">
      <label class="campo">
        <span class="campo-rotulo">Nome</span>
        <input v-model="form.nome" class="entrada grande" maxlength="80" autocomplete="off" placeholder="Aparece nas vendas e no caixa" :aria-invalid="!!erros.nome" />
        <span class="campo-erro">{{ erros.nome }}</span>
      </label>
      <div class="duas-aj">
        <label class="campo">
          <span class="campo-rotulo">Login</span>
          <input v-model="form.login" class="entrada" maxlength="60" autocomplete="off" autocapitalize="none" :aria-invalid="!!erros.login" />
          <span class="campo-erro">{{ erros.login }}</span>
        </label>
        <label class="campo">
          <span class="campo-rotulo">{{ novo ? 'Senha' : 'Nova senha' }} <i v-if="!novo">(vazio mantém)</i></span>
          <span class="senha">
            <input v-model="form.senha" class="entrada" :type="verSenha ? 'text' : 'password'" autocomplete="new-password" :aria-invalid="!!erros.senha" />
            <button type="button" :aria-label="verSenha ? 'Esconder senha' : 'Mostrar senha'" @click="verSenha = !verSenha">
              <svg v-if="verSenha" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" aria-hidden="true"><path d="M3 3l18 18M10.6 10.6a2 2 0 0 0 2.8 2.8M9.4 5.2A9.7 9.7 0 0 1 12 5c5 0 9 5 9 7a11 11 0 0 1-2.4 3.2M6.2 6.6C4.1 8 3 10.4 3 12c0 2 4 7 9 7a9.3 9.3 0 0 0 4.2-1" /></svg>
              <svg v-else width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" aria-hidden="true"><path d="M3 12s4-7 9-7 9 7 9 7-4 7-9 7-9-7-9-7z" /><circle cx="12" cy="12" r="3" /></svg>
            </button>
          </span>
          <span class="campo-erro">{{ erros.senha }}</span>
        </label>
      </div>
      <div class="campo">
        <span class="campo-rotulo">Perfil</span>
        <div class="opcoes-aj perfis" role="radiogroup" aria-label="Perfil">
          <button v-for="p in perfis" :key="p.id" type="button" role="radio" :aria-checked="form.perfilId === p.id" :class="{ ativa: form.perfilId === p.id }" @click="form.perfilId = p.id">
            <strong>{{ p.nome }}</strong>
            <small>{{ p.descricao || (p.permissoesFixas ? 'Acesso total' : `${p.permissoes.length} permissões`) }}</small>
          </button>
        </div>
        <span class="campo-erro">{{ erros.perfilId }}</span>
      </div>
      <label v-if="!novo" class="chave-aj">
        <span><strong>Ativo</strong><small>{{ ehVoce ? 'Você não pode desativar o próprio usuário' : 'Desligado, o usuário não consegue entrar' }}</small></span>
        <input type="checkbox" :checked="form.situacao === 'ATIVO'" :disabled="ehVoce" @change="form.situacao = ($event.target as HTMLInputElement).checked ? 'ATIVO' : 'INATIVO'" />
        <span class="trilho-chave" aria-hidden="true"><i /></span>
      </label>
      <p v-if="erroGeral" class="erro-geral" role="alert">{{ erroGeral }}</p>
      <button v-if="!novo && !ehVoce && pode('USUARIOS_EXCLUIR')" type="button" class="link-perigo" @click="pedirExclusao">Excluir usuário</button>
    </form>

    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="submit" form="form-usuario" class="bt bt-primario acao" :disabled="salvando">{{ novo ? 'Cadastrar' : 'Salvar' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped>
.senha {
  position: relative;
  display: flex;
}
.senha input {
  flex: 1;
  padding-right: 44px;
}
.senha button {
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  width: 42px;
  display: grid;
  place-items: center;
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.perfis {
  grid-template-columns: repeat(auto-fill, minmax(150px, 1fr));
}
.erro-geral {
  margin: 0;
  color: var(--cor-perigo);
}
</style>
