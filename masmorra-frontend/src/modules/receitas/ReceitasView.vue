<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { mensagemDeErro } from '@/api/http'
import DestaqueTutorial from '@/components/comum/DestaqueTutorial.vue'
import type { Destaque } from '@/components/comum/JanelaTutorial.vue'
import { useCelular } from '@/composables/useCelular'
import { usePermissao } from '@/composables/usePermissao'
import { estoqueApi, type Categoria } from '@/services/estoque/estoque'
import { receitasApi, type Adicional, type Grupo, type Ingrediente, type Receita } from '@/services/estoque/receitas'
import AbaConsumo from './AbaConsumo.vue'
import AbaIngredientes from './AbaIngredientes.vue'
import CartaoReceita from './CartaoReceita.vue'
import DialogAdicionais from './DialogAdicionais.vue'
import DialogProducao from './DialogProducao.vue'
import DialogReceita from './DialogReceita.vue'
import TutorialReceitas from './TutorialReceitas.vue'

/**
 * Drinks, porções e pré-preparos com o controle real dos ingredientes: o que vai em cada um (em kg e L), quantas dá
 * para fazer com o estoque, produção de pré-preparo, ingredientes com validade e o teórico x real.
 */
type Aba = Grupo | 'INGREDIENTES' | 'CONSUMO'
const route = useRoute()
const router = useRouter()
const celular = useCelular()
const { pode } = usePermissao()

const ABAS: { id: Aba; rotulo: string; curto: string }[] = [
  { id: 'DRINK', rotulo: 'Drinks', curto: 'Drinks' },
  { id: 'PORCAO', rotulo: 'Porções', curto: 'Porções' },
  { id: 'PREPARO', rotulo: 'Pré-preparos', curto: 'Preparo' },
  { id: 'INGREDIENTES', rotulo: 'Ingredientes', curto: 'Ingred.' },
  { id: 'CONSUMO', rotulo: 'Teórico × real', curto: 'Desvio' },
]
const aba = ref<Aba>((ABAS.find((a) => a.id === route.query.aba)?.id ?? 'DRINK') as Aba)
const receitas = ref<Receita[]>([])
const ingredientes = ref<Ingrediente[]>([])
const adicionais = ref<Adicional[]>([])
const categorias = ref<Categoria[]>([])
const busca = ref('')
const carregando = ref(true)
const erroCarga = ref('')
const consumo = ref<InstanceType<typeof AbaConsumo> | null>(null)

const editando = ref<Receita | 'nova' | null>(null)
const produzindo = ref<Receita | null>(null)
const gerenciarAdicionais = ref(false)

const podeEditar = computed(() => pode('ESTOQUE_EDITAR') || pode('CONFIG_EDITAR'))
const podeProduzir = computed(() => pode('ESTOQUE_CRIAR') || pode('ESTOQUE_EDITAR'))
const grupoAtual = computed<Grupo>(() => (aba.value === 'DRINK' || aba.value === 'PORCAO' || aba.value === 'PREPARO' ? aba.value : 'PORCAO'))
const daAba = computed(() => {
  const t = busca.value.trim().toLowerCase()
  return receitas.value.filter((r) => r.grupo === aba.value && (!t || r.nome.toLowerCase().includes(t) || r.itens.some((i) => i.nome.toLowerCase().includes(t))))
})
const contagem = (g: Grupo) => receitas.value.filter((r) => r.grupo === g).length
const acabando = computed(() => receitas.value.filter((r) => r.tipo === 'COMPOSTO' && r.podeFazer !== null && r.podeFazer <= 5).length)
const vencendo = computed(() => ingredientes.value.filter((i) => i.lotes.some((l) => l.dias <= 2)).length)
const vendaveis = computed(() => receitas.value.filter((r) => r.tipo === 'COMPOSTO'))

async function carregar() {
  try {
    const [r, i, a] = await Promise.all([receitasApi.listar(), receitasApi.ingredientes(), receitasApi.adicionais()])
    receitas.value = r
    ingredientes.value = i
    adicionais.value = a
    erroCarga.value = ''
  } catch (e) {
    erroCarga.value = mensagemDeErro(e)
  } finally {
    carregando.value = false
  }
}
async function atualizar() {
  await carregar()
  if (aba.value === 'CONSUMO') await consumo.value?.carregar()
}
onMounted(async () => {
  await carregar()
  estoqueApi.categorias().then((c) => (categorias.value = c)).catch(() => undefined)
  // vindo do Estoque ("Ver ficha" / "Produzir"): abre a receita
  const abrir = route.query.abrir
  if (typeof abrir === 'string') {
    const r = receitas.value.find((x) => x.id === abrir)
    if (r) {
      aba.value = r.grupo
      editando.value = await receitasApi.buscar(r.id).catch(() => r)
    }
    router.replace({ query: { aba: aba.value } })
  }
})
watch(aba, (a) => router.replace({ query: { aba: a } }))

// tutorial ("?"): mesmo formato do chopp; o passo fica guardado enquanto o "Mostrar na tela" aponta um botão de verdade
const VISTO = 'masmorra.tutorialReceitas'
const tutorial = ref(false)
const passoTutorial = ref(0)
const destaque = ref<Destaque | null>(null)
const tutorialNovo = ref(false)
try {
  tutorialNovo.value = localStorage.getItem(VISTO) !== '1'
} catch {
  tutorialNovo.value = false
}
function abrirTutorial() {
  tutorial.value = true
  tutorialNovo.value = false
  try {
    localStorage.setItem(VISTO, '1')
  } catch {
    /* navegador sem armazenamento: só não lembra */
  }
}
async function mostrarNaTela(d: Destaque) {
  tutorial.value = false
  if (d.aba && ABAS.some((a) => a.id === d.aba)) {
    busca.value = ''
    aba.value = d.aba as Aba
    await nextTick()
  }
  destaque.value = d
}
function voltarAoTutorial() {
  destaque.value = null
  tutorial.value = true
}

async function abrirReceita(r: Receita) {
  editando.value = await receitasApi.buscar(r.id).catch(() => r)
}
</script>

<template>
  <section class="receitas-tela numeros">
    <header class="topo">
      <button type="button" class="bt redondo" aria-label="Voltar ao estoque" title="Voltar ao estoque" @click="router.push({ name: 'estoque' })">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M15 5l-7 7 7 7" /></svg>
      </button>
      <h1>{{ celular ? 'Receitas' : 'Drinks e porções' }}</h1>
      <div v-if="!celular" class="resumo-linha" role="group" aria-label="Resumo">
        <span><b>{{ contagem('DRINK') }}</b> drinks</span>
        <i aria-hidden="true" />
        <span><b>{{ contagem('PORCAO') }}</b> porções</span>
        <template v-if="acabando">
          <i aria-hidden="true" />
          <span class="alerta-res"><b>{{ acabando }}</b> acabando</span>
        </template>
        <template v-if="vencendo">
          <i aria-hidden="true" />
          <button type="button" class="alerta-res link" @click="aba = 'INGREDIENTES'"><b>{{ vencendo }}</b> vencendo</button>
        </template>
      </div>
      <label v-if="!celular && aba !== 'CONSUMO'" class="campo-busca busca">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
        <input v-model="busca" aria-label="Buscar" :placeholder="aba === 'INGREDIENTES' ? 'Buscar ingrediente' : 'Buscar por nome ou ingrediente'" />
      </label>
      <span v-else class="espaco" />
      <button type="button" class="bt redondo ajuda" :class="{ 'nao-visto': tutorialNovo }" aria-label="Como usar drinks e porções (tutorial)" title="Como usar drinks e porções" @click="abrirTutorial">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><circle cx="12" cy="12" r="9" /><path d="M9.6 9.3a2.5 2.5 0 0 1 4.8.9c0 1.7-2.4 2.2-2.4 3.6" /><path d="M12 17.2v.01" /></svg>
      </button>
      <button v-if="podeEditar" type="button" data-tutorial="adicionais" class="bt redondo" aria-label="Adicionais" title="Adicionais (Bacon extra, Dose dupla...)" @click="gerenciarAdicionais = true">
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="12" cy="12" r="8" /><path d="M12 8.5v7M8.5 12h7" /></svg>
      </button>
      <button v-if="podeEditar" type="button" data-tutorial="nova" class="bt bt-primario novo" :aria-label="celular ? 'Nova receita' : undefined" @click="editando = 'nova'">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" aria-hidden="true"><path d="M12 5v14M5 12h14" /></svg>
        <span v-if="!celular">Nova receita</span>
      </button>
    </header>

    <div class="abas" role="tablist" aria-label="Mostrar">
      <button v-for="a in ABAS" :key="a.id" type="button" role="tab" :data-tutorial="`aba-${a.id}`" class="aba" :class="{ ativa: aba === a.id }" :aria-selected="aba === a.id" @click="aba = a.id">
        {{ celular ? a.curto : a.rotulo }}
      </button>
    </div>
    <label v-if="celular && aba !== 'CONSUMO'" class="campo-busca">
      <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><circle cx="11" cy="11" r="7" /><path d="M20 20l-3.5-3.5" /></svg>
      <input v-model="busca" aria-label="Buscar" placeholder="Buscar" />
    </label>

    <p v-if="erroCarga" class="erro-carga">{{ erroCarga }} <button type="button" class="bt" @click="carregar">Tentar de novo</button></p>
    <p v-else-if="carregando" class="apagado">Carregando…</p>
    <AbaIngredientes v-else-if="aba === 'INGREDIENTES'" :ingredientes="ingredientes" :busca="busca" :pode-entrada="pode('ESTOQUE_CRIAR')" :pode-editar="podeEditar" @mudou="atualizar" />
    <AbaConsumo v-else-if="aba === 'CONSUMO'" ref="consumo" />
    <template v-else>
      <div v-if="daAba.length" class="grade">
        <CartaoReceita v-for="r in daAba" :key="r.id" :receita="r" :pode-produzir="podeProduzir" @abrir="abrirReceita(r)" @produzir="produzindo = r" />
      </div>
      <div v-else class="vazio">
        <strong>{{ busca ? 'Nada encontrado' : aba === 'PREPARO' ? 'Nenhum pré-preparo' : aba === 'DRINK' ? 'Nenhum drink' : 'Nenhuma porção' }}</strong>
        <p v-if="!busca">{{ aba === 'PREPARO' ? 'Molho da casa, xarope, carne porcionada: o que a cozinha faz antes e as porções usam.' : 'Cadastre com o que vai em cada um, em kg e L. O estoque baixa sozinho a cada venda.' }}</p>
        <button v-if="podeEditar && !busca" type="button" class="bt bt-primario cadastrar" @click="editando = 'nova'">Cadastrar</button>
      </div>
    </template>

    <TutorialReceitas v-if="tutorial" v-model:passo="passoTutorial" @fechar="tutorial = false" @mostrar="mostrarNaTela" />
    <DestaqueTutorial v-if="destaque" :alvo="destaque.alvo" :titulo="destaque.titulo" :texto="destaque.texto" @voltar="voltarAoTutorial" />
    <DialogReceita
      v-if="editando"
      :receita="editando === 'nova' ? null : editando"
      :grupo="grupoAtual"
      :ingredientes="ingredientes"
      :categorias="categorias"
      :adicionais="adicionais"
      @fechar="editando = null"
      @salvo="atualizar"
      @adicionais="gerenciarAdicionais = true"
    />
    <DialogProducao v-if="produzindo" :receita="produzindo" @fechar="produzindo = null" @feito="atualizar" />
    <DialogAdicionais v-if="gerenciarAdicionais" :adicionais="adicionais" :ingredientes="ingredientes" :itens="vendaveis" @fechar="gerenciarAdicionais = false" @mudou="atualizar" />
  </section>
</template>

<style scoped>
.receitas-tela {
  min-width: 0;
  padding: 28px 32px 40px;
  display: flex;
  flex-direction: column;
  gap: 20px;
}
.topo {
  display: flex;
  align-items: center;
  gap: 12px;
}
.redondo {
  flex: none;
  width: 44px;
  height: 44px;
  padding: 0;
  border-radius: 14px;
}
h1 {
  margin: 0;
  font-size: 26px;
  font-weight: 700;
  letter-spacing: -0.02em;
  white-space: nowrap;
}
.espaco {
  flex: 1;
}
.busca {
  flex: 1 1 auto;
  min-width: 160px;
}
.busca input {
  height: 44px;
}
.resumo-linha {
  flex: none;
  display: flex;
  align-items: center;
  gap: 12px;
  height: 42px;
  margin-left: 8px;
  padding: 0 16px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel);
  font-size: 14px;
  color: var(--cor-texto-apagado);
  white-space: nowrap;
}
.resumo-linha b {
  color: var(--cor-texto);
}
.resumo-linha i {
  width: 1px;
  height: 18px;
  background: var(--cor-linha);
}
.alerta-res,
.alerta-res b {
  color: var(--cor-alerta) !important;
}
.link {
  padding: 0;
  border: 0;
  background: none;
  font-family: inherit;
  font-size: 14px;
  cursor: pointer;
}
.novo {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 44px;
  padding: 0 18px;
  border-radius: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.abas {
  align-self: center;
  display: flex;
  gap: 2px;
  padding: 4px;
  border: 1px solid var(--cor-linha);
  border-radius: calc(var(--raio-m) + 2px);
  background: var(--cor-painel);
}
.aba {
  height: 38px;
  padding: 0 16px;
  border: 0;
  border-radius: 9px;
  background: none;
  color: var(--cor-texto-apagado);
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  white-space: nowrap;
}
.aba.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.grade {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(330px, 1fr));
  grid-auto-rows: 1fr;
  gap: 16px;
  align-items: stretch;
}
.vazio {
  display: grid;
  justify-items: center;
  gap: 8px;
  padding: 48px 16px;
  border: 1px dashed var(--cor-linha);
  border-radius: var(--raio-l);
  text-align: center;
}
.vazio p {
  max-width: 460px;
  margin: 0 0 8px;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.cadastrar {
  height: 46px;
  padding: 0 20px;
  border-radius: 12px;
  font-weight: 600;
}
.apagado {
  margin: 0;
  color: var(--cor-texto-apagado);
}
.erro-carga {
  margin: 0;
  color: var(--cor-perigo);
}
@media (max-width: 1250px) {
  .resumo-linha {
    display: none;
  }
}
@media (max-width: 700px) {
  .receitas-tela {
    padding: 16px 14px 24px;
    gap: 14px;
  }
  .novo {
    width: 44px;
    padding: 0;
    justify-content: center;
  }
  .abas {
    align-self: stretch;
  }
  .aba {
    flex: 1;
    padding: 0 4px;
    font-size: 13px;
  }
  .grade {
    grid-template-columns: minmax(0, 1fr);
  }
}
.ajuda {
  position: relative;
}
.ajuda.nao-visto::after {
  content: '';
  position: absolute;
  top: 7px;
  right: 7px;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: var(--cor-chopp);
  box-shadow: 0 0 0 2px var(--cor-painel);
}
</style>
