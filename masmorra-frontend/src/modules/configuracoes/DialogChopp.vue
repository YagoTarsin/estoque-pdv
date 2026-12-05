<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ImagemDrop from '@/components/comum/ImagemDrop.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { enviarImagem, estoqueApi, type Barril, type Categoria, type Chopp, type Dose } from '@/services/estoque/estoque'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'

/** Gerenciar chopp: as três abas do app desktop (marcas, tamanhos e preços, barris) + o "Criar chopp completo". */
const emit = defineEmits<{ fechar: [] }>()
const dialogo = useDialogoStore()

type Aba = 'marcas' | 'doses' | 'barris'
const aba = ref<Aba>('marcas')
const chopps = ref<Chopp[]>([])
const categorias = ref<Categoria[]>([])
const selecionadoId = ref<string | null>(null)
const doseSelecionada = ref<string | null>(null)
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const chopp = computed(() => chopps.value.find((c) => c.id === selecionadoId.value) ?? null)
const torneira = (c: Chopp) => c.barris.find((b) => b.situacao === 'NA_TORNEIRA') ?? null
const litros = (ml: number) => (ml / 1000).toFixed(1)
const categoriaPadrao = (nome: string) => categorias.value.find((c) => c.nome.toLowerCase() === nome.toLowerCase())?.id ?? categorias.value[0]?.id ?? null

async function atualizar() {
  chopps.value = await estoqueApi.chopps()
  if (!chopps.value.some((c) => c.id === selecionadoId.value)) selecionadoId.value = null
}

function textoChopp(c: Chopp) {
  return `${c.nome.toUpperCase()}  |  ${litros(c.quantidadeMl)} L  |  ${torneira(c) ? '🟢 na torneira' : '⚪ sem barril ativo'}`
}
function textoDose(d: Dose) {
  const margem = d.precoVenda ? ((d.precoVenda - d.custo) / d.precoVenda) * 100 : 0
  return `${d.nome.toUpperCase()}  |  ${Math.round(d.ml)} ml  |  ${moeda(d.precoVenda)}  |  Custo: ${moeda(d.custo)}  |  Margem: ${margem.toFixed(1)}%`
}
const SITUACAO: Record<Barril['situacao'], string> = { NA_TORNEIRA: '🟢 NA TORNEIRA', CHEIO: '🔵 CHEIO', ESGOTADO: '⚫ ESGOTADO' }
function textoBarril(b: Barril) {
  return `Barril #${b.numero}  |  ${SITUACAO[b.situacao]}  |  Total: ${litros(b.volumeMl)}L  Vendido: ${litros(b.vendidoMl)}L  Restante: ${litros(b.restanteMl)}L  |  Custo: ${moeda(b.custo)}`
}

async function precisaChopp(texto = "Selecione um chopp na aba 'Marcas de chopp' primeiro.") {
  if (chopp.value) return true
  await dialogo.informar('Aviso', texto)
  return false
}

async function executar(acao: () => Promise<unknown>, erroTitulo = 'Erro') {
  salvando.value = true
  erros.value = {}
  try {
    await acao()
    await atualizar()
    return true
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) await dialogo.informar(erroTitulo, mensagemDeErro(e))
    return false
  } finally {
    salvando.value = false
  }
}

// ------------------------------------------------------------------ marca (novo / editar / excluir)
interface FormChopp { id?: string; nome: string; categoriaId: string | null; custo: string; custoOriginal: string; minimo: string; fornecedor: string; fotoKey: string | null; arquivo: File | null; situacao: string; version?: number }
const formChopp = ref<FormChopp | null>(null)

function novoChopp() {
  erros.value = {}
  formChopp.value = { nome: '', categoriaId: categoriaPadrao('Doses'), custo: '', custoOriginal: '', minimo: '0', fornecedor: '', fotoKey: null, arquivo: null, situacao: 'Nenhuma imagem selecionada' }
}

async function editarChopp() {
  if (!(await precisaChopp('Selecione um chopp na lista para editar.'))) return
  const c = chopp.value!
  const custo = paraCampo(c.custoMl * 50_000)
  erros.value = {}
  formChopp.value = { id: c.id, nome: c.nome, categoriaId: c.categoriaId, custo, custoOriginal: custo, minimo: String(Math.floor(c.estoqueMinimo / 1000)), fornecedor: c.fornecedor ?? '', fotoKey: c.fotoKey, arquivo: null, situacao: c.fotoKey ? 'Imagem atual carregada' : 'Nenhuma imagem selecionada', version: c.version }
}

async function salvarChopp() {
  const f = formChopp.value!
  if (!f.nome.trim()) return
  const ok = await executar(async () => {
    const fotoKey = f.arquivo ? await enviarImagem(f.arquivo) : f.fotoKey
    const dados = { nome: f.nome.trim(), categoriaId: f.categoriaId, estoqueMinimo: (Number(f.minimo) || 0) * 1000, fornecedor: f.fornecedor.trim() || null, fotoKey }
    const custoBarril = lerNumero(f.custo) !== lerNumero(f.custoOriginal) ? lerNumero(f.custo) ?? 0 : null
    if (f.id) await estoqueApi.atualizarChopp(f.id, { ...dados, custoBarril, version: f.version! })
    else selecionadoId.value = (await estoqueApi.criarChopp({ ...dados, custoBarril, doses: [] })).id
  })
  if (ok) formChopp.value = null
}

async function excluirChopp() {
  if (!(await precisaChopp('Selecione um chopp na lista para excluir.'))) return
  const c = chopp.value!
  if (!(await dialogo.confirmar('Excluir Chopp', `Excluir '${c.nome}'?\n\nIsso removerá a marca, todas as doses e barris associados.\nO histórico de vendas será preservado.`))) return
  try {
    await estoqueApi.excluirChopp(c.id)
    selecionadoId.value = null
    await atualizar()
  } catch (e) {
    await dialogo.informar('Erro', `Não foi possível excluir: ${mensagemDeErro(e)}`)
  }
}

// ------------------------------------------------------------------ doses
interface FormDose { id?: string; nome: string; categoriaId: string | null; ml: string; preco: string }
const formDose = ref<FormDose | null>(null)
const kpiDose = computed(() => {
  const f = formDose.value
  const ml = Number(f?.ml)
  if (!f || !chopp.value || !ml) return 'Custo: R$ —    Margem: —%'
  const custo = chopp.value.custoMl * ml
  const preco = lerNumero(f.preco) ?? 0
  return `Custo: ${moeda(custo)}    Margem: ${(preco > 0 ? ((preco - custo) / preco) * 100 : 0).toFixed(1)}%`
})

async function novaDose() {
  if (!(await precisaChopp())) return
  erros.value = {}
  formDose.value = { nome: '', categoriaId: categoriaPadrao('Doses'), ml: '', preco: '' }
}

async function editarDose() {
  const d = chopp.value?.doses.find((x) => x.produtoId === doseSelecionada.value)
  if (!d) return dialogo.informar('Aviso', 'Selecione uma dose para editar.')
  erros.value = {}
  formDose.value = { id: d.produtoId, nome: d.nome, categoriaId: d.categoriaId, ml: String(Math.round(d.ml)), preco: paraCampo(d.precoVenda) }
}

async function salvarDose() {
  const f = formDose.value!
  const ml = Number(f.ml)
  if (!f.nome.trim() || !(ml > 0)) return
  const c = chopp.value!
  const ok = await executar(() =>
    f.id
      ? estoqueApi.atualizarDose(c.id, f.id, { nome: f.nome.trim(), categoriaId: f.categoriaId, ml, precoVenda: lerNumero(f.preco) ?? 0 })
      : estoqueApi.adicionarDose(c.id, ml, lerNumero(f.preco) ?? 0, f.nome.trim(), f.categoriaId),
  )
  if (ok) formDose.value = null
}

async function excluirDose() {
  const d = chopp.value?.doses.find((x) => x.produtoId === doseSelecionada.value)
  if (!d || !(await dialogo.confirmar('Excluir Dose', `Excluir a dose '${d.nome}'?`))) return
  await executar(() => estoqueApi.removerDose(chopp.value!.id, d.produtoId))
  doseSelecionada.value = null
}

// ------------------------------------------------------------------ barris
const formBarril = ref<{ numero: string; volume: string; custo: string } | null>(null)

async function novoBarril() {
  if (!(await precisaChopp())) return
  erros.value = {}
  formBarril.value = { numero: String(Math.max(0, ...chopp.value!.barris.map((b) => b.numero)) + 1), volume: '50', custo: '' }
}

async function salvarBarril() {
  const f = formBarril.value!
  const vol = Number(f.volume.replace(',', '.'))
  if (!(vol > 0)) return
  const ok = await executar(() => estoqueApi.adicionarBarril(chopp.value!.id, Number(f.numero) || 1, Math.round(vol * 1000), lerNumero(f.custo) ?? 0))
  if (ok) formBarril.value = null
}

async function encerrarBarril() {
  if (!(await precisaChopp())) return
  const b = torneira(chopp.value!)
  if (!b) return dialogo.informar('Sem Barril Ativo', 'Não há barril na torneira para este chopp.')
  const vendido = Math.min(b.vendidoMl, b.volumeMl)
  const residuo = Math.max(0, b.volumeMl - vendido)
  const custoPerda = b.volumeMl > 0 ? (residuo * b.custo) / b.volumeMl : 0
  const msg = `Encerrar Barril #${b.numero}?\n\nVolume nominal:  ${litros(b.volumeMl)} L\nVolume vendido:  ${litros(vendido)} L\nResíduo (perda): ${litros(residuo)} L\nCusto da perda:  ${moeda(custoPerda)}`
  if (!(await dialogo.confirmar('Encerrar Barril', msg))) return
  try {
    const r = await estoqueApi.encerrarBarril(b.id)
    await atualizar()
    const proximo = chopp.value ? torneira(chopp.value) : null
    let ok = `Barril #${b.numero} encerrado.\nPerda registrada: ${litros(r.residuoMl)} L  (custo ${moeda(r.custoPerda)})`
    ok += proximo ? `\n\nPróximo barril #${proximo.numero} ativado.` : '\n\nNenhum barril em fila. Adicione novos barris.'
    await dialogo.informar('Barril Encerrado', ok)
  } catch (e) {
    await dialogo.informar('Erro', mensagemDeErro(e))
  }
}

// ------------------------------------------------------------------ criar chopp completo
interface Wizard { nome: string; categoriaId: string | null; tamanhos: { ml: string; preco: string }[]; comBarril: boolean; numero: string; volume: string; custo: string; nomeInvalido: boolean }
const wizard = ref<Wizard | null>(null)

function abrirWizard() {
  erros.value = {}
  wizard.value = { nome: '', categoriaId: categoriaPadrao('Chopp'), tamanhos: [{ ml: '300', preco: '' }, { ml: '400', preco: '' }, { ml: '500', preco: '' }], comBarril: false, numero: '1', volume: '', custo: '', nomeInvalido: false }
}

async function criarTudo() {
  const w = wizard.value!
  if (!w.nome.trim()) {
    w.nomeInvalido = true
    return
  }
  const doses = w.tamanhos
    .map((t) => ({ ml: Math.trunc(Number(t.ml.replace(',', '.')) || 0), precoVenda: lerNumero(t.preco) ?? 0 }))
    .filter((t) => t.ml > 0 && t.precoVenda > 0)
  if (!doses.length) return dialogo.informar('Aviso', 'Preencha o preço de pelo menos um tamanho (ex: 400ml).')
  let barril = null
  if (w.comBarril) {
    const vol = Number(w.volume.replace(',', '.')) || 0
    if (vol <= 0) return dialogo.informar('Aviso', 'Informe o volume do barril em litros (ex: 30) — ou desmarque a opção.')
    barril = { numero: Number(w.numero) || 1, volumeMl: Math.round(vol * 1000), custo: lerNumero(w.custo) ?? 0 }
  }
  const ok = await executar(async () => {
    const c = await estoqueApi.criarChopp({ nome: w.nome.trim(), categoriaId: w.categoriaId, estoqueMinimo: 0, doses, barril })
    selecionadoId.value = c.id
  }, 'Erro')
  if (ok) wizard.value = null
  else if (!Object.keys(erros.value).length) return
  else await dialogo.informar('Erro', `Falha ao criar o chopp — nada foi salvo.\n${Object.values(erros.value).join('\n')}`)
}

onMounted(async () => {
  categorias.value = await estoqueApi.categorias()
  await atualizar()
})
</script>

<template>
  <ModalBase titulo="Gerenciar chopp" largura="700px" altura="680px" @fechar="emit('fechar')">
    <div class="coluna">
      <button type="button" class="btn btn-primario wizard" @click="abrirWizard">✨&nbsp;&nbsp;CRIAR NOVO CHOPP COMPLETO</button>

      <nav class="abas" role="tablist">
        <button v-for="[id, nome] in ([['marcas', 'MARCAS DE CHOPP'], ['doses', 'TAMANHOS E PREÇOS'], ['barris', 'BARRIS EM ESTOQUE']] as const)" :key="id" type="button" role="tab" class="aba" :class="{ ativa: aba === id }" @click="aba = id">{{ nome }}</button>
      </nav>

      <div class="painel-aba">
        <template v-if="aba === 'marcas'">
          <div class="cabeca">
            <p class="rotulo">CHOPPES CADASTRADOS</p>
            <button type="button" class="btn btn-sec" @click="editarChopp">EDITAR</button>
            <button type="button" class="btn btn-sec" @click="excluirChopp">EXCLUIR</button>
            <button type="button" class="btn btn-primario btn-sec" @click="novoChopp">+ NOVO CHOPP</button>
          </div>
          <ul class="lista">
            <li v-for="c in chopps" :key="c.id" :class="{ selecionado: selecionadoId === c.id }" @click="selecionadoId = c.id; doseSelecionada = null">{{ textoChopp(c) }}</li>
          </ul>
        </template>

        <template v-else-if="aba === 'doses'">
          <div class="cabeca">
            <p class="rotulo">{{ chopp ? `DOSES DE: ${chopp.nome.toUpperCase()}` : 'Selecione um chopp na aba anterior' }}</p>
            <button type="button" class="btn btn-primario btn-sec" @click="novaDose">+ NOVA DOSE</button>
          </div>
          <ul class="lista">
            <li v-for="d in chopp?.doses ?? []" :key="d.produtoId" :class="{ selecionado: doseSelecionada === d.produtoId }" @click="doseSelecionada = d.produtoId" @dblclick="doseSelecionada = d.produtoId; editarDose()">{{ textoDose(d) }}</li>
          </ul>
          <div class="linha-botoes">
            <button type="button" class="btn btn-sec" @click="editarDose">EDITAR DOSE</button>
            <button type="button" class="btn btn-sec" @click="excluirDose">EXCLUIR DOSE</button>
          </div>
        </template>

        <template v-else>
          <div class="cabeca">
            <p class="rotulo">{{ chopp ? `BARRIS DE: ${chopp.nome.toUpperCase()}` : 'Selecione um chopp na aba anterior' }}</p>
            <button type="button" class="btn btn-primario btn-sec" @click="novoBarril">+ NOVO BARRIL</button>
          </div>
          <ul class="lista">
            <li v-for="b in chopp?.barris ?? []" :key="b.id" class="sem-selecao">{{ textoBarril(b) }}</li>
          </ul>
          <button type="button" class="btn btn-sec btn-largo" @click="encerrarBarril">ENCERRAR BARRIL ATIVO (NA TORNEIRA)</button>
        </template>
      </div>

      <button type="button" class="btn btn-largo" @click="emit('fechar')">CONCLUIR</button>
    </div>

    <!-- Novo / editar chopp -->
    <ModalBase v-if="formChopp" :titulo="formChopp.id ? 'Editar chopp / insumo' : 'Novo chopp / insumo'" largura="520px" @fechar="formChopp = null">
      <form class="grade" @submit.prevent="salvarChopp">
        <label for="ch-nome">NOME</label>
        <span><input id="ch-nome" v-model="formChopp.nome" class="entrada" maxlength="60" autofocus /><span class="campo-erro">{{ erros.nome }}</span></span>
        <label for="ch-cat">CATEGORIA</label>
        <select id="ch-cat" v-model="formChopp.categoriaId" class="entrada"><option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nome }}</option></select>
        <label for="ch-custo">CUSTO BARRIL (R$)</label>
        <input id="ch-custo" v-model="formChopp.custo" v-dinheiro class="entrada" inputmode="decimal" />
        <label for="ch-min">ESTOQUE MÍN. (L)</label>
        <input id="ch-min" v-model="formChopp.minimo" class="entrada" inputmode="numeric" placeholder="litros" />
        <label for="ch-forn">FORNECEDOR</label>
        <input id="ch-forn" v-model="formChopp.fornecedor" class="entrada" maxlength="80" />
      </form>
      <p class="rotulo">IMAGEM</p>
      <ImagemDrop :chave="formChopp.fotoKey" @escolhido="(f) => { formChopp!.arquivo = f; formChopp!.situacao = 'Imagem selecionada' }" />
      <p class="sub centro">{{ formChopp.situacao }}</p>
      <template #rodape>
        <button type="button" class="btn a-esquerda" @click="formChopp = null">CANCELAR</button>
        <button type="button" class="btn btn-primario" :disabled="salvando || !formChopp.nome.trim()" @click="salvarChopp">SALVAR CHOPP</button>
      </template>
    </ModalBase>

    <!-- Nova / editar dose -->
    <ModalBase v-if="formDose" :titulo="formDose.id ? 'Editar dose' : 'Nova dose'" largura="460px" @fechar="formDose = null">
      <form class="grade" @submit.prevent="salvarDose">
        <label for="ds-nome">NOME DA DOSE</label>
        <span><input id="ds-nome" v-model="formDose.nome" class="entrada" placeholder="Ex: Chopp 400ml" maxlength="80" autofocus /><span class="campo-erro">{{ erros.nome || erros.doses }}</span></span>
        <label for="ds-cat">CATEGORIA</label>
        <select id="ds-cat" v-model="formDose.categoriaId" class="entrada"><option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nome }}</option></select>
        <label for="ds-ml">TAMANHO (ml)</label>
        <span><input id="ds-ml" v-model="formDose.ml" class="entrada" inputmode="numeric" placeholder="400" /><span class="campo-erro">{{ erros.ml }}</span></span>
        <label for="ds-preco">PREÇO (R$)</label>
        <input id="ds-preco" v-model="formDose.preco" v-dinheiro class="entrada" inputmode="decimal" />
      </form>
      <p class="kpi">{{ kpiDose }}</p>
      <template #rodape>
        <button type="button" class="btn a-esquerda" @click="formDose = null">CANCELAR</button>
        <button type="button" class="btn btn-primario" :disabled="salvando || !formDose.nome.trim() || !(Number(formDose.ml) > 0)" @click="salvarDose">SALVAR DOSE</button>
      </template>
    </ModalBase>

    <!-- Novo barril -->
    <ModalBase v-if="formBarril" titulo="Novo barril" largura="440px" @fechar="formBarril = null">
      <form class="grade" @submit.prevent="salvarBarril">
        <label for="br-num">NÚMERO DO BARRIL</label>
        <span><input id="br-num" v-model="formBarril.numero" class="entrada" inputmode="numeric" /><span class="campo-erro">{{ erros.numero }}</span></span>
        <label for="br-vol">VOLUME (L)</label>
        <input id="br-vol" v-model="formBarril.volume" class="entrada" inputmode="decimal" placeholder="litros (ex: 50)" />
        <label for="br-custo">CUSTO DO BARRIL (R$)</label>
        <input id="br-custo" v-model="formBarril.custo" v-dinheiro class="entrada" inputmode="decimal" autofocus />
      </form>
      <template #rodape>
        <button type="button" class="btn a-esquerda" @click="formBarril = null">CANCELAR</button>
        <button type="button" class="btn btn-primario" :disabled="salvando" @click="salvarBarril">ADICIONAR</button>
      </template>
    </ModalBase>

    <!-- Criar chopp completo -->
    <ModalBase v-if="wizard" titulo="Criar chopp completo" largura="520px" altura="620px" @fechar="wizard = null">
      <p class="sub">Marca, tamanhos e primeiro barril — tudo em uma tela.</p>
      <p class="secao">1.&nbsp; MARCA</p>
      <p class="rotulo">NOME DA MARCA</p>
      <input v-model="wizard.nome" class="entrada" :class="{ invalido: wizard.nomeInvalido }" placeholder="ex: Heineken" maxlength="60" autofocus @input="wizard.nomeInvalido = false" />
      <p class="rotulo">CATEGORIA</p>
      <select v-model="wizard.categoriaId" class="entrada"><option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nome }}</option></select>

      <p class="secao">2.&nbsp; TAMANHOS E PREÇOS</p>
      <p class="sub">Preencha o preço dos tamanhos que você vende — linhas sem preço são ignoradas. O nome do produto é gerado automaticamente (ex: Heineken 400ml).</p>
      <div class="tamanho cab"><span class="rotulo">VOLUME (ml)</span><span></span><span class="rotulo">PREÇO DE VENDA (R$)</span><span></span></div>
      <div v-for="(t, i) in wizard.tamanhos" :key="i" class="tamanho">
        <input v-model="t.ml" class="entrada" inputmode="numeric" placeholder="400" />
        <span class="sub">ml →</span>
        <input v-model="t.preco" v-dinheiro class="entrada" inputmode="decimal" placeholder="R$ 0,00" />
        <button type="button" class="btn btn-texto" aria-label="Remover tamanho" @click="wizard.tamanhos.splice(i, 1)">×</button>
      </div>
      <button type="button" class="btn btn-sec" @click="wizard.tamanhos.push({ ml: '', preco: '' })">+ Adicionar tamanho</button>

      <p class="secao">3.&nbsp; PRIMEIRO BARRIL&nbsp; (opcional)</p>
      <label class="check"><input v-model="wizard.comBarril" type="checkbox" /> Adicionar primeiro barril agora</label>
      <div v-if="wizard.comBarril" class="grade">
        <label for="wz-num">NÚMERO DO BARRIL</label>
        <input id="wz-num" v-model="wizard.numero" class="entrada curto" inputmode="numeric" />
        <label for="wz-vol">VOLUME (litros)</label>
        <input id="wz-vol" v-model="wizard.volume" class="entrada" inputmode="decimal" placeholder="ex: 30" />
        <label for="wz-custo">CUSTO DO BARRIL (R$)</label>
        <input id="wz-custo" v-model="wizard.custo" v-dinheiro class="entrada" inputmode="decimal" placeholder="R$ 0,00" />
      </div>
      <template #rodape>
        <button type="button" class="btn a-esquerda" @click="wizard = null">Cancelar</button>
        <button type="button" class="btn btn-primario" :disabled="salvando" @click="criarTudo">CRIAR TUDO</button>
      </template>
    </ModalBase>
  </ModalBase>
</template>

<style scoped src="./janela.css"></style>
<style scoped>
.wizard {
  min-height: 48px;
  width: 100%;
}
.abas {
  display: flex;
  gap: 2px;
  border-bottom: 1px solid var(--cor-linha);
}
.aba {
  padding: 10px 16px;
  border: 0;
  border-bottom: 3px solid transparent;
  background: none;
  color: var(--cor-texto-apagado);
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}
.aba.ativa {
  color: var(--cor-texto);
  border-bottom-color: var(--cor-destaque);
}
.painel-aba {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding: 15px;
  border: 1px solid var(--cor-linha);
  border-top: 0;
}
.sem-selecao {
  cursor: default;
}
.centro {
  text-align: center;
}
.secao {
  margin: 8px 0 0;
  padding-bottom: 4px;
  border-bottom: 1px solid var(--cor-linha);
  color: var(--cor-destaque);
  font-size: 12px;
  font-weight: 800;
}
.tamanho {
  display: grid;
  grid-template-columns: 110px 35px 1fr 30px;
  gap: 8px;
  align-items: center;
}
.curto {
  width: 80px;
}
.invalido {
  border-color: var(--cor-perigo-acao) !important;
}
</style>
