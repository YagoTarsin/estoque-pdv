<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { prenderVoltar } from '@/utils/voltar'
import { moduloAtivo, modulosVisiveis } from '@/config/modulos'
import { useAuthStore } from '@/stores/auth'
import { useCaixaStore } from '@/stores/caixa'
import { useMarcaStore } from '@/stores/marca'
import { useTerminalStore } from '@/stores/terminal'

/**
 * Trilho de navegação do visual novo: ícone + nome curto.
 * No celular vira barra inferior com Caixa, Contas e Estoque; o resto fica no "Menu" (gaveta que sobe de baixo).
 */
const auth = useAuthStore()
const terminal = useTerminalStore()
const caixa = useCaixaStore()
const marca = useMarcaStore()
const rota = useRoute()
const router = useRouter()
caixa.iniciar()
void marca.carregar()

const ROTULOS: Record<string, string> = { vendas: 'Caixa', estoque: 'Estoque', contas: 'Contas', financeiro: 'Finanças', configuracoes: 'Ajustes' }
const itens = computed(() => modulosVisiveis((p) => auth.tem(p)).map((m) => ({ ...m, rotulo: ROTULOS[m.id] ?? m.nome })))
/** Posição na barra do celular; quem não está aqui vai para a gaveta do Menu. */
const NA_BARRA: Record<string, number> = { vendas: 1, contas: 2, estoque: 3 }
const naGaveta = computed(() => itens.value.filter((m) => !NA_BARRA[m.id]))
const gavetaAberta = ref(false)
let soltarVoltar: ((opcoes?: { navegando?: boolean }) => void) | null = null
function abrirGaveta() {
  gavetaAberta.value = true
  soltarVoltar = prenderVoltar(() => (gavetaAberta.value = false))
}
function fecharGaveta(navegando = false) {
  gavetaAberta.value = false
  soltarVoltar?.({ navegando })
  soltarVoltar = null
}
/** Da gaveta para outra tela: substitui o passo da gaveta no histórico, assim o "voltar" leva à tela anterior. */
function irPara(caminho: string) {
  fecharGaveta(true)
  void router.replace(caminho)
}
function trocarOperador() {
  fecharGaveta(true)
  auth.sair()
}
const iniciais = computed(() => auth.nome.trim().slice(0, 2).toUpperCase() || '?')

const menuAberto = ref(false)
const menu = ref<HTMLElement | null>(null)
function fora(e: MouseEvent) {
  if (menuAberto.value && menu.value && !menu.value.contains(e.target as Node)) menuAberto.value = false
}
onMounted(() => document.addEventListener('mousedown', fora))
onBeforeUnmount(() => document.removeEventListener('mousedown', fora))

function novaJanela() {
  menuAberto.value = false
  window.open('/painel', '_blank', 'noopener')
}
</script>

<template>
  <nav class="trilho" aria-label="Menu principal">
    <img :src="marca.logo" alt="Masmorra" class="logo" />
    <RouterLink
      v-for="m in itens"
      :key="m.id"
      :to="m.rota"
      class="item"
      :class="{ ativo: moduloAtivo(m, rota.path), 'fora-da-barra': !NA_BARRA[m.id] }"
      :style="{ '--ordem': NA_BARRA[m.id] ?? 9 }"
      :aria-label="m.nome"
    >
      <span class="icone">
        <svg v-if="m.id === 'vendas'" viewBox="0 0 24 24" aria-hidden="true"><path d="M3 4h2l2.4 11.2a2 2 0 0 0 2 1.6h7.7a2 2 0 0 0 2-1.5L21 8H6" /><circle cx="10" cy="20" r="1.3" /><circle cx="17" cy="20" r="1.3" /></svg>
        <svg v-else-if="m.id === 'estoque'" viewBox="0 0 24 24" aria-hidden="true"><path d="M3 7l9-4 9 4-9 4z" /><path d="M3 7v10l9 4 9-4V7" /><path d="M12 11v10" /></svg>
        <svg v-else-if="m.id === 'contas'" viewBox="0 0 24 24" aria-hidden="true"><path d="M6 3h12v18l-3-2-3 2-3-2-3 2z" /><path d="M9 8h6M9 12h6" /></svg>
        <svg v-else-if="m.id === 'financeiro'" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" /></svg>
        <svg v-else-if="m.id === 'configuracoes'" viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></svg>
        <svg v-else viewBox="0 0 24 24" aria-hidden="true"><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c.8-3.5 3.4-5.5 6.5-5.5s5.7 2 6.5 5.5" /><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14.8c2 .8 3.2 2.5 3.6 5.2" /></svg>
        <i v-if="m.id === 'vendas' && caixa.carregado" class="ponto" :class="{ aberto: caixa.atual }" :title="caixa.atual ? 'Caixa aberto' : 'Caixa fechado'" />
      </span>
      {{ m.rotulo }}
    </RouterLink>

    <button type="button" class="item menu-celular" :class="{ ativo: gavetaAberta || naGaveta.some((m) => moduloAtivo(m, rota.path)) }" aria-label="Menu" :aria-expanded="gavetaAberta" @click="abrirGaveta">
      <span class="icone"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M4 7h16M4 12h16M4 17h16" /></svg></span>
      Menu
    </button>

    <Teleport to="body">
      <div v-if="gavetaAberta" class="veu-gaveta" @click.self="fecharGaveta()">
        <section class="gaveta" role="dialog" aria-modal="true" aria-label="Menu">
          <span class="alca" aria-hidden="true" />
          <div class="quem-gaveta">
            <span class="avatar">{{ iniciais }}</span>
            <p><strong>{{ auth.nome }}</strong><span>{{ auth.perfil }} · Terminal {{ terminal.codigo }}</span></p>
          </div>
          <nav v-if="naGaveta.length" class="grade-gaveta" :style="{ gridTemplateColumns: `repeat(${Math.min(naGaveta.length, 3)}, minmax(0, 1fr))` }" aria-label="Outras telas">
            <button v-for="m in naGaveta" :key="m.id" type="button" class="atalho" :class="{ ativo: moduloAtivo(m, rota.path) }" @click="irPara(m.rota)">
              <span class="icone">
                <svg v-if="m.id === 'financeiro'" viewBox="0 0 24 24" aria-hidden="true"><path d="M4 20V10M10 20V4M16 20v-7M22 20H2" /></svg>
                <svg v-else-if="m.id === 'configuracoes'" viewBox="0 0 24 24" aria-hidden="true"><circle cx="12" cy="12" r="3" /><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z" /></svg>
                <svg v-else viewBox="0 0 24 24" aria-hidden="true"><circle cx="9" cy="8" r="3.5" /><path d="M2.5 20c.8-3.5 3.4-5.5 6.5-5.5s5.7 2 6.5 5.5" /><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14.8c2 .8 3.2 2.5 3.6 5.2" /></svg>
              </span>
              {{ m.rotulo }}
            </button>
          </nav>
          <button type="button" class="sair" @click="trocarOperador">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 17l5-5-5-5M15 12H3" /></svg>
            Trocar operador
          </button>
        </section>
      </div>
    </Teleport>

    <div ref="menu" class="conta">
      <button type="button" class="avatar" :aria-expanded="menuAberto" aria-label="Menu do usuário" @click="menuAberto = !menuAberto">{{ iniciais }}</button>
      <div v-if="menuAberto" class="pop" role="menu">
        <p class="quem"><strong>{{ auth.nome }}</strong><span>{{ auth.perfil }} · Terminal {{ terminal.codigo }}</span></p>
        <button type="button" role="menuitem" @click="novaJanela">Abrir nova janela</button>
        <button type="button" role="menuitem" @click="auth.sair()">Trocar operador</button>
      </div>
    </div>
  </nav>
</template>

<style scoped>
.trilho {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  height: 100%;
  padding: 18px 0;
  background: var(--cor-lateral);
  border-right: 1px solid var(--cor-lateral-linha);
}
.logo {
  width: 42px;
  height: 42px;
  object-fit: contain;
  margin-bottom: 16px;
}
.item {
  width: 60px;
  padding: 10px 0;
  border-radius: var(--raio-m);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  color: var(--cor-lateral-apagado);
  font-size: 11px;
  font-weight: 500;
  text-decoration: none;
  transition: background var(--transicao), color var(--transicao);
}
.item:hover {
  background: var(--cor-painel-2);
  color: var(--cor-lateral-texto);
}
.item.ativo {
  background: var(--cor-painel-2);
  color: var(--cor-lateral-texto);
  font-weight: 600;
}
.icone {
  position: relative;
  display: flex;
}
.icone svg {
  width: 22px;
  height: 22px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.ponto {
  position: absolute;
  top: -2px;
  right: -4px;
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--cor-perigo);
  border: 2px solid var(--cor-lateral);
}
.ponto.aberto {
  background: var(--cor-sucesso);
}
.conta {
  position: relative;
  margin-top: auto;
}
.avatar {
  width: 38px;
  height: 38px;
  border: 0;
  border-radius: 50%;
  background: var(--cor-painel-2);
  color: var(--cor-lateral-texto);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.pop {
  position: absolute;
  left: 52px;
  bottom: 0;
  z-index: 60;
  width: 220px;
  padding: 6px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel);
  box-shadow: 0 16px 40px var(--cor-sombra);
}
.quem {
  margin: 0;
  padding: 8px 10px 10px;
  display: grid;
  gap: 2px;
  border-bottom: 1px solid var(--cor-linha);
  margin-bottom: 4px;
}
.quem span {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.pop button {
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
.pop button:hover {
  background: var(--cor-painel-2);
}
.menu-celular {
  display: none;
}
@media (max-width: 700px) {
  .trilho {
    flex-direction: row;
    justify-content: space-around;
    height: calc(var(--altura-barra-celular) + env(safe-area-inset-bottom));
    padding: 6px 6px calc(6px + env(safe-area-inset-bottom));
    border-right: 0;
    border-top: 1px solid var(--cor-lateral-linha);
  }
  .logo,
  .conta,
  .item.fora-da-barra {
    display: none;
  }
  .item {
    order: var(--ordem, 9);
    width: auto;
    flex: 1;
    padding: 6px 0;
    font-size: 11px;
  }
  .menu-celular {
    display: flex;
    order: 20;
    border: 0;
    background: none;
    font-family: inherit;
  }
  .item.ativo {
    background: none;
    color: var(--cor-lateral-texto);
  }
  .item.ativo .icone::after {
    content: '';
    position: absolute;
    left: 50%;
    top: -9px;
    width: 18px;
    height: 3px;
    margin-left: -9px;
    border-radius: 2px;
    background: var(--cor-destaque);
  }
}

/* gaveta do Menu (só aparece no celular) */
.veu-gaveta {
  position: fixed;
  inset: 0;
  z-index: 70;
  display: flex;
  align-items: flex-end;
  background: var(--cor-sombra);
}
.gaveta {
  width: 100%;
  display: grid;
  gap: 16px;
  padding: 10px 16px calc(18px + env(safe-area-inset-bottom));
  border-radius: 22px 22px 0 0;
  background: var(--cor-painel);
  color: var(--cor-texto);
  animation: subir 200ms ease-out;
}
@keyframes subir {
  from {
    transform: translateY(40px);
    opacity: 0;
  }
}
.alca {
  justify-self: center;
  width: 40px;
  height: 4px;
  border-radius: 2px;
  background: var(--cor-linha);
}
.quem-gaveta {
  display: flex;
  align-items: center;
  gap: 12px;
}
.quem-gaveta .avatar {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  cursor: default;
}
.quem-gaveta p {
  margin: 0;
  display: grid;
  gap: 2px;
}
.quem-gaveta span:not(.avatar) {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.grade-gaveta {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.atalho {
  border: 0;
  font-family: inherit;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 16px 6px;
  border-radius: 16px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-size: 13px;
  font-weight: 600;
  text-decoration: none;
}
.atalho.ativo {
  box-shadow: inset 0 0 0 2px var(--cor-destaque);
}
.atalho .icone svg {
  width: 24px;
  height: 24px;
}
.sair {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 50px;
  padding: 0 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 15px;
}
</style>
