<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { codigoDoErro, mensagemDeErro } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useMarcaStore } from '@/stores/marca'
import { useTerminalStore } from '@/stores/terminal'

const auth = useAuthStore()
const marca = useMarcaStore()
const terminal = useTerminalStore()
const rota = useRoute()
const router = useRouter()

const login = ref('')
const senha = ref('')
const erro = ref('')
const enviando = ref(false)
const campoLogin = ref<HTMLInputElement | null>(null)
const editandoTerminal = ref(false)
const terminalDigitado = ref(terminal.codigo)
const verSenha = ref(false)
const campoTerminal = ref<HTMLInputElement | null>(null)

async function editarTerminal() {
  terminalDigitado.value = terminal.codigo
  editandoTerminal.value = true
  await nextTick()
  campoTerminal.value?.select()
}

const aviso = computed(() => (rota.query.motivo === 'sessao-encerrada' ? 'Sua sessão terminou. Entre de novo.' : ''))

const MENSAGENS: Record<string, string> = {
  CREDENCIAIS_INVALIDAS: 'Usuário ou senha incorretos.',
  ACESSO_SUSPENSO: 'Seu acesso está inativo. Fale com o administrador.',
}

onMounted(() => {
  campoLogin.value?.focus()
  void marca.carregar()
})

async function entrar() {
  if (enviando.value) return
  erro.value = ''
  if (!login.value.trim() || !senha.value) {
    erro.value = 'Informe o usuário e a senha.'
    return
  }
  enviando.value = true
  try {
    await auth.entrar(login.value, senha.value)
    const destino = typeof rota.query.redirect === 'string' && rota.query.redirect.startsWith('/painel') ? rota.query.redirect : '/painel'
    await router.replace(destino)
  } catch (e) {
    const codigo = codigoDoErro(e)
    erro.value = (codigo && MENSAGENS[codigo]) || mensagemDeErro(e)
    senha.value = ''
    await nextTick()
  } finally {
    enviando.value = false
  }
}

function salvarTerminal() {
  const codigo = terminalDigitado.value.trim().slice(0, 10)
  if (codigo) terminal.codigo = codigo
  editandoTerminal.value = false
}
</script>

<template>
  <main class="login">
    <!-- PC: marca à esquerda; no celular vira o topo -->
    <section class="marca" aria-hidden="true">
      <div class="marca-centro">
        <img :src="marca.logo" alt="" class="logo" />
        <strong class="nome">Sistema {{ terminal.nome }}</strong>
        <span class="sub-marca">Ponto de venda do bar</span>
      </div>
      <ul class="destaques">
        <li><i />Caixa, contas e estoque no mesmo lugar</li>
        <li><i />Funciona no computador e no celular</li>
        <li><i />Finanças com metas e contas a pagar</li>
      </ul>
    </section>

    <section class="lado-form">
      <form class="form" novalidate @submit.prevent="entrar">
        <header class="cabeca">
          <img :src="marca.logo" alt="" class="logo-cel" />
          <span class="nome-cel">Sistema {{ terminal.nome }}</span>
          <h1>Entrar</h1>
          <p>Use seu usuário e senha do sistema</p>
        </header>

        <p v-if="aviso && !erro" class="faixa aviso-sessao" role="status">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M12 7v5l3 2" /></svg>
          {{ aviso }}
        </p>

        <label class="campo">
          <span class="campo-rotulo">Usuário</span>
          <span class="entrada-icone">
            <svg class="icone" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="8" r="4" /><path d="M4 21a8 8 0 0 1 16 0" /></svg>
            <input ref="campoLogin" v-model="login" class="entrada" autocomplete="username" autocapitalize="none" spellcheck="false" placeholder="Seu usuário" :aria-invalid="!!erro" />
          </span>
        </label>
        <label class="campo">
          <span class="campo-rotulo">Senha</span>
          <span class="entrada-icone">
            <svg class="icone" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" aria-hidden="true"><rect x="5" y="11" width="14" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 8 0v4" /></svg>
            <input v-model="senha" class="entrada" :type="verSenha ? 'text' : 'password'" autocomplete="current-password" placeholder="Sua senha" :aria-invalid="!!erro" />
            <button type="button" class="olho" :aria-label="verSenha ? 'Esconder senha' : 'Mostrar senha'" @click="verSenha = !verSenha">
              <svg v-if="verSenha" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" aria-hidden="true"><path d="M3 3l18 18M10.6 10.6a2 2 0 0 0 2.8 2.8M9.4 5.2A9.7 9.7 0 0 1 12 5c5 0 9 5 9 7a11 11 0 0 1-2.4 3.2M6.2 6.6C4.1 8 3 10.4 3 12c0 2 4 7 9 7a9.3 9.3 0 0 0 4.2-1" /></svg>
              <svg v-else width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" aria-hidden="true"><path d="M3 12s4-7 9-7 9 7 9 7-4 7-9 7-9-7-9-7z" /><circle cx="12" cy="12" r="3" /></svg>
            </button>
          </span>
        </label>

        <!-- espaço reservado: a mensagem não empurra o botão -->
        <p class="erro" role="alert">{{ erro }}</p>

        <button type="submit" class="bt bt-primario entrar" :disabled="enviando">
          <span v-if="enviando" class="girando" aria-hidden="true" />
          {{ enviando ? 'Entrando…' : 'Entrar' }}
        </button>

        <footer class="terminal">
          <template v-if="!editandoTerminal">
            <span>Este computador é o <b>Terminal {{ terminal.codigo }}</b></span>
            <button type="button" class="trocar" @click="editarTerminal">Trocar</button>
          </template>
          <span v-else class="terminal-edicao">
            <span>Terminal</span>
            <input ref="campoTerminal" v-model="terminalDigitado" class="entrada" maxlength="10" aria-label="Número do terminal" @keydown.enter.prevent="salvarTerminal" @keydown.esc="editandoTerminal = false" />
            <button type="button" class="bt" @click="salvarTerminal">OK</button>
          </span>
        </footer>
      </form>
    </section>
  </main>
</template>

<style scoped>
.login {
  min-height: 100%;
  display: grid;
  grid-template-columns: minmax(360px, 44%) minmax(0, 1fr);
  background: var(--cor-fundo);
}

/* marca */
.marca {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 48px;
  border-right: 1px solid var(--cor-linha);
  background:
    radial-gradient(120% 80% at 0% 0%, color-mix(in srgb, var(--cor-destaque) 14%, transparent) 0%, transparent 55%),
    var(--cor-painel);
  overflow: hidden;
}
.marca-centro {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  text-align: center;
}
.logo {
  width: min(240px, 60%);
  height: auto;
  margin-bottom: 18px;
}
.nome {
  font-size: 28px;
  font-weight: 800;
  letter-spacing: -0.01em;
}
.sub-marca {
  font-size: 15px;
  color: var(--cor-texto-apagado);
}
.destaques {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 10px;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.destaques li {
  display: flex;
  align-items: center;
  gap: 10px;
}
.destaques i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--cor-destaque);
}

/* formulário */
.lado-form {
  display: grid;
  place-items: center;
  padding: 40px 24px;
}
.form {
  width: min(400px, 100%);
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.cabeca {
  display: grid;
  gap: 6px;
  margin-bottom: 8px;
}
.logo-cel,
.nome-cel {
  display: none;
}
h1 {
  margin: 0;
  font-size: 30px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.cabeca p {
  margin: 0;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.campo {
  display: grid;
  gap: 6px;
}
.entrada-icone {
  position: relative;
  display: flex;
}
.entrada-icone .icone {
  position: absolute;
  left: 16px;
  top: 50%;
  transform: translateY(-50%);
  color: var(--cor-texto-apagado);
  pointer-events: none;
}
.entrada-icone .entrada {
  flex: 1;
  height: 52px;
  padding-left: 46px;
  border-radius: 14px;
  font-size: 16px;
}
.entrada-icone .entrada:focus + .olho,
.entrada-icone:focus-within .icone {
  color: var(--cor-texto);
}
.olho {
  position: absolute;
  top: 0;
  right: 4px;
  bottom: 0;
  width: 44px;
  display: grid;
  place-items: center;
  border: 0;
  background: none;
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.entrada-icone:has(.olho) .entrada {
  padding-right: 50px;
}
.faixa {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 0;
  padding: 10px 14px;
  border-radius: 12px;
  font-size: 13px;
}
.aviso-sessao {
  color: var(--cor-alerta);
  background: color-mix(in srgb, var(--cor-alerta) 10%, var(--cor-painel));
}
.erro {
  margin: -6px 0 -4px;
  min-height: 18px;
  font-size: 13px;
  color: var(--cor-perigo);
}
.entrar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  height: 54px;
  border-radius: 14px;
  font-size: 16px;
  font-weight: 700;
}
.girando {
  width: 16px;
  height: 16px;
  border: 2px solid color-mix(in srgb, currentColor 35%, transparent);
  border-top-color: currentColor;
  border-radius: 50%;
  animation: girar 0.8s linear infinite;
}
@keyframes girar {
  to {
    transform: rotate(360deg);
  }
}
.terminal {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  min-height: 44px;
  margin-top: 8px;
  padding-top: 16px;
  border-top: 1px solid var(--cor-linha);
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.terminal b {
  color: var(--cor-texto);
  font-weight: 600;
}
.trocar {
  padding: 6px 8px;
  border: 0;
  border-radius: 8px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  text-decoration: underline;
  text-underline-offset: 3px;
  cursor: pointer;
}
.terminal-edicao {
  display: flex;
  align-items: center;
  gap: 8px;
}
.terminal-edicao .entrada {
  width: 90px;
  height: 40px;
  text-align: center;
}
.terminal-edicao .bt {
  height: 40px;
  padding: 0 14px;
  border-radius: 10px;
}
.so-leitor {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
}

/* celular: uma coluna só, logotipo pequeno em cima do formulário */
@media (max-width: 860px) {
  .login {
    grid-template-columns: minmax(0, 1fr);
    background:
      radial-gradient(120% 50% at 50% 0%, color-mix(in srgb, var(--cor-destaque) 12%, transparent) 0%, transparent 60%),
      var(--cor-fundo);
  }
  .marca {
    display: none;
  }
  .lado-form {
    align-items: start;
    padding: calc(40px + env(safe-area-inset-top)) 20px calc(24px + env(safe-area-inset-bottom));
  }
  .cabeca {
    justify-items: center;
    text-align: center;
    margin-bottom: 12px;
  }
  .logo-cel {
    display: block;
    width: 120px;
    height: auto;
    margin-bottom: 6px;
  }
  .nome-cel {
    display: block;
    margin-bottom: 14px;
    font-size: 15px;
    font-weight: 700;
    color: var(--cor-texto-apagado);
  }
  h1 {
    font-size: 26px;
  }
}
</style>
