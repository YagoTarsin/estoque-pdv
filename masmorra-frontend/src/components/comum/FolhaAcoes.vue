<script setup lang="ts">
import FolhaBase from './FolhaBase.vue'

/**
 * Menu de ações no celular: folha que sobe de baixo (padrão do app do condomínio), com itens grandes para o polegar.
 * No computador o mesmo menu continua como lista suspensa junto ao botão; quem decide é o componente que o usa.
 */
export interface AcaoFolha {
  id: string
  rotulo: string
  descricao?: string
  icone?: 'resumo' | 'movimento' | 'historico' | 'fechar' | 'abrir' | 'contagem' | 'baixar' | 'editar' | 'excluir' | 'perda' | 'pagar' | 'desfazer'
  perigo?: boolean
  destaque?: boolean
  desativado?: boolean
}

defineProps<{ titulo: string; subtitulo?: string; acoes: AcaoFolha[] }>()
const emit = defineEmits<{ fechar: []; escolher: [id: string] }>()
</script>

<template>
  <FolhaBase :titulo="titulo" :subtitulo="subtitulo" @fechar="emit('fechar')">
    <div class="lista" role="menu">
      <button
        v-for="a in acoes"
        :key="a.id"
        type="button"
        role="menuitem"
        class="acao"
        :class="{ perigo: a.perigo, destaque: a.destaque }"
        :disabled="a.desativado"
        @click="emit('escolher', a.id)"
      >
        <span class="icone" aria-hidden="true">
          <svg v-if="a.icone === 'resumo'" viewBox="0 0 24 24"><rect x="4" y="3" width="16" height="18" rx="2" /><path d="M8 8h8M8 12h8M8 16h5" /></svg>
          <svg v-else-if="a.icone === 'movimento'" viewBox="0 0 24 24"><path d="M7 4v16M7 4l-3 3M7 4l3 3M17 20V4M17 20l-3-3M17 20l3-3" /></svg>
          <svg v-else-if="a.icone === 'historico'" viewBox="0 0 24 24"><path d="M3 12a9 9 0 1 0 3-6.7L3 8" /><path d="M3 3v5h5M12 7v5l3 2" /></svg>
          <svg v-else-if="a.icone === 'fechar'" viewBox="0 0 24 24"><rect x="5" y="11" width="14" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 8 0v4" /></svg>
          <svg v-else-if="a.icone === 'abrir'" viewBox="0 0 24 24"><rect x="5" y="11" width="14" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 7.5-2" /></svg>
          <svg v-else-if="a.icone === 'contagem'" viewBox="0 0 24 24"><rect x="5" y="4" width="14" height="17" rx="2" /><path d="M9 4V3h6v1M9 11l2 2 4-4M9 17h6" /></svg>
          <svg v-else-if="a.icone === 'editar'" viewBox="0 0 24 24"><path d="M4 20h4L19 9l-4-4L4 16z" /><path d="M13.5 6.5l4 4" /></svg>
          <svg v-else-if="a.icone === 'excluir'" viewBox="0 0 24 24"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
          <svg v-else-if="a.icone === 'perda'" viewBox="0 0 24 24"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
          <svg v-else-if="a.icone === 'baixar'" viewBox="0 0 24 24"><path d="M12 4v11M7 10l5 5 5-5M5 20h14" /></svg>
          <svg v-else-if="a.icone === 'pagar'" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9" /><path d="M8 12.5l2.8 2.8L16 9.5" /></svg>
          <svg v-else-if="a.icone === 'desfazer'" viewBox="0 0 24 24"><path d="M9 14L4 9l5-5" /><path d="M4 9h10a6 6 0 0 1 0 12h-3" /></svg>
          <svg v-else viewBox="0 0 24 24"><circle cx="12" cy="12" r="1.5" /></svg>
        </span>
        <span class="textos">
          <strong>{{ a.rotulo }}</strong>
          <small v-if="a.descricao">{{ a.descricao }}</small>
        </span>
        <svg class="seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
      </button>
    </div>
  </FolhaBase>
</template>

<style scoped>
.lista {
  display: grid;
  gap: 4px;
}
.acao {
  display: flex;
  align-items: center;
  gap: 14px;
  min-height: 60px;
  padding: 8px 10px;
  border: 0;
  border-radius: 14px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
}
.acao:active:not(:disabled) {
  background: var(--cor-painel-2);
}
.acao:disabled {
  opacity: 0.4;
}
.icone {
  flex: none;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 12px;
  background: var(--cor-painel-2);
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
.textos {
  flex: 1;
  display: grid;
  gap: 2px;
  min-width: 0;
}
.textos strong {
  font-size: 15px;
  font-weight: 600;
}
.textos small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.seta {
  flex: none;
  color: var(--cor-texto-apagado);
}
.perigo {
  color: var(--cor-perigo);
}
.perigo .icone {
  background: color-mix(in srgb, var(--cor-perigo) 14%, var(--cor-painel));
}
.destaque .icone {
  background: var(--cor-destaque);
  color: var(--cor-destaque-texto);
}
</style>
