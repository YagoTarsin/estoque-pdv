<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { mensagemDeErro } from '@/api/http'
import BotaoAjuda from '@/components/comum/BotaoAjuda.vue'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import TutorialSimples from '@/components/comum/TutorialSimples.vue'
import { useTutorial } from '@/composables/useTutorial'
import { TUTORIAL_USUARIOS } from '@/modules/configuracoes/tutoriais'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { acessoApi, type Perfil, type Permissao, type Usuario } from '@/services/acesso/acesso'
import { useAuthStore } from '@/stores/auth'
import { useAvisoStore } from '@/stores/aviso'
import { tempoDesde } from '@/utils/formatacao'
import PerfilPainel from './PerfilPainel.vue'
import UsuarioPainel from './UsuarioPainel.vue'

/** Usuários e permissões (dentro de Ajustes): quem entra no sistema e o que cada perfil pode fazer. */
const { pode } = usePermissao()
const aviso = useAvisoStore()
const auth = useAuthStore()
const router = useRouter()
const { aberto: tutorialAberto, passo: passoTutorial, destaque, abrir: abrirTutorial, mostrar: mostrarNaTela, voltar: voltarAoTutorial } = useTutorial()
const celular = useCelular()

const aba = ref<'usuarios' | 'perfis'>('usuarios')
const usuarios = ref<Usuario[]>([])
const perfis = ref<Perfil[]>([])
const catalogo = ref<Permissao[]>([])
const carregando = ref(true)
const erroCarga = ref('')
const busca = ref('')

const usuarioEmEdicao = ref<Usuario | null | 'novo'>(null)
const perfilEmEdicao = ref<Perfil | null | 'novo'>(null)

const listaUsuarios = computed(() => {
  const t = busca.value.trim().toLowerCase()
  return usuarios.value
    .filter((u) => !t || `${u.nome} ${u.login} ${u.perfilNome}`.toLowerCase().includes(t))
    .sort((a, b) => (a.situacao === b.situacao ? a.nome.localeCompare(b.nome) : a.situacao === 'ATIVO' ? -1 : 1))
})
const ativos = computed(() => usuarios.value.filter((u) => u.situacao === 'ATIVO').length)

async function carregar() {
  carregando.value = true
  erroCarga.value = ''
  try {
    ;[usuarios.value, perfis.value, catalogo.value] = await Promise.all([acessoApi.usuarios(), acessoApi.perfis(), acessoApi.permissoes()])
  } catch (e) {
    erroCarga.value = mensagemDeErro(e)
  } finally {
    carregando.value = false
  }
}

function salvo(texto: string) {
  usuarioEmEdicao.value = null
  perfilEmEdicao.value = null
  aviso.sucesso(texto)
  void carregar()
}

const iniciais = (nome: string) => {
  const p = nome.trim().split(/\s+/)
  return ((p[0]?.[0] ?? '?') + (p.length > 1 ? p[p.length - 1][0] : '')).toUpperCase()
}
const acesso = (u: Usuario) => (u.ultimoLoginEm ? `entrou ${tempoDesde(u.ultimoLoginEm)}` : 'nunca entrou')

onMounted(carregar)
</script>

<template>
  <section class="usuarios">
    <header class="topo">
      <button type="button" class="bt redondo" aria-label="Voltar aos ajustes" title="Voltar aos ajustes" @click="router.push({ name: 'configuracoes' })">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
      </button>
      <div class="titulo">
        <h1>Usuários e permissões</h1>
        <p>{{ ativos }} {{ ativos === 1 ? 'usuário ativo' : 'usuários ativos' }} · {{ perfis.length }} {{ perfis.length === 1 ? 'perfil' : 'perfis' }}</p>
      </div>
      <BotaoAjuda chave="usuarios" rotulo="Como usar usuários e permissões" grande @abrir="abrirTutorial" />
    </header>

    <div class="ferramentas">
      <div class="abas" role="tablist" aria-label="Mostrar">
        <button type="button" role="tab" class="aba" :class="{ ativa: aba === 'usuarios' }" :aria-selected="aba === 'usuarios'" @click="aba = 'usuarios'">
          Usuários <span class="num">{{ usuarios.length }}</span>
        </button>
        <button type="button" role="tab" data-tutorial="usr-aba-perfis" class="aba" :class="{ ativa: aba === 'perfis' }" :aria-selected="aba === 'perfis'" @click="aba = 'perfis'">
          Perfis <span class="num">{{ perfis.length }}</span>
        </button>
      </div>
      <label v-if="aba === 'usuarios'" class="campo-busca busca">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
        <input v-model="busca" aria-label="Buscar usuário" placeholder="Buscar por nome, login ou perfil" />
      </label>
      <span v-else class="espaco" />
      <button v-if="pode('USUARIOS_CRIAR')" type="button" data-tutorial="usr-novo" class="bt bt-primario novo" :aria-label="aba === 'usuarios' ? 'Novo usuário' : 'Novo perfil'" @click="aba === 'usuarios' ? (usuarioEmEdicao = 'novo') : (perfilEmEdicao = 'novo')">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
        <span class="rotulo-novo">{{ aba === 'usuarios' ? 'Novo usuário' : 'Novo perfil' }}</span>
      </button>
    </div>

    <p v-if="erroCarga" class="erro-carga">{{ erroCarga }} <button type="button" class="bt" @click="carregar">Tentar de novo</button></p>
    <p v-else-if="carregando" class="apagado">Carregando…</p>

    <!-- usuários -->
    <template v-else-if="aba === 'usuarios'">
      <ul v-if="listaUsuarios.length" class="lista">
        <li v-for="u in listaUsuarios" :key="u.id">
          <button type="button" class="usuario" :class="{ inativo: u.situacao !== 'ATIVO' }" :disabled="!pode('USUARIOS_EDITAR')" @click="usuarioEmEdicao = u">
            <span class="avatar" aria-hidden="true">{{ iniciais(u.nome) }}</span>
            <span class="quem">
              <strong>{{ u.nome }}<span v-if="u.id === auth.usuarioId" class="voce">você</span></strong>
              <small>{{ u.login }} · {{ acesso(u) }}</small>
            </span>
            <span class="perfil-chip" :class="{ forte: u.perfilFixo }">{{ u.perfilNome }}</span>
            <span v-if="!celular" class="situacao" :class="u.situacao === 'ATIVO' ? 'ativo' : ''">{{ u.situacao === 'ATIVO' ? 'Ativo' : 'Inativo' }}</span>
            <svg v-if="pode('USUARIOS_EDITAR')" class="seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
          </button>
        </li>
      </ul>
      <p v-else class="vazio">Nenhum usuário encontrado.</p>
    </template>

    <!-- perfis -->
    <div v-else class="perfis">
      <button v-for="p in perfis" :key="p.id" type="button" class="perfil" :disabled="p.permissoesFixas || !pode('USUARIOS_EDITAR')" @click="perfilEmEdicao = p">
        <span class="perfil-cab">
          <strong>{{ p.nome }}</strong>
          <span v-if="p.permissoesFixas" class="perfil-chip forte">Acesso total</span>
        </span>
        <span class="descricao">{{ p.descricao || 'Sem descrição' }}</span>
        <span class="barra-perm" role="img" :aria-label="`${p.permissoesFixas ? catalogo.length : p.permissoes.length} de ${catalogo.length} permissões`">
          <i :style="{ width: `${catalogo.length ? ((p.permissoesFixas ? catalogo.length : p.permissoes.length) / catalogo.length) * 100 : 0}%` }" />
        </span>
        <span class="rodape-perfil">
          <span>{{ p.permissoesFixas ? 'Todas as permissões' : `${p.permissoes.length} de ${catalogo.length} permissões` }}</span>
          <span>{{ p.usuarios }} {{ p.usuarios === 1 ? 'usuário' : 'usuários' }}</span>
        </span>
      </button>
    </div>

    <UsuarioPainel v-if="usuarioEmEdicao" :usuario="usuarioEmEdicao === 'novo' ? null : usuarioEmEdicao" :perfis="perfis" @fechar="usuarioEmEdicao = null" @salvo="salvo" />
    <PerfilPainel v-if="perfilEmEdicao" :perfil="perfilEmEdicao === 'novo' ? null : perfilEmEdicao" :catalogo="catalogo" @fechar="perfilEmEdicao = null" @salvo="salvo" />
    <TutorialSimples v-if="tutorialAberto" v-model:passo="passoTutorial" titulo="Usuários e permissões" :passos="TUTORIAL_USUARIOS" @fechar="tutorialAberto = false" @mostrar="mostrarNaTela" />
    <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
  </section>
</template>

<style scoped>
.usuarios {
  min-width: 0;
  padding: 24px 32px 40px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.topo {
  display: flex;
  align-items: center;
  gap: 14px;
}
.redondo {
  flex: none;
  width: 44px;
  height: 44px;
  padding: 0;
  border-radius: 14px;
}
.titulo {
  flex: 1;
  display: grid;
  gap: 2px;
  min-width: 0;
}
h1 {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.titulo p {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.ferramentas {
  display: flex;
  align-items: center;
  gap: 12px;
}
.abas {
  display: flex;
  gap: 2px;
  height: 46px;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: calc(var(--raio-m) + 2px);
  background: var(--cor-painel);
}
.aba {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 0 16px;
  border: 0;
  border-radius: 9px;
  background: none;
  color: var(--cor-texto-apagado);
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.aba .num {
  min-width: 22px;
  height: 20px;
  padding: 0 6px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--cor-painel-2);
  font-size: 12px;
}
.aba.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.aba.ativa .num {
  background: color-mix(in srgb, var(--cor-fundo) 16%, transparent);
}
.busca,
.espaco {
  flex: 1;
  min-width: 0;
}
.busca input {
  height: 46px;
}
.novo {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 46px;
  padding: 0 18px;
  border-radius: 12px;
  font-weight: 600;
  white-space: nowrap;
}

/* usuários */
.lista {
  margin: 0;
  padding: 4px;
  list-style: none;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}
.lista li + li {
  border-top: 1px solid var(--cor-linha);
}
.usuario {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  min-height: 66px;
  padding: 10px 12px;
  border: 0;
  border-radius: 12px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.usuario:hover:not(:disabled) {
  background: var(--cor-painel-2);
}
.usuario:disabled {
  cursor: default;
}
.usuario.inativo {
  opacity: 0.55;
}
.avatar {
  flex: none;
  display: grid;
  place-items: center;
  width: 42px;
  height: 42px;
  border-radius: 14px;
  background: var(--cor-painel-2);
  font-size: 14px;
  font-weight: 700;
}
.quem {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 3px;
}
.quem strong {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 15px;
}
.quem small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.voce {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 11px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.perfil-chip {
  flex: none;
  padding: 4px 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
  white-space: nowrap;
}
.perfil-chip.forte {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.situacao {
  flex: none;
  width: 70px;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.situacao.ativo {
  color: var(--cor-sucesso);
}
.situacao::before {
  content: '';
  display: inline-block;
  width: 7px;
  height: 7px;
  margin-right: 6px;
  border-radius: 50%;
  background: currentColor;
}
.seta {
  flex: none;
  color: var(--cor-texto-apagado);
}

/* perfis */
.perfis {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 14px;
}
.perfil {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 18px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--transicao);
}
.perfil:hover:not(:disabled) {
  border-color: var(--cor-texto-apagado);
}
.perfil:disabled {
  cursor: default;
}
.perfil-cab {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.perfil-cab strong {
  font-size: 16px;
}
.descricao {
  flex: 1;
  font-size: 13px;
  line-height: 1.4;
  color: var(--cor-texto-apagado);
}
.barra-perm {
  height: 6px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  overflow: hidden;
}
.barra-perm i {
  display: block;
  height: 100%;
  border-radius: 999px;
  background: var(--viz-1);
}
.rodape-perfil {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.vazio {
  margin: 0;
  padding: 40px 16px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  text-align: center;
  color: var(--cor-texto-apagado);
}
.erro-carga {
  color: var(--cor-perigo);
}
.apagado {
  color: var(--cor-texto-apagado);
}

@media (max-width: 700px) {
  .usuarios {
    padding: calc(14px + env(safe-area-inset-top)) 14px 96px;
    gap: 14px;
  }
  h1 {
    font-size: 20px;
  }
  .ferramentas {
    flex-wrap: wrap;
    gap: 8px;
  }
  .abas {
    flex: 1;
  }
  .aba {
    flex: 1;
    justify-content: center;
  }
  .busca {
    order: 3;
    flex: 1 1 100%;
  }
  .espaco {
    display: none;
  }
  .novo {
    width: 46px;
    padding: 0;
    justify-content: center;
  }
  .novo svg {
    width: 18px;
    height: 18px;
  }
  .rotulo-novo {
    display: none;
  }
  .usuario {
    gap: 10px;
    padding: 10px 8px;
  }
  .perfil-chip {
    max-width: 110px;
    overflow: hidden;
    text-overflow: ellipsis;
  }
  .perfis {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
