<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import AcoesCaixa from '@/components/caixa/AcoesCaixa.vue'
import { moduloAtivo, modulosVisiveis } from '@/config/modulos'
import { useCaixaStore } from '@/stores/caixa'
import { hora } from '@/utils/formatacao'
import { useAuthStore } from '@/stores/auth'
import { useTerminalStore } from '@/stores/terminal'

defineEmits<{ navegou: [] }>()

const auth = useAuthStore()
const terminal = useTerminalStore()
const rota = useRoute()
const caixa = useCaixaStore()
caixa.iniciar()

const itens = computed(() => modulosVisiveis((p) => auth.tem(p)))

function novaJanela() {
  window.open('/painel', '_blank', 'noopener')
}
</script>

<template>
  <nav class="lateral" aria-label="Menu principal">
    <div class="topo">
      <p class="terminal">TERMINAL {{ terminal.codigo }} • ☁ NUVEM</p>
      <p v-if="caixa.carregado" class="chip" :class="{ aberto: caixa.atual }">
        <template v-if="caixa.atual">🟢 CAIXA ABERTO<br /><small>{{ caixa.atual.turno.operador }} • desde {{ hora(caixa.atual.turno.abertoEm) }}</small></template>
        <template v-else>🔴 CAIXA FECHADO</template>
      </p>
      <p class="usuario">👤 {{ auth.nome }} • {{ auth.perfil }}</p>
    </div>

    <ul class="menu">
      <li v-for="m in itens" :key="m.id">
        <RouterLink :to="m.rota" class="item" :class="{ ativo: moduloAtivo(m, rota.path) }" @click="$emit('navegou')">
          {{ m.nome }}
        </RouterLink>
      </li>
    </ul>

    <div class="rodape">
      <button type="button" class="btn btn-lateral" @click="auth.sair()">👤 Trocar operador</button>
      <button type="button" class="btn btn-lateral" @click="novaJanela">＋ Nova janela</button>
      <AcoesCaixa />
    </div>
  </nav>
</template>

<style scoped>
.lateral {
  display: flex;
  flex-direction: column;
  height: 100%;
  padding: 16px 12px;
  background: var(--cor-lateral);
  color: var(--cor-lateral-texto);
  border-right: 1px solid var(--cor-lateral-linha);
}
.topo {
  display: grid;
  gap: 10px;
  text-align: center;
}
.terminal,
.usuario {
  margin: 0;
  font-size: 12px;
  color: var(--cor-lateral-apagado);
}
.chip {
  margin: 0;
  padding: 8px;
  border-radius: var(--raio-botao);
  border: 1px solid var(--cor-destaque);
  color: var(--cor-perigo);
  font-size: 12px;
  font-weight: 800;
}
.chip.aberto {
  border-color: var(--cor-sucesso);
  color: var(--cor-sucesso);
}
.chip small {
  font-weight: 600;
  color: var(--cor-lateral-apagado);
}
.menu {
  list-style: none;
  margin: 24px 0 0;
  padding: 0;
  display: grid;
  gap: 4px;
}
.item {
  display: block;
  padding: 18px 18px;
  border-radius: var(--raio-botao);
  color: var(--cor-lateral-apagado);
  font-weight: 700;
  font-size: 14px;
  text-transform: uppercase;
  text-decoration: none;
  transition: background var(--transicao), color var(--transicao);
}
.item:hover {
  color: var(--cor-lateral-texto);
}
.item.ativo {
  background: var(--cor-destaque);
  color: var(--cor-destaque-texto);
}
.rodape {
  margin-top: auto;
  display: grid;
  gap: 12px;
  padding: 0 10px;
}
.btn-lateral {
  min-height: 38px;
  padding: 0 8px;
  font-size: 12px;
  white-space: nowrap;
  background: transparent;
  color: var(--cor-lateral-texto);
  border-color: var(--cor-lateral-linha);
}
</style>
