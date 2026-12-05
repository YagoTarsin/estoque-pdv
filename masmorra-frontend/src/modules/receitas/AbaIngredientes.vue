<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { fatorTela, paraTela, qtd, receitasApi, UNIDADE_TELA, type Ingrediente, type Lote } from '@/services/estoque/receitas'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda } from '@/utils/formatacao'

/**
 * Ingredientes: saldo em kg/L (e em embalagens), o que vence primeiro, entrada pela embalagem com validade e
 * descarte do vencido. "Como compra" guarda a embalagem, o fator de correção padrão e a validade sugerida.
 */
const props = defineProps<{ ingredientes: Ingrediente[]; busca: string; podeEntrada: boolean; podeEditar: boolean }>()
const emit = defineEmits<{ mudou: [] }>()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()

const filtro = ref<'todos' | 'vencendo' | 'baixo'>('todos')
const lista = computed(() => {
  const t = props.busca.trim().toLowerCase()
  return props.ingredientes.filter((i) => (!t || i.nome.toLowerCase().includes(t))
    && (filtro.value === 'todos' || (filtro.value === 'baixo' ? i.baixo : i.lotes.some((l) => l.dias <= 2))))
})
const vencendo = computed(() => props.ingredientes.filter((i) => i.lotes.some((l) => l.dias <= 2)).length)
const baixos = computed(() => props.ingredientes.filter((i) => i.baixo).length)

const emEmbalagens = (i: Ingrediente) => (i.embalagemQtd ? i.saldo / i.embalagemQtd : null)
/** "pacote" → "pacotes" quando passa de 1 (nomes curtos como "kg" ficam como estão). */
function plural(nome: string, n: number) {
  const t = nome.toLowerCase()
  return n > 1 && /[aeo]$/.test(t) ? `${t}s` : t
}
const DATA = (iso: string) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`
function tomLote(l: Lote) {
  return l.dias < 0 ? 'perigo' : l.dias <= 2 ? 'alerta' : 'ok'
}
function textoLote(l: Lote) {
  return l.dias < 0 ? `vencido ${DATA(l.validade)}` : l.dias === 0 ? 'vence hoje' : l.dias === 1 ? 'vence amanhã' : `vence ${DATA(l.validade)}`
}

// ---------------------------------------------------------------- entrada
const entrada = ref<{ ing: Ingrediente; porEmbalagem: boolean; embalagens: number; custo: string; quantidade: string; validade: string } | null>(null)
const erros = ref<Record<string, string>>({})
const salvando = ref(false)
function hojeMais(dias: number | null) {
  if (dias === null) return ''
  const d = new Date(Date.now() + dias * 86400_000)
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
function abrirEntrada(i: Ingrediente) {
  erros.value = {}
  entrada.value = { ing: i, porEmbalagem: !!i.embalagemQtd, embalagens: 1, custo: '', quantidade: '', validade: hojeMais(i.validadeDias) }
}
const entraTotal = computed(() => {
  const e = entrada.value
  if (!e) return 0
  return e.porEmbalagem ? e.embalagens * (e.ing.embalagemQtd ?? 0) : (lerNumero(e.quantidade) ?? 0) * fatorTela(e.ing.unidade)
})
async function salvarEntrada() {
  const e = entrada.value!
  erros.value = {}
  if (!entraTotal.value) {
    erros.value.quantidade = 'Informe quanto chegou.'
    return
  }
  salvando.value = true
  try {
    const custo = lerNumero(e.custo)
    await receitasApi.entrada(e.ing.id, e.porEmbalagem
      ? { embalagens: e.embalagens, custoEmbalagem: custo, validade: e.validade || null }
      : { quantidade: entraTotal.value, custoUnitario: custo === null ? null : custo / fatorTela(e.ing.unidade), validade: e.validade || null })
    aviso.sucesso(`${e.ing.nome}: +${qtd(entraTotal.value, e.ing.unidade)}`)
    entrada.value = null
    emit('mudou')
  } catch (err) {
    erros.value = camposDoErro(err)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(err))
  } finally {
    salvando.value = false
  }
}

// ---------------------------------------------------------------- como compra
const compra = ref<{ ing: Ingrediente; nome: string; qtd: string; fator: string; validade: string } | null>(null)
function abrirCompra(i: Ingrediente) {
  erros.value = {}
  compra.value = {
    ing: i, nome: i.embalagemNome ?? '', qtd: i.embalagemQtd ? paraTela(i.embalagemQtd, i.unidade) : '',
    fator: i.fatorCorrecao ? String(i.fatorCorrecao).replace('.', ',') : '', validade: i.validadeDias != null ? String(i.validadeDias) : '',
  }
}
async function salvarCompra() {
  const c = compra.value!
  erros.value = {}
  const q = lerNumero(c.qtd)
  if (c.nome.trim() && !(q && q > 0)) erros.value.embalagemQtd = 'Quanto vem em cada embalagem?'
  if (Object.keys(erros.value).length) return
  salvando.value = true
  try {
    const fator = lerNumero(c.fator)
    await receitasApi.compra(c.ing.id, {
      embalagemNome: c.nome.trim() || null, embalagemQtd: c.nome.trim() && q ? q * fatorTela(c.ing.unidade) : null,
      fatorCorrecao: fator && fator > 1 ? fator : null, validadeDias: c.validade.trim() ? Number(c.validade) : null,
    })
    aviso.sucesso('Salvo')
    compra.value = null
    emit('mudou')
  } catch (err) {
    erros.value = camposDoErro(err)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(err))
  } finally {
    salvando.value = false
  }
}

async function descartar(i: Ingrediente, l: Lote) {
  if (!(await dialogo.confirmar('Descartar lote', `Jogar fora ${qtd(l.restante, i.unidade)} de ${i.nome} (${textoLote(l)})? Entra como perda "Produto vencido".`))) return
  try {
    await receitasApi.descartarLote(l.id)
    aviso.sucesso('Lote descartado')
    emit('mudou')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
</script>

<template>
  <section class="ingredientes numeros">
    <div class="seg" role="radiogroup" aria-label="Mostrar">
      <button type="button" :class="{ ativa: filtro === 'todos' }" @click="filtro = 'todos'">Todos</button>
      <button type="button" :class="{ ativa: filtro === 'vencendo' }" @click="filtro = 'vencendo'">Vencendo <span v-if="vencendo" class="n">{{ vencendo }}</span></button>
      <button type="button" :class="{ ativa: filtro === 'baixo' }" @click="filtro = 'baixo'">Acabando <span v-if="baixos" class="n">{{ baixos }}</span></button>
    </div>

    <ul v-if="lista.length" class="lista">
      <li v-for="i in lista" :key="i.id" class="item">
        <div class="quem">
          <strong>{{ i.nome }}<span v-if="i.tipo === 'PREPARO'" class="tag">pré-preparo</span></strong>
          <small>
            {{ i.embalagemNome ? `${i.embalagemNome} de ${qtd(i.embalagemQtd, i.unidade)}` : 'sem embalagem cadastrada' }}<template v-if="i.fatorCorrecao"> · fator {{ String(i.fatorCorrecao).replace('.', ',') }}</template>
            · {{ moeda(i.custoUnitario * fatorTela(i.unidade)) }}/{{ UNIDADE_TELA[i.unidade] }}<template v-if="i.usadoEm"> · em {{ i.usadoEm }} {{ i.usadoEm === 1 ? 'receita' : 'receitas' }}</template>
          </small>
        </div>
        <div class="saldo" :class="{ baixo: i.baixo }">
          <b>{{ qtd(i.saldo, i.unidade) }}</b>
          <small v-if="emEmbalagens(i) !== null">≈ {{ emEmbalagens(i)!.toLocaleString('pt-BR', { maximumFractionDigits: 1 }) }} {{ plural(i.embalagemNome ?? '', emEmbalagens(i)!) }}</small>
          <small v-if="i.baixo" class="aviso">abaixo do mínimo</small>
        </div>
        <div class="lotes">
          <span v-for="l in i.lotes.slice(0, 3)" :key="l.id" class="lote" :class="tomLote(l)">
            {{ textoLote(l) }} · {{ qtd(l.restante, i.unidade) }}
            <button v-if="l.dias <= 2 && podeEntrada" type="button" class="descartar" :aria-label="`Descartar o lote de ${i.nome}`" @click="descartar(i, l)">Descartar</button>
          </span>
        </div>
        <div class="acoes">
          <button v-if="podeEntrada && i.tipo !== 'PREPARO'" type="button" class="bt bt-pequeno" @click="abrirEntrada(i)">Entrada</button>
          <button v-if="podeEditar && i.tipo !== 'PREPARO'" type="button" class="icone-aj" :aria-label="`Como ${i.nome} é comprado`" title="Como compra" @click="abrirCompra(i)">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M4 20h4L19 9l-4-4L4 16z" /><path d="M13.5 6.5l4 4" /></svg>
          </button>
        </div>
      </li>
    </ul>
    <p v-else class="vazio-aj"><strong>Nada por aqui.</strong>{{ filtro === 'vencendo' ? 'Nenhum lote vencendo nos próximos 2 dias.' : filtro === 'baixo' ? 'Nenhum ingrediente abaixo do mínimo.' : 'Cadastre ingredientes (insumos) no Estoque.' }}</p>

    <!-- entrada pela embalagem -->
    <ModalBase v-if="entrada" titulo="Entrada" :subtitulo="`${entrada.ing.nome} · tem ${qtd(entrada.ing.saldo, entrada.ing.unidade)}`" largura="460px" @fechar="entrada = null">
      <form class="form-aj" @submit.prevent="salvarEntrada">
        <div v-if="entrada.ing.embalagemQtd" class="seg largo">
          <button type="button" :class="{ ativa: entrada.porEmbalagem }" @click="entrada.porEmbalagem = true">Por {{ entrada.ing.embalagemNome?.toLowerCase() }}</button>
          <button type="button" :class="{ ativa: !entrada.porEmbalagem }" @click="entrada.porEmbalagem = false">Em {{ UNIDADE_TELA[entrada.ing.unidade] }}</button>
        </div>
        <div v-if="entrada.porEmbalagem" class="campo">
          <span class="campo-rotulo">Quantos {{ plural(entrada.ing.embalagemNome ?? '', 2) }} de {{ qtd(entrada.ing.embalagemQtd, entrada.ing.unidade) }}</span>
          <div class="passo">
            <button type="button" aria-label="Menos" :disabled="entrada.embalagens <= 1" @click="entrada.embalagens--">−</button>
            <output>{{ entrada.embalagens }}</output>
            <button type="button" aria-label="Mais" @click="entrada.embalagens++">+</button>
          </div>
        </div>
        <label v-else class="campo">
          <span class="campo-rotulo">Quanto chegou ({{ UNIDADE_TELA[entrada.ing.unidade] }})</span>
          <input v-model="entrada.quantidade" class="entrada grande" inputmode="decimal" :aria-invalid="!!erros.quantidade" />
        </label>
        <span v-if="erros.quantidade || erros.embalagens" class="campo-erro">{{ erros.quantidade || erros.embalagens }}</span>
        <div class="duas-aj">
          <label class="campo">
            <span class="campo-rotulo">{{ entrada.porEmbalagem ? `Preço de cada ${entrada.ing.embalagemNome?.toLowerCase()}` : `Preço do ${UNIDADE_TELA[entrada.ing.unidade]}` }} <i>(opcional)</i></span>
            <input v-model="entrada.custo" v-dinheiro class="entrada" />
          </label>
          <label class="campo">
            <span class="campo-rotulo">Validade <i>(opcional)</i></span>
            <input v-model="entrada.validade" type="date" class="entrada" :aria-invalid="!!erros.validade" />
            <span v-if="erros.validade" class="campo-erro">{{ erros.validade }}</span>
          </label>
        </div>
        <p class="explica">Entram {{ qtd(entraTotal, entrada.ing.unidade) }}<template v-if="lerNumero(entrada.custo)"> · total {{ moeda((lerNumero(entrada.custo) ?? 0) * (entrada.porEmbalagem ? entrada.embalagens : (entraTotal / fatorTela(entrada.ing.unidade)))) }}</template>. O custo médio do ingrediente é recalculado.</p>
        <button type="submit" hidden></button>
      </form>
      <template #rodape>
        <button type="button" class="bt acao" @click="entrada = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvarEntrada">Dar entrada</button>
      </template>
    </ModalBase>

    <!-- como compra -->
    <ModalBase v-if="compra" titulo="Como compra" :subtitulo="compra.ing.nome" largura="460px" @fechar="compra = null">
      <form class="form-aj" @submit.prevent="salvarCompra">
        <div class="duas-aj">
          <label class="campo">
            <span class="campo-rotulo">Embalagem</span>
            <input v-model="compra.nome" class="entrada" maxlength="30" placeholder="Ex.: Saco, Garrafa, Caixa" />
          </label>
          <label class="campo">
            <span class="campo-rotulo">Vem quanto ({{ UNIDADE_TELA[compra.ing.unidade] }})</span>
            <input v-model="compra.qtd" class="entrada" inputmode="decimal" placeholder="Ex.: 5" :aria-invalid="!!erros.embalagemQtd" />
          </label>
        </div>
        <span v-if="erros.embalagemQtd" class="campo-erro">{{ erros.embalagemQtd }}</span>
        <div class="duas-aj">
          <label class="campo">
            <span class="campo-rotulo">Fator de correção <i>(opcional)</i></span>
            <input v-model="compra.fator" class="entrada" inputmode="decimal" placeholder="Ex.: 1,18" :aria-invalid="!!erros.fatorCorrecao" />
            <span v-if="erros.fatorCorrecao" class="campo-erro">{{ erros.fatorCorrecao }}</span>
          </label>
          <label class="campo">
            <span class="campo-rotulo">Validade (dias) <i>(opcional)</i></span>
            <input v-model="compra.validade" class="entrada" inputmode="numeric" placeholder="Ex.: 10" />
          </label>
        </div>
        <p class="explica">O fator entra sozinho quando você põe o ingrediente numa ficha (dá para mudar em cada uma). A validade sugere a data na entrada.</p>
        <button type="submit" hidden></button>
      </form>
      <template #rodape>
        <button type="button" class="bt acao" @click="compra = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvarCompra">Salvar</button>
      </template>
    </ModalBase>
  </section>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="../chopp/dialogos.css"></style>
<style scoped>
.ingredientes {
  display: grid;
  gap: 14px;
}
.ingredientes > .seg {
  justify-self: start;
}
.seg .n {
  margin-left: 4px;
  padding: 1px 7px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--cor-alerta) 22%, transparent);
  color: var(--cor-alerta);
  font-size: 12px;
}
.lista {
  margin: 0;
  padding: 4px;
  list-style: none;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-painel);
}
.item {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) 150px minmax(0, 1.4fr) auto;
  align-items: center;
  gap: 14px;
  padding: 10px 12px;
}
.item + .item {
  border-top: 1px solid var(--cor-linha);
}
.quem {
  display: grid;
  gap: 2px;
  min-width: 0;
}
.quem strong {
  font-size: 14.5px;
}
.quem small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.tag {
  margin-left: 6px;
  padding: 1px 7px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 11px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.saldo {
  display: grid;
  text-align: right;
}
.saldo b {
  font-size: 15px;
}
.saldo small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.saldo .aviso,
.saldo.baixo b {
  color: var(--cor-alerta);
}
.lotes {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.lote {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 26px;
  padding: 0 4px 0 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  font-size: 12px;
  font-weight: 600;
  white-space: nowrap;
}
.lote.ok {
  padding-right: 10px;
  color: var(--cor-texto-apagado);
}
.lote.alerta {
  color: var(--cor-alerta);
  background: color-mix(in srgb, var(--cor-alerta) 14%, transparent);
}
.lote.perigo {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
}
.descartar {
  height: 20px;
  padding: 0 8px;
  border: 0;
  border-radius: 999px;
  background: var(--cor-painel);
  color: inherit;
  font-family: inherit;
  font-size: 11px;
  font-weight: 700;
  cursor: pointer;
}
.acoes {
  display: flex;
  justify-content: flex-end;
  align-items: center;
  gap: 4px;
  min-width: 122px;
}
@media (max-width: 1000px) {
  .item {
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas: 'quem saldo' 'lotes acoes';
    gap: 8px 12px;
  }
  .quem {
    grid-area: quem;
  }
  .saldo {
    grid-area: saldo;
  }
  .lotes {
    grid-area: lotes;
  }
  .acoes {
    grid-area: acoes;
  }
}
</style>
