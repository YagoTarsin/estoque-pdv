<script setup lang="ts">
import { computed, ref } from 'vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { TEMAS } from '@/config/temas'
import { limparNome, NOME_MAX, NOME_PADRAO, useTerminalStore } from '@/stores/terminal'
import { useAvisoStore } from '@/stores/aviso'
import MiniaturaTema from './MiniaturaTema.vue'

/** Aparência: tema e nome do sistema, por computador (como o aparencia.json do app desktop). */
const emit = defineEmits<{ fechar: [] }>()
const terminal = useTerminalStore()
const aviso = useAvisoStore()

const temaAtual = terminal.tema
const escolhido = ref(terminal.tema)
const nome = ref(terminal.nome === NOME_PADRAO ? '' : terminal.nome)

const nomeFinal = computed(() => limparNome(nome.value))
const mudou = computed(() => escolhido.value !== temaAtual || nomeFinal.value !== terminal.nome)
const grupos = computed(() => [
  { rotulo: 'TEMAS ESCUROS', temas: TEMAS.filter((t) => !t.claro) },
  { rotulo: 'TEMAS CLAROS', temas: TEMAS.filter((t) => t.claro) },
])

function aplicar() {
  terminal.tema = escolhido.value
  terminal.nome = nomeFinal.value
  aviso.sucesso('Aparência aplicada neste computador')
  emit('fechar')
}
</script>

<template>
  <ModalBase titulo="Aparência" subtitulo="Vale só para este computador e muda na hora" largura="960px" @fechar="emit('fechar')">
    <div class="aparencia">
      <section class="bloco">
        <label class="campo">
          <span class="campo-rotulo">Nome do sistema</span>
          <input v-model="nome" class="entrada grande" :maxlength="NOME_MAX" :placeholder="NOME_PADRAO" autocomplete="off" />
        </label>
        <p class="previa">Aparece no login e na janela como <b>Sistema {{ nomeFinal }} - {{ terminal.codigo }}</b></p>
      </section>

      <section v-for="g in grupos" :key="g.rotulo" class="bloco">
        <p class="rotulo-grupo">{{ g.rotulo === 'TEMAS ESCUROS' ? 'Temas escuros' : 'Temas claros' }}</p>
        <div class="temas" role="radiogroup" :aria-label="g.rotulo">
          <button v-for="t in g.temas" :key="t.id" type="button" role="radio" class="tema" :class="{ selecionado: escolhido === t.id }" :aria-checked="escolhido === t.id" @click="escolhido = t.id">
            <span class="miniatura"><MiniaturaTema :t="t.tokens" /></span>
            <span class="nome">
              <strong>{{ t.nome }}</strong>
              <span v-if="t.id === temaAtual" class="em-uso">Em uso</span>
              <svg v-else-if="escolhido === t.id" class="marcado" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7" /></svg>
            </span>
            <span class="desc">{{ t.descricao }}</span>
          </button>
        </div>
      </section>
    </div>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="!mudou" @click="aplicar">Aplicar</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.aparencia {
  display: grid;
  gap: 22px;
}
.bloco {
  display: grid;
  gap: 10px;
}
.campo {
  display: grid;
  gap: 6px;
}
.entrada.grande {
  height: 50px;
  font-size: 17px;
  font-weight: 600;
}
.previa {
  margin: 0;
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.previa b {
  color: var(--cor-texto);
  font-weight: 600;
}
.rotulo-grupo {
  margin: 0;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.temas {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 12px;
}
.tema {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 10px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: border-color var(--transicao);
}
.tema:hover {
  border-color: var(--cor-texto-apagado);
}
.tema.selecionado {
  border-color: var(--cor-texto);
  box-shadow: inset 0 0 0 1px var(--cor-texto);
}
.miniatura {
  display: block;
  border-radius: 10px;
  overflow: hidden;
}
.miniatura :deep(svg) {
  display: block;
  width: 100%;
  height: auto;
}
.nome {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-height: 22px;
  padding: 0 2px;
}
.nome strong {
  font-size: 15px;
}
.em-uso {
  padding: 3px 8px;
  border-radius: 999px;
  background: var(--cor-texto);
  color: var(--cor-fundo);
  font-size: 11px;
  font-weight: 700;
}
.marcado {
  color: var(--cor-texto);
}
.desc {
  padding: 0 2px 2px;
  font-size: 12px;
  line-height: 1.4;
  color: var(--cor-texto-apagado);
}
.acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .temas {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
  .tema {
    padding: 8px;
    gap: 6px;
  }
  .nome strong {
    font-size: 14px;
  }
  .desc {
    display: -webkit-box;
    -webkit-line-clamp: 3;
    -webkit-box-orient: vertical;
    overflow: hidden;
    font-size: 11px;
  }
  .acao {
    min-width: 0;
  }
}
</style>
