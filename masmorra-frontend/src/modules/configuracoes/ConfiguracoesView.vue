<script setup lang="ts">
import { computed, nextTick, onMounted, ref, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { TEMAS } from '@/config/temas'
import { useMarcaStore } from '@/stores/marca'
import { useTerminalStore } from '@/stores/terminal'
import DialogAparencia from './DialogAparencia.vue'
import DialogCategorias from './DialogCategorias.vue'
import DialogCombos from './DialogCombos.vue'
import DialogCozinha from './DialogCozinha.vue'
import DialogImpressora from './DialogImpressora.vue'
import DialogLogotipo from './DialogLogotipo.vue'
import DialogTiposPerda from './DialogTiposPerda.vue'

/**
 * Ajustes — visual novo. No topo a identidade deste computador (logotipo, nome, terminal e tema);
 * embaixo os ajustes agrupados (Cardápio, Operação, Equipe), com busca. Cada item abre a sua janela.
 */
type Icone = 'categorias' | 'combos' | 'chopp' | 'drinks' | 'porcoes' | 'cozinha' | 'impressora' | 'perda' | 'usuarios'
interface Item {
  id: string
  titulo: string
  descricao: string
  icone: Icone
  palavras: string
  acao: () => void
}
interface Janela {
  componente: Component
  props?: Record<string, unknown>
}

const router = useRouter()
const route = useRoute()
const { pode } = usePermissao()
const celular = useCelular()
const marca = useMarcaStore()
const terminal = useTerminalStore()

const aberta = ref<Janela | null>(null)
const busca = ref('')
const buscaAberta = ref(false)
const campoBusca = ref<HTMLInputElement | null>(null)

const abrir = (componente: Component, props?: Record<string, unknown>) => (aberta.value = { componente, props })

// atalho de outras telas
onMounted(() => {
  // link antigo (Estoque → Barris abria aqui): agora a tela de chopp é própria
  if (route.query.abrir === 'chopp') router.replace({ name: 'chopp' })
  if (!marca.marca) void marca.carregar()
})

const tema = computed(() => TEMAS.find((t) => t.id === terminal.tema) ?? TEMAS[0])

const grupos = computed<{ id: string; nome: string; itens: Item[] }[]>(() => [
  {
    id: 'cardapio',
    nome: 'Cardápio',
    itens: [
      { id: 'categorias', titulo: 'Categorias', descricao: 'Organize o cardápio e o que aparece no caixa', icone: 'categorias', palavras: 'categoria ordem ocultar pdv', acao: () => abrir(DialogCategorias) },
      { id: 'combos', titulo: 'Combos e baldes', descricao: 'Kits com preço fechado, como balde de 6', icone: 'combos', palavras: 'combo balde kit promoção', acao: () => abrir(DialogCombos) },
      { id: 'chopp', titulo: 'Chopp e barris', descricao: 'Copos, barris, troca e desperdício', icone: 'chopp', palavras: 'chopp barril dose copo torneira desperdicio', acao: () => router.push({ name: 'chopp' }) },
      { id: 'drinks', titulo: 'Drinks', descricao: 'O que vai em cada drink, adicionais e quantos dá para fazer', icone: 'drinks', palavras: 'drink ficha técnica receita insumo adicional', acao: () => router.push({ name: 'receitas', query: { aba: 'DRINK' } }) },
      { id: 'porcoes', titulo: 'Porções', descricao: 'Fichas em kg, pré-preparo, validade e desperdício', icone: 'porcoes', palavras: 'porção ficha técnica cozinha receita pré-preparo validade', acao: () => router.push({ name: 'receitas', query: { aba: 'PORCAO' } }) },
    ],
  },
  {
    id: 'operacao',
    nome: 'Operação',
    itens: [
      { id: 'cozinha', titulo: 'Itens da cozinha', descricao: 'Quais produtos saem na comanda da cozinha', icone: 'cozinha', palavras: 'cozinha comanda centro de custo', acao: () => abrir(DialogCozinha) },
      { id: 'impressora', titulo: 'Impressoras', descricao: 'Impressora principal e da cozinha deste computador', icone: 'impressora', palavras: 'impressora térmica comprovante agente', acao: () => abrir(DialogImpressora) },
      { id: 'perda', titulo: 'Tipos de perda', descricao: 'Motivos para registrar perdas e consumo da casa', icone: 'perda', palavras: 'perda quebra validade consumo', acao: () => abrir(DialogTiposPerda) },
    ],
  },
  ...(pode('USUARIOS_VER')
    ? [{
        id: 'equipe',
        nome: 'Equipe',
        itens: [{ id: 'usuarios', titulo: 'Usuários e permissões', descricao: 'Quem acessa o sistema e o que cada perfil pode fazer', icone: 'usuarios' as Icone, palavras: 'usuário senha perfil permissão garçom', acao: () => void router.push({ name: 'usuarios' }) }],
      }]
    : []),
])

const termo = computed(() => busca.value.trim().toLowerCase())
const resultados = computed(() =>
  termo.value ? grupos.value.flatMap((g) => g.itens).filter((i) => `${i.titulo} ${i.descricao} ${i.palavras}`.toLowerCase().includes(termo.value)) : [],
)
const colunaDireita = computed(() => grupos.value.slice(1))

async function alternarBusca() {
  buscaAberta.value = !buscaAberta.value
  if (!buscaAberta.value) busca.value = ''
  else {
    await nextTick()
    campoBusca.value?.focus()
  }
}
</script>

<template>
  <section class="ajustes">
    <header class="topo">
      <h1>Ajustes</h1>
      <label v-if="!celular || buscaAberta" class="campo-busca busca">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
        <input ref="campoBusca" v-model="busca" aria-label="Buscar nos ajustes" placeholder="Buscar ajuste" />
      </label>
      <button v-if="celular" type="button" class="bt redondo" :class="{ ativo: buscaAberta }" :aria-label="buscaAberta ? 'Fechar busca' : 'Buscar nos ajustes'" :aria-pressed="buscaAberta" @click="alternarBusca">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
      </button>
    </header>

    <!-- busca: resultados numa lista só -->
    <template v-if="termo">
      <section class="grupo">
        <h2>{{ resultados.length }} {{ resultados.length === 1 ? 'resultado' : 'resultados' }}</h2>
        <div v-if="resultados.length" class="cartao lista">
          <button v-for="i in resultados" :key="i.id" type="button" class="item" @click="i.acao">
            <span class="icone" :class="i.icone"><svg viewBox="0 0 24 24" aria-hidden="true"><use :href="`#aj-${i.icone}`" /></svg></span>
            <span class="texto"><strong>{{ i.titulo }}</strong><small>{{ i.descricao }}</small></span>
            <svg class="seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
          </button>
        </div>
        <p v-else class="vazio">Nenhum ajuste com "{{ busca }}".</p>
      </section>
    </template>

    <template v-else>
      <!-- identidade deste computador -->
      <section class="cartao identidade" aria-label="Identidade">
        <button type="button" class="logo" aria-label="Trocar logotipo" title="Trocar logotipo" @click="abrir(DialogLogotipo)">
          <img :src="marca.logo" alt="" />
          <span class="logo-editar" aria-hidden="true">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M4 20h4L19 9l-4-4L4 16z" /></svg>
          </span>
        </button>
        <div class="quem">
          <strong>{{ terminal.nome }}</strong>
          <span class="chips">
            <span class="chip">Terminal {{ terminal.codigo }}</span>
            <span class="chip">
              <i class="amostra" :style="{ background: tema.amostra.fundo, boxShadow: `inset -7px 0 0 ${tema.amostra.destaque}` }" aria-hidden="true" />
              Tema {{ tema.nome }}
            </span>
          </span>
          <small v-if="!celular">Nome, tema e logotipo valem para este computador.</small>
        </div>
        <div class="acoes-identidade">
          <button type="button" class="bt" @click="abrir(DialogLogotipo)">Logotipo</button>
          <button type="button" class="bt bt-primario" @click="abrir(DialogAparencia)">Aparência</button>
        </div>
      </section>

      <div class="grade">
        <section v-if="grupos[0]" class="grupo">
          <h2>{{ grupos[0].nome }}</h2>
          <div class="cartao lista">
            <button v-for="i in grupos[0].itens" :key="i.id" type="button" class="item" @click="i.acao">
              <span class="icone" :class="i.icone"><svg viewBox="0 0 24 24" aria-hidden="true"><use :href="`#aj-${i.icone}`" /></svg></span>
              <span class="texto"><strong>{{ i.titulo }}</strong><small>{{ i.descricao }}</small></span>
              <svg class="seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
            </button>
          </div>
        </section>
        <div class="coluna">
          <section v-for="g in colunaDireita" :key="g.id" class="grupo">
            <h2>{{ g.nome }}</h2>
            <div class="cartao lista">
              <button v-for="i in g.itens" :key="i.id" type="button" class="item" @click="i.acao">
                <span class="icone" :class="i.icone"><svg viewBox="0 0 24 24" aria-hidden="true"><use :href="`#aj-${i.icone}`" /></svg></span>
                <span class="texto"><strong>{{ i.titulo }}</strong><small>{{ i.descricao }}</small></span>
                <svg class="seta" width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M9 6l6 6-6 6" /></svg>
              </button>
            </div>
          </section>
        </div>
      </div>
    </template>

    <!-- ícones (desenhados uma vez, usados com <use>) -->
    <svg width="0" height="0" class="defs" aria-hidden="true">
      <defs>
        <g id="aj-categorias"><rect x="4" y="4" width="7" height="7" rx="2" /><rect x="13" y="4" width="7" height="7" rx="2" /><rect x="4" y="13" width="7" height="7" rx="2" /><rect x="13" y="13" width="7" height="7" rx="2" /></g>
        <g id="aj-combos"><path d="M5 9h14l-1.5 10.5a1 1 0 0 1-1 .5h-9a1 1 0 0 1-1-.5z" /><path d="M8 9V6M12 9V4M16 9V6" /></g>
        <g id="aj-chopp"><path d="M6 7h10v12a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1z" /><path d="M16 10h2a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2h-2" /><path d="M6 7a3 3 0 0 1 3-3h4a3 3 0 0 1 3 3" /><path d="M9.5 11v6M12.5 11v6" /></g>
        <g id="aj-drinks"><path d="M5 5h14l-7 8z" /><path d="M12 13v6M8 20h8" /><path d="M15 3l2 2" /></g>
        <g id="aj-porcoes"><path d="M4 12h16a8 8 0 0 1-16 0z" /><path d="M8 9c0-1.5 1-2 1-3.5M12 9c0-1.5 1-2 1-3.5M16 9c0-1.5 1-2 1-3.5" /></g>
        <g id="aj-cozinha"><path d="M7 11a4 4 0 1 1 3-6.5A4 4 0 1 1 17 11v8H7z" /><path d="M7 16h10" /></g>
        <g id="aj-impressora"><path d="M7 9V4h10v5" /><rect x="4" y="9" width="16" height="7" rx="2" /><path d="M7 14h10v6H7z" /></g>
        <g id="aj-perda"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></g>
        <g id="aj-usuarios"><circle cx="9" cy="8" r="3.5" /><path d="M3 20a6 6 0 0 1 12 0" /><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14a6 6 0 0 1 3 6" /></g>
      </defs>
    </svg>

    <component :is="aberta.componente" v-if="aberta" v-bind="aberta.props" @fechar="aberta = null" />
  </section>
</template>

<style scoped>
.ajustes {
  min-width: 0;
  padding: 24px 32px 40px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.topo {
  display: flex;
  align-items: center;
  gap: 12px;
}
h1 {
  flex: 1;
  margin: 0;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.busca {
  flex: 0 1 340px;
}
.busca input {
  height: 46px;
}
.redondo {
  flex: none;
  width: 44px;
  height: 44px;
  padding: 0;
  border-radius: 14px;
}
.redondo.ativo {
  background: var(--cor-texto);
  border-color: var(--cor-texto);
  color: var(--cor-fundo);
}
.cartao {
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}

/* identidade */
.identidade {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px 20px;
}
.logo {
  position: relative;
  flex: none;
  width: 72px;
  height: 72px;
  padding: 8px;
  border: 1px solid var(--cor-linha);
  border-radius: 18px;
  background: var(--cor-carrinho);
  cursor: pointer;
}
.logo img {
  width: 100%;
  height: 100%;
  object-fit: contain;
}
.logo-editar {
  position: absolute;
  right: -6px;
  bottom: -6px;
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  border: 2px solid var(--cor-painel);
  border-radius: 50%;
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.quem {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 6px;
}
.quem strong {
  font-size: 20px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.quem small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.amostra {
  width: 14px;
  height: 14px;
  border-radius: 4px;
  border: 1px solid var(--cor-linha);
}
.acoes-identidade {
  display: flex;
  gap: 8px;
}
.acoes-identidade .bt {
  height: 42px;
  padding: 0 18px;
  border-radius: 12px;
  font-weight: 600;
}

/* grupos */
.grade {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
  align-items: stretch;
}
.coluna {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}
.grupo {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}
.grade > .grupo .lista,
.coluna > .grupo:last-child {
  flex: 1;
}
.coluna > .grupo:last-child .lista {
  flex: 1;
}
.grupo h2 {
  margin: 0 4px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.05em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.lista {
  display: flex;
  flex-direction: column;
  padding: 6px;
}
.item {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  min-height: 64px;
  padding: 10px 12px;
  border: 0;
  border-radius: 12px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
  transition: background var(--transicao);
}
.item + .item {
  position: relative;
}
.item + .item::before {
  content: '';
  position: absolute;
  top: 0;
  left: 66px;
  right: 12px;
  height: 1px;
  background: var(--cor-linha);
}
.item:hover {
  background: var(--cor-painel-2);
}
.item:hover::before,
.item:hover + .item::before {
  opacity: 0;
}
.item:focus-visible {
  outline: 2px solid var(--cor-texto);
  outline-offset: -2px;
}
.icone {
  flex: none;
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  border-radius: 12px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
}
.icone svg {
  width: 21px;
  height: 21px;
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linecap: round;
  stroke-linejoin: round;
}
.icone.perda {
  color: var(--cor-alerta);
}
.texto {
  flex: 1;
  min-width: 0;
  display: grid;
  gap: 2px;
}
.texto strong {
  font-size: 15px;
}
.texto small {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.seta {
  flex: none;
  color: var(--cor-texto-apagado);
  transition: transform var(--transicao);
}
.item:hover .seta {
  transform: translateX(2px);
  color: var(--cor-texto);
}
.vazio {
  margin: 0;
  padding: 40px 16px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  text-align: center;
  color: var(--cor-texto-apagado);
}
.defs {
  position: absolute;
}

@media (max-width: 900px) {
  .grade {
    grid-template-columns: minmax(0, 1fr);
  }
}
@media (max-width: 700px) {
  .ajustes {
    padding: calc(14px + env(safe-area-inset-top)) 14px 96px;
    gap: 16px;
  }
  .topo {
    flex-wrap: wrap;
    gap: 8px;
  }
  h1 {
    font-size: 24px;
  }
  .busca {
    order: 10;
    flex: 1 1 100%;
  }
  .identidade {
    flex-wrap: wrap;
    gap: 14px;
    padding: 14px;
    border-radius: 16px;
  }
  .logo {
    width: 60px;
    height: 60px;
    border-radius: 16px;
  }
  .quem strong {
    font-size: 18px;
  }
  .acoes-identidade {
    flex: 1 1 100%;
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .acoes-identidade .bt {
    height: 44px;
  }
  .lista {
    padding: 4px;
    border-radius: 16px;
  }
  .item {
    min-height: 62px;
    gap: 12px;
    padding: 10px;
  }
  .item + .item::before {
    left: 62px;
  }
  .texto strong {
    font-size: 15px;
  }
  .texto small {
    font-size: 12px;
  }
}
</style>
