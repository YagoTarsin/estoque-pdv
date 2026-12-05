<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ImagemDrop from '@/components/comum/ImagemDrop.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { enviarImagem, type Categoria } from '@/services/estoque/estoque'
import {
  fatorTela, paraTela, pct, qtd, receitasApi, UNIDADE_TELA, type Adicional, type Grupo, type Ingrediente, type Receita, type ReceitaForm, type UnidadeBase,
} from '@/services/estoque/receitas'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'

/**
 * Ficha de drink, porção ou pré-preparo, em kg e L: cada ingrediente com a quantidade que vai no prato/copo (líquida)
 * e o fator de correção (casca, aparas); a tela mostra o que sai do estoque, o custo, a margem e quantas dá para fazer.
 */
const props = defineProps<{ receita?: Receita | null; grupo: Grupo; ingredientes: Ingrediente[]; categorias: Categoria[]; adicionais: Adicional[] }>()
const emit = defineEmits<{ fechar: []; salvo: []; adicionais: [] }>()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()

interface Linha { insumoId: string; quantidade: string; fator: string }
const r = props.receita ?? null
const grupo = ref<Grupo>(r?.grupo ?? props.grupo)
const preparo = computed(() => grupo.value === 'PREPARO')
const nome = ref(r?.nome ?? '')
const fotoKey = ref<string | null>(r?.fotoKey ?? null)
const arquivo = ref<File | null>(null)
const categoriaPadrao = () => props.categorias.find((c) => c.nome.toLowerCase() === (grupo.value === 'PORCAO' ? 'porções' : 'drinks'))?.id ?? null
const categoriaId = ref<string | null>(r?.categoriaId ?? categoriaPadrao())
const preco = ref(r ? paraCampo(r.precoVenda) : '')
const unidade = ref<UnidadeBase>(r?.unidade && r.tipo === 'PREPARO' ? r.unidade : 'ML')
const rendimento = ref(r?.rendimento != null ? paraTela(r.rendimento, r.unidade) : '')
const validade = ref(r?.validadeDias != null ? String(r.validadeDias) : '')
const minimo = ref(r?.estoqueMinimo ? paraTela(r.estoqueMinimo, r.unidade) : '')
const linhas = ref<Linha[]>(r ? r.itens.map((i) => ({ insumoId: i.insumoId, quantidade: paraTela(i.quantidade, i.unidade), fator: i.fator > 1 ? String(i.fator).replace('.', ',') : '' })) : [{ insumoId: '', quantidade: '', fator: '' }])
const marcados = ref<Set<string>>(new Set(r?.adicionais.map((a) => a.id) ?? []))
const erros = ref<Record<string, string>>({})
const salvando = ref(false)

const porId = computed(() => new Map(props.ingredientes.map((i) => [i.id, i])))
const opcoes = computed(() => props.ingredientes.filter((i) => i.id !== r?.id))

/** Conta de cada linha: líquido e bruto na unidade do ingrediente, custo e quantas dá. */
function conta(l: Linha) {
  const ing = porId.value.get(l.insumoId)
  const q = lerNumero(l.quantidade)
  if (!ing || q === null || q <= 0) return null
  const liquida = q * fatorTela(ing.unidade)
  const fator = lerNumero(l.fator) ?? 1
  const bruta = liquida * Math.max(1, fator)
  return { ing, liquida, bruta, custo: bruta * ing.custoUnitario, daPara: bruta > 0 ? Math.max(0, Math.floor(ing.saldo / bruta)) : null }
}
const total = computed(() => {
  const contas = linhas.value.map(conta).filter((c) => c !== null)
  const custo = contas.reduce((s, c) => s + c!.custo, 0)
  const daPara = contas.length ? Math.min(...contas.map((c) => c!.daPara ?? Infinity)) : null
  const p = lerNumero(preco.value) ?? 0
  const rend = (lerNumero(rendimento.value) ?? 0) * fatorTela(unidade.value)
  return { custo, daPara, margem: p > 0 ? ((p - custo) / p) * 100 : null, porUnidade: rend > 0 ? custo / rend : null }
})
const adicionaisDisponiveis = computed(() => props.adicionais)

function escolherIngrediente(l: Linha) {
  const ing = porId.value.get(l.insumoId)
  if (ing?.fatorCorrecao && !l.fator) l.fator = String(ing.fatorCorrecao).replace('.', ',')
}
function alternarAdicional(id: string) {
  const n = new Set(marcados.value)
  if (n.has(id)) n.delete(id)
  else n.add(id)
  marcados.value = n
}

async function salvar() {
  erros.value = {}
  if (!nome.value.trim()) erros.value.nome = 'Informe o nome.'
  if (!preparo.value && lerNumero(preco.value) === null) erros.value.precoVenda = 'Informe o preço de venda.'
  if (preparo.value && !(lerNumero(rendimento.value) ?? 0)) erros.value.rendimento = 'Informe quanto uma receita rende.'
  const usadas = linhas.value.filter((l) => l.insumoId || l.quantidade.trim())
  if (!usadas.length) erros.value.itens = 'Coloque pelo menos um ingrediente.'
  else if (usadas.some((l) => !conta(l))) erros.value.itens = 'Escolha o ingrediente e a quantidade de cada linha.'
  if (Object.keys(erros.value).length) return
  salvando.value = true
  try {
    const foto = arquivo.value ? await enviarImagem(arquivo.value) : fotoKey.value
    const f: ReceitaForm = {
      grupo: grupo.value, nome: nome.value.trim(), categoriaId: preparo.value ? null : categoriaId.value, precoVenda: preparo.value ? null : lerNumero(preco.value),
      fotoKey: foto, unidade: preparo.value ? unidade.value : null,
      rendimento: preparo.value ? (lerNumero(rendimento.value) ?? 0) * fatorTela(unidade.value) : null,
      validadeDias: preparo.value && validade.value.trim() ? Number(validade.value) : null,
      estoqueMinimo: preparo.value ? (lerNumero(minimo.value) ?? 0) * fatorTela(unidade.value) : null,
      itens: usadas.map((l) => {
        const c = conta(l)!
        const fator = lerNumero(l.fator)
        return { insumoId: l.insumoId, quantidade: Math.round(c.liquida * 1000) / 1000, fator: fator && fator > 1 ? fator : null }
      }),
      adicionais: preparo.value ? [] : [...marcados.value],
      version: r?.version,
    }
    await receitasApi.salvar(f, r?.id)
    aviso.sucesso(r ? 'Receita salva' : 'Receita cadastrada')
    emit('salvo')
    emit('fechar')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function excluir() {
  if (!r || !(await dialogo.confirmar('Excluir', `Excluir "${r.nome}"?`))) return
  try {
    await receitasApi.excluir(r.id)
    aviso.sucesso('Excluído')
    emit('salvo')
    emit('fechar')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
const TITULO: Record<Grupo, string> = { DRINK: 'drink', PORCAO: 'porção', PREPARO: 'pré-preparo' }
</script>

<template>
  <ModalBase :titulo="r ? `Editar ${TITULO[grupo]}` : `${grupo === 'PORCAO' ? 'Nova' : 'Novo'} ${TITULO[grupo]}`" largura="860px" @fechar="emit('fechar')">
    <form class="receita numeros" @submit.prevent="salvar">
      <div class="lado">
        <ImagemDrop v-if="!preparo" :chave="fotoKey" altura="150px" @escolhido="(f) => (arquivo = f)" />
        <div v-if="!r" class="seg largo" role="radiogroup" aria-label="Tipo">
          <button type="button" :class="{ ativa: grupo === 'DRINK' }" @click="grupo = 'DRINK'; categoriaId = categoriaPadrao()">Drink</button>
          <button type="button" :class="{ ativa: grupo === 'PORCAO' }" @click="grupo = 'PORCAO'; categoriaId = categoriaPadrao()">Porção</button>
          <button type="button" :class="{ ativa: grupo === 'PREPARO' }" @click="grupo = 'PREPARO'">Pré-preparo</button>
        </div>
        <label class="campo">
          <span class="campo-rotulo">Nome</span>
          <input v-model="nome" class="entrada grande" maxlength="80" autocomplete="off" :placeholder="preparo ? 'Ex.: Molho da casa' : grupo === 'PORCAO' ? 'Ex.: Batata frita' : 'Ex.: Caipirinha'" :aria-invalid="!!erros.nome" />
          <span v-if="erros.nome" class="campo-erro">{{ erros.nome }}</span>
        </label>
        <template v-if="!preparo">
          <label class="campo">
            <span class="campo-rotulo">Preço de venda</span>
            <input v-model="preco" v-dinheiro class="entrada grande" :aria-invalid="!!erros.precoVenda" />
            <span v-if="erros.precoVenda" class="campo-erro">{{ erros.precoVenda }}</span>
          </label>
          <label class="campo">
            <span class="campo-rotulo">Categoria no caixa</span>
            <select v-model="categoriaId" class="entrada">
              <option v-for="c in categorias.filter((x) => !x.ocultarPdv)" :key="c.id" :value="c.id">{{ c.nome }}</option>
            </select>
          </label>
        </template>
        <template v-else>
          <div class="campo">
            <span class="campo-rotulo">Medido em</span>
            <div class="seg largo">
              <button type="button" :class="{ ativa: unidade === 'G' }" @click="unidade = 'G'">kg</button>
              <button type="button" :class="{ ativa: unidade === 'ML' }" @click="unidade = 'ML'">L</button>
              <button type="button" :class="{ ativa: unidade === 'UN' }" @click="unidade = 'UN'">un</button>
            </div>
          </div>
          <div class="duas-aj">
            <label class="campo">
              <span class="campo-rotulo">Uma receita rende ({{ UNIDADE_TELA[unidade] }})</span>
              <input v-model="rendimento" class="entrada" inputmode="decimal" placeholder="Ex.: 1" :aria-invalid="!!erros.rendimento" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Dura (dias)</span>
              <input v-model="validade" class="entrada" inputmode="numeric" placeholder="Ex.: 3" />
            </label>
          </div>
          <span v-if="erros.rendimento" class="campo-erro">{{ erros.rendimento }}</span>
          <label class="campo">
            <span class="campo-rotulo">Avisar com menos de ({{ UNIDADE_TELA[unidade] }}) <i>(opcional)</i></span>
            <input v-model="minimo" class="entrada" inputmode="decimal" />
          </label>
        </template>

        <div class="resumo">
          <div><small>{{ preparo ? 'Custo da receita' : 'Custo' }}</small><b>{{ moeda(total.custo) }}</b></div>
          <div v-if="!preparo"><small>Margem</small><b :class="{ baixa: (total.margem ?? 100) < 60 }">{{ pct(total.margem) }}</b></div>
          <div v-else><small>Por {{ UNIDADE_TELA[unidade] }}</small><b>{{ total.porUnidade === null ? '—' : moeda(total.porUnidade * fatorTela(unidade)) }}</b></div>
          <div><small>{{ preparo ? 'Receitas possíveis' : 'Dá para fazer' }}</small><b>{{ total.daPara === null || !Number.isFinite(total.daPara) ? '—' : total.daPara }}</b></div>
        </div>
      </div>

      <div class="form-aj">
        <section class="bloco">
          <h3>{{ preparo ? 'Ingredientes de uma receita' : 'O que vai em cada um' }}</h3>
          <p class="explica">Quantidade que vai {{ grupo === 'DRINK' ? 'no copo' : preparo ? 'na receita' : 'no prato' }}, já limpa. O fator de correção é quanto sai a mais do estoque (casca, aparas, osso): batata 1,18 = para 1 kg limpo saem 1,18 kg.</p>
          <ul class="linhas">
            <li class="cab-linhas" aria-hidden="true"><span>Ingrediente</span><span>Quantidade</span><span>Fator</span><span>Sai do estoque</span><span /></li>
            <li v-for="(l, n) in linhas" :key="n">
              <select v-model="l.insumoId" class="entrada" :aria-label="`Ingrediente ${n + 1}`" @change="escolherIngrediente(l)">
                <option value="" disabled>Escolha</option>
                <option v-for="i in opcoes" :key="i.id" :value="i.id">{{ i.nome }}{{ i.tipo === 'PREPARO' ? ' (pré-preparo)' : '' }}</option>
              </select>
              <label class="com-unidade">
                <input v-model="l.quantidade" class="entrada" inputmode="decimal" :aria-label="`Quantidade ${n + 1}`" placeholder="0" />
                <span>{{ porId.get(l.insumoId) ? UNIDADE_TELA[porId.get(l.insumoId)!.unidade] : '' }}</span>
              </label>
              <input v-model="l.fator" class="entrada fator" inputmode="decimal" placeholder="1" :aria-label="`Fator de correção ${n + 1}`" />
              <span class="saida">
                <template v-if="conta(l)">
                  <b>{{ qtd(conta(l)!.bruta, conta(l)!.ing.unidade) }}</b>
                  <small>{{ moeda(conta(l)!.custo) }} · {{ conta(l)!.daPara === 0 ? 'em falta' : `dá ${conta(l)!.daPara}` }}</small>
                </template>
              </span>
              <button type="button" class="icone-aj perigo" :aria-label="`Tirar o ingrediente ${n + 1}`" @click="linhas.splice(n, 1)">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
              </button>
            </li>
          </ul>
          <button type="button" class="chip-add" @click="linhas.push({ insumoId: '', quantidade: '', fator: '' })">+ Ingrediente</button>
          <span v-if="erros.itens" class="campo-erro">{{ erros.itens }}</span>
        </section>

        <section v-if="!preparo" class="bloco">
          <h3>Adicionais</h3>
          <div v-if="adicionaisDisponiveis.length" class="adicionais">
            <button v-for="a in adicionaisDisponiveis" :key="a.id" type="button" class="ad" :class="{ ativa: marcados.has(a.id) }" :aria-pressed="marcados.has(a.id)" @click="alternarAdicional(a.id)">
              {{ a.nome }} <small>{{ a.precoVenda > 0 ? `+ ${moeda(a.precoVenda)}` : 'grátis' }}</small>
            </button>
          </div>
          <p v-else class="explica">Nenhum adicional cadastrado.</p>
          <button type="button" class="link" @click="emit('adicionais')">Cadastrar e editar adicionais</button>
        </section>
        <button v-if="r" type="button" class="link-perigo" @click="excluir">Excluir</button>
      </div>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">{{ r ? 'Salvar' : 'Cadastrar' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="../chopp/dialogos.css"></style>
<style scoped>
.receita {
  display: grid;
  grid-template-columns: 250px minmax(0, 1fr);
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
.seg.largo button {
  padding: 0 8px;
}
.resumo {
  display: grid;
  gap: 1px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  overflow: hidden;
  background: var(--cor-linha);
}
.resumo div {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  padding: 10px 12px;
  background: var(--cor-carrinho);
}
.resumo small {
  font-size: 12.5px;
  color: var(--cor-texto-apagado);
}
.resumo b {
  font-size: 16px;
}
.resumo b.baixa {
  color: var(--cor-alerta);
}
.linhas {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 6px;
}
.linhas li {
  display: grid;
  grid-template-columns: minmax(0, 1.5fr) 112px 70px minmax(0, 1fr) 34px;
  align-items: center;
  gap: 8px;
}
.cab-linhas {
  font-size: 11.5px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.com-unidade {
  position: relative;
  display: block;
}
.com-unidade .entrada {
  padding-right: 30px;
}
.com-unidade span {
  position: absolute;
  right: 10px;
  top: 50%;
  transform: translateY(-50%);
  font-size: 13px;
  color: var(--cor-texto-apagado);
  pointer-events: none;
}
.fator {
  text-align: center;
}
.saida {
  display: grid;
  gap: 1px;
  min-width: 0;
}
.saida b {
  font-size: 13.5px;
}
.saida small {
  font-size: 11.5px;
  color: var(--cor-texto-apagado);
  white-space: nowrap;
}
.chip-add {
  justify-self: start;
  height: 32px;
  padding: 0 14px;
  border: 1px dashed var(--cor-linha);
  border-radius: 999px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.adicionais {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.ad {
  height: 34px;
  padding: 0 12px;
  border: 1px solid var(--cor-linha);
  border-radius: 999px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.ad small {
  font-weight: 400;
  opacity: 0.75;
}
.ad.ativa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.link {
  justify-self: start;
  padding: 0;
  border: 0;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  text-decoration: underline;
  cursor: pointer;
}
@media (max-width: 700px) {
  .receita {
    grid-template-columns: minmax(0, 1fr);
  }
  .cab-linhas {
    display: none !important;
  }
  .linhas li {
    grid-template-columns: minmax(0, 1fr) 96px 34px;
    padding-bottom: 8px;
    border-bottom: 1px solid var(--cor-linha);
  }
  .linhas li select {
    grid-column: 1 / 3;
  }
  .linhas li .icone-aj {
    grid-column: 3;
    grid-row: 1;
  }
  .linhas li .com-unidade {
    grid-column: 1;
  }
  .linhas li .fator {
    grid-column: 2;
  }
  .linhas li .saida {
    grid-column: 1 / 4;
  }
}
</style>
