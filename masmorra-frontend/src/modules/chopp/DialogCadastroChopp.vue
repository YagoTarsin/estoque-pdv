<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ImagemDrop from '@/components/comum/ImagemDrop.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { enviarImagem, estoqueApi, type Categoria, type Chopp, type ChoppForm } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'
import { litrosCurto, pct } from './chopp'

/**
 * Cadastro do chopp numa tela só: nome e foto, o barril que o bar compra (litros e preço), os copos com o preço e a
 * margem de verdade (já com a perda do barril), a perda normal e, ao criar, os barris que o bar já tem.
 */
const props = defineProps<{ chopp?: Chopp | null; categorias: Categoria[] }>()
const emit = defineEmits<{ fechar: []; salvo: [id: string]; excluido: [] }>()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()

interface Copo { produtoId: string | null; ml: string; preco: string }
const c = props.chopp ?? null
const PADROES = [20, 30, 50]
const nome = ref(c?.nome ?? '')
const categoriaId = ref<string | null>(c?.categoriaId ?? props.categorias.find((x) => x.nome.toLowerCase() === 'chopp')?.id ?? props.categorias[0]?.id ?? null)
const fornecedor = ref(c?.fornecedor ?? '')
const fotoKey = ref<string | null>(c?.fotoKey ?? null)
const arquivo = ref<File | null>(null)
const volume = ref(litrosCurto(c?.barrilVolumeMl ?? 50000))
const custo = ref(c ? paraCampo(c.barrilCusto) : '')
const perda = ref(c?.perdaPct ?? 8)
const tara = ref(c?.taraKg !== null && c?.taraKg !== undefined ? String(c.taraKg).replace('.', ',') : '')
const minimoBarris = ref(c && c.barrilVolumeMl ? Math.round((c.estoqueMinimo ?? 0) / c.barrilVolumeMl) : 1)
const barrisIniciais = ref(0)
const copos = ref<Copo[]>(c ? c.doses.map((d) => ({ produtoId: d.produtoId, ml: String(Math.round(d.ml)), preco: paraCampo(d.precoVenda) })) : [{ produtoId: null, ml: '300', preco: '' }, { produtoId: null, ml: '500', preco: '' }])
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const volumeMl = computed(() => (lerNumero(volume.value) ?? 0) * 1000)
/** Rendimento que vale para o custo do copo: a média dos últimos barris ou, sem histórico, 100 - perda normal. */
const rendimento = computed(() => (c?.resumo.rendimentoMedio != null ? Math.min(100, c.resumo.rendimentoMedio) : 100 - perda.value))
const custoMl = computed(() => (volumeMl.value ? (lerNumero(custo.value) ?? 0) / volumeMl.value : 0))
function margem(cp: Copo) {
  const ml = lerNumero(cp.ml) ?? 0
  const preco = lerNumero(cp.preco) ?? 0
  if (!ml || !preco || !custoMl.value) return null
  const custoReal = (ml * custoMl.value * 100) / Math.max(1, rendimento.value)
  return { custoReal, margem: ((preco - custoReal) / preco) * 100 }
}
const sugestoes = computed(() => [300, 400, 500, 1000].filter((ml) => !copos.value.some((cp) => lerNumero(cp.ml) === ml)))
const usaPadrao = computed(() => PADROES.find((l) => lerNumero(volume.value) === l) ?? null)

function adicionarCopo(ml = '') {
  copos.value.push({ produtoId: null, ml, preco: '' })
}

async function salvar() {
  erros.value = {}
  if (!nome.value.trim()) erros.value.nome = 'Informe o nome do chopp.'
  if (!volumeMl.value) erros.value.barrilVolumeMl = 'Informe os litros do barril.'
  if (lerNumero(custo.value) === null) erros.value.barrilCusto = 'Informe quanto custa o barril.'
  const doses = copos.value
    .filter((cp) => cp.ml.trim() || cp.preco.trim())
    .map((cp) => ({ produtoId: cp.produtoId, ml: lerNumero(cp.ml) ?? 0, precoVenda: lerNumero(cp.preco) ?? -1 }))
  if (doses.some((d) => d.ml <= 0 || d.precoVenda < 0)) erros.value.doses = 'Cada copo precisa do tamanho em ml e do preço.'
  const taraKg = tara.value.trim() ? lerNumero(tara.value) : null
  if (tara.value.trim() && (taraKg === null || taraKg < 0)) erros.value.taraKg = 'Peso inválido.'
  if (Object.keys(erros.value).length) return
  salvando.value = true
  try {
    const foto = arquivo.value ? await enviarImagem(arquivo.value) : fotoKey.value
    const f: ChoppForm = {
      nome: nome.value.trim(), categoriaId: categoriaId.value, fornecedor: fornecedor.value.trim() || null, fotoKey: foto,
      perdaPct: perda.value, barrilVolumeMl: volumeMl.value, barrilCusto: lerNumero(custo.value) ?? 0, taraKg,
      estoqueMinimo: minimoBarris.value * volumeMl.value, doses,
    }
    const salvo = c ? await estoqueApi.atualizarChopp(c.id, { ...f, version: c.version }) : await estoqueApi.criarChopp({ ...f, barrisIniciais: barrisIniciais.value })
    aviso.sucesso(c ? 'Chopp salvo' : 'Chopp cadastrado')
    emit('salvo', salvo.id)
    emit('fechar')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function excluir() {
  if (!c || !(await dialogo.confirmar('Excluir chopp', `Excluir "${c.nome}" e os copos dele do caixa?`))) return
  try {
    await estoqueApi.excluirChopp(c.id)
    aviso.sucesso('Chopp excluído')
    emit('excluido')
    emit('fechar')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
</script>

<template>
  <ModalBase :titulo="c ? 'Editar chopp' : 'Novo chopp'" largura="760px" @fechar="emit('fechar')">
    <form class="cadastro numeros" @submit.prevent="salvar">
      <div class="lado">
        <ImagemDrop :chave="fotoKey" altura="160px" @escolhido="(f) => (arquivo = f)" />
        <label class="campo">
          <span class="campo-rotulo">Nome</span>
          <input v-model="nome" class="entrada grande" maxlength="60" autocomplete="off" placeholder="Ex.: Chopp Pilsen" :aria-invalid="!!erros.nome" />
          <span v-if="erros.nome" class="campo-erro">{{ erros.nome }}</span>
        </label>
        <label class="campo">
          <span class="campo-rotulo">Categoria no caixa</span>
          <select v-model="categoriaId" class="entrada">
            <option v-for="k in categorias" :key="k.id" :value="k.id">{{ k.nome }}</option>
          </select>
        </label>
        <label class="campo">
          <span class="campo-rotulo">Fornecedor <i>(opcional)</i></span>
          <input v-model="fornecedor" class="entrada" maxlength="80" autocomplete="off" />
        </label>
      </div>

      <div class="form-aj">
        <section class="bloco">
          <h3>Barril que você compra</h3>
          <div class="duas-aj">
            <div class="campo">
              <span class="campo-rotulo">Litros</span>
              <div class="litros">
                <button v-for="l in PADROES" :key="l" type="button" :class="{ ativa: usaPadrao === l }" @click="volume = String(l)">{{ l }}</button>
                <input v-model="volume" class="entrada" inputmode="decimal" aria-label="Litros do barril" :aria-invalid="!!erros.barrilVolumeMl" />
              </div>
              <span v-if="erros.barrilVolumeMl" class="campo-erro">{{ erros.barrilVolumeMl }}</span>
            </div>
            <label class="campo">
              <span class="campo-rotulo">Preço do barril</span>
              <input v-model="custo" v-dinheiro class="entrada" :aria-invalid="!!erros.barrilCusto" />
              <span v-if="erros.barrilCusto" class="campo-erro">{{ erros.barrilCusto }}</span>
            </label>
          </div>
        </section>

        <section class="bloco">
          <h3>Copos e preços</h3>
          <ul class="copos">
            <li v-for="(cp, i) in copos" :key="i">
              <label class="ml"><input v-model="cp.ml" class="entrada" inputmode="numeric" :aria-label="`Tamanho do copo ${i + 1} em ml`" /><span>ml</span></label>
              <input v-model="cp.preco" v-dinheiro class="entrada preco" :aria-label="`Preço do copo ${i + 1}`" />
              <span v-if="margem(cp)" class="margem" :class="{ baixa: margem(cp)!.margem < 60 }" :title="`Custo de verdade do copo: ${moeda(margem(cp)!.custoReal)}`">
                {{ Math.round(margem(cp)!.margem) }}% de margem
              </span>
              <span v-else class="margem vazia">—</span>
              <button type="button" class="icone-aj perigo" :aria-label="`Tirar o copo ${i + 1}`" @click="copos.splice(i, 1)">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
              </button>
            </li>
          </ul>
          <div class="add-copos">
            <button v-for="ml in sugestoes" :key="ml" type="button" class="chip-add" @click="adicionarCopo(String(ml))">+ {{ ml }} ml</button>
            <button type="button" class="chip-add" @click="adicionarCopo()">+ outro</button>
          </div>
          <span v-if="erros.doses" class="campo-erro">{{ erros.doses }}</span>
          <p class="explica">A margem já conta o que se perde no barril ({{ pct(rendimento) }} de rendimento{{ c?.resumo.rendimentoMedio != null ? ' nos últimos barris' : ' esperado' }}). Cada copo aparece no caixa com o nome do chopp e o tamanho.</p>
        </section>

        <section class="bloco">
          <h3>Perda normal</h3>
          <div class="perda">
            <div class="passo">
              <button type="button" aria-label="Menos" :disabled="perda <= 0" @click="perda--">−</button>
              <output>{{ perda }}%</output>
              <button type="button" aria-label="Mais" :disabled="perda >= 50" @click="perda++">+</button>
            </div>
            <p class="explica">Espuma, limpeza da linha e o primeiro copo. Na troca do barril, o que não virou copo até {{ perda }}% entra como perda normal; o que passar disso aparece como desperdício.</p>
          </div>
          <span v-if="erros.perdaPct" class="campo-erro">{{ erros.perdaPct }}</span>
          <div class="duas-aj">
            <label class="campo">
              <span class="campo-rotulo">Barril vazio pesa (kg) <i>(opcional)</i></span>
              <input v-model="tara" class="entrada" inputmode="decimal" placeholder="Ex.: 13" :aria-invalid="!!erros.taraKg" />
              <span v-if="erros.taraKg" class="campo-erro">{{ erros.taraKg }}</span>
            </label>
            <div class="campo">
              <span class="campo-rotulo">Avisar quando sobrar</span>
              <div class="passo">
                <button type="button" aria-label="Menos" :disabled="minimoBarris <= 0" @click="minimoBarris--">−</button>
                <output>{{ minimoBarris }} {{ minimoBarris === 1 ? 'barril' : 'barris' }}</output>
                <button type="button" aria-label="Mais" @click="minimoBarris++">+</button>
              </div>
            </div>
          </div>
        </section>

        <section v-if="!c" class="bloco">
          <h3>Barris que você já tem</h3>
          <div class="perda">
            <div class="passo">
              <button type="button" aria-label="Menos" :disabled="barrisIniciais <= 0" @click="barrisIniciais--">−</button>
              <output>{{ barrisIniciais }}</output>
              <button type="button" aria-label="Mais" :disabled="barrisIniciais >= 20" @click="barrisIniciais++">+</button>
            </div>
            <p class="explica">{{ barrisIniciais ? 'O primeiro vai para a torneira e os outros ficam na fila, com o litro e o preço acima.' : 'Dá para lançar depois, quando chegarem.' }}</p>
          </div>
        </section>

        <button v-if="c" type="button" class="link-perigo" @click="excluir">Excluir chopp</button>
      </div>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">{{ c ? 'Salvar' : 'Cadastrar chopp' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="./dialogos.css"></style>
<style scoped>
.cadastro {
  display: grid;
  grid-template-columns: 230px minmax(0, 1fr);
  gap: 24px;
  align-items: start;
}
.lado {
  display: grid;
  gap: 14px;
}
.lado .campo {
  display: grid;
  gap: 6px;
}
.litros {
  display: flex;
  gap: 4px;
}
.litros button {
  flex: none;
  width: 42px;
  border: 1px solid var(--cor-linha);
  border-radius: 10px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  font-weight: 600;
  cursor: pointer;
}
.litros button.ativa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.litros .entrada {
  flex: 1;
  min-width: 0;
}
.copos {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 6px;
}
.copos li {
  display: grid;
  grid-template-columns: 110px minmax(0, 1fr) 128px 34px;
  align-items: center;
  gap: 8px;
}
.ml {
  position: relative;
  display: block;
}
.ml .entrada {
  padding-right: 34px;
}
.ml span {
  position: absolute;
  right: 12px;
  top: 50%;
  transform: translateY(-50%);
  font-size: 13px;
  color: var(--cor-texto-apagado);
  pointer-events: none;
}
.margem {
  font-size: 12.5px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
  white-space: nowrap;
}
.margem.baixa {
  color: var(--cor-alerta);
}
.margem.vazia {
  font-weight: 400;
}
.add-copos {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.chip-add {
  height: 30px;
  padding: 0 12px;
  border: 1px dashed var(--cor-linha);
  border-radius: 999px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.chip-add:hover {
  background: var(--cor-painel-2);
}
.perda {
  display: grid;
  grid-template-columns: 170px minmax(0, 1fr);
  align-items: center;
  gap: 14px;
}
@media (max-width: 700px) {
  .cadastro {
    grid-template-columns: minmax(0, 1fr);
  }
  .copos li {
    grid-template-columns: 92px minmax(0, 1fr) 34px;
  }
  .copos .margem {
    grid-column: 1 / 3;
    grid-row: 2;
    margin-top: -2px;
  }
  .perda {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
