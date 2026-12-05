<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ImagemDrop from '@/components/comum/ImagemDrop.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { comprimirImagem, estoqueApi, NOMES_CENTRO, NOMES_TIPO, NOMES_UNIDADE, type Categoria, type CentroCusto, type Produto, type ProdutoForm, type TipoProduto, type Unidade } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'

/**
 * Cadastrar / editar produto — visual novo.
 * Foto à esquerda (clique, arraste ou Ctrl+V); à direita: tipo (só ao cadastrar), dados, preço e custo com a margem
 * calculada na hora, e estoque (ou a ficha técnica, para produtos feitos com insumos).
 */
const props = defineProps<{ produtoId?: string; categorias: Categoria[] }>()
const emit = defineEmits<{ fechar: []; salvo: [] }>()
const aviso = useAvisoStore()

const TIPOS: { id: TipoProduto; nome: string; descricao: string }[] = [
  { id: 'PRODUTO', nome: 'Produto', descricao: 'Vendido como chega: cerveja, refrigerante' },
  { id: 'COMPOSTO', nome: 'Com ficha técnica', descricao: 'Feito com insumos: drinks, porções' },
  { id: 'INSUMO', nome: 'Insumo', descricao: 'Usado nas fichas, não vai para o caixa' },
]
const UNIDADES: { id: Unidade; nome: string }[] = [
  { id: 'UN', nome: 'Unidade' },
  { id: 'ML', nome: 'Mililitro' },
  { id: 'G', nome: 'Grama' },
]

const f = ref({
  tipo: 'PRODUTO' as TipoProduto, nome: '', categoriaId: null as string | null, unidade: 'UN' as Unidade,
  precoVenda: '', precoCusto: '', quantidadeInicial: '', estoqueMinimo: '0', centroCusto: 'BAR' as CentroCusto,
  fornecedor: '', fotoKey: null as string | null, version: undefined as number | undefined,
})
const ficha = ref<{ insumoId: string; quantidade: string }[]>([])
const insumos = ref<Produto[]>([])
const erros = ref<Record<string, string>>({})
const salvando = ref(false)
const enviandoFoto = ref(false)
const carregou = ref(!props.produtoId)
const editando = computed(() => !!props.produtoId)
const un = computed(() => NOMES_UNIDADE[f.value.unidade])

const insumoDe = (id: string) => insumos.value.find((i) => i.id === id)
const custoLinha = (l: { insumoId: string; quantidade: string }) => (insumoDe(l.insumoId)?.custoUnitario ?? 0) * (lerNumero(l.quantidade) ?? 0)
const custoFicha = computed(() => ficha.value.reduce((s, l) => s + custoLinha(l), 0))

/** Margem sobre o preço de venda, calculada enquanto digita. */
const venda = computed(() => lerNumero(f.value.precoVenda) ?? 0)
const custo = computed(() => (f.value.tipo === 'COMPOSTO' ? custoFicha.value : lerNumero(f.value.precoCusto) ?? 0))
const margem = computed(() => (venda.value > 0 ? Math.round(((venda.value - custo.value) / venda.value) * 100) : null))
const nivelMargem = computed(() => (margem.value === null ? '' : margem.value < 20 ? 'baixa' : margem.value < 45 ? 'media' : 'boa'))

const subtitulo = computed(() => {
  if (!editando.value) return 'Preencha os dados do produto'
  const cat = props.categorias.find((c) => c.id === f.value.categoriaId)?.nome
  return `${NOMES_TIPO[f.value.tipo]}${cat ? ` · ${cat}` : ''}`
})

onMounted(async () => {
  insumos.value = await estoqueApi.produtos({ tipos: ['INSUMO', 'PRODUTO', 'CHOPP'] }).catch(() => [])
  if (!props.produtoId) return
  try {
    const d = await estoqueApi.produto(props.produtoId)
    const p = d.produto
    f.value = {
      tipo: p.tipo, nome: p.nome, categoriaId: p.categoriaId, unidade: p.unidade, precoVenda: paraCampo(p.precoVenda), precoCusto: paraCampo(p.custoUnitario, 4),
      quantidadeInicial: '', estoqueMinimo: String(p.estoqueMinimo).replace('.', ','), centroCusto: p.centroCusto, fornecedor: p.fornecedor ?? '', fotoKey: p.fotoKey, version: p.version,
    }
    ficha.value = d.ficha.map((i) => ({ insumoId: i.insumoId, quantidade: String(i.quantidade).replace('.', ',') }))
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    carregou.value = true
  }
})

async function enviarFoto(arquivo: File) {
  enviandoFoto.value = true
  try {
    f.value.fotoKey = await estoqueApi.enviarFoto(await comprimirImagem(arquivo))
  } catch (err) {
    aviso.erro(mensagemDeErro(err))
  } finally {
    enviandoFoto.value = false
  }
}

function escolherTipo(t: TipoProduto) {
  f.value.tipo = t
  if (t === 'COMPOSTO') {
    f.value.unidade = 'UN'
    if (!ficha.value.length) ficha.value.push({ insumoId: '', quantidade: '1' })
  }
}

async function salvar() {
  salvando.value = true
  erros.value = {}
  const v = f.value
  const corpo: ProdutoForm = {
    tipo: v.tipo, nome: v.nome, categoriaId: v.categoriaId, unidade: v.tipo === 'COMPOSTO' ? 'UN' : v.unidade,
    precoVenda: v.tipo === 'INSUMO' ? 0 : lerNumero(v.precoVenda), precoCusto: v.tipo === 'COMPOSTO' ? 0 : lerNumero(v.precoCusto),
    quantidadeInicial: editando.value ? undefined : lerNumero(v.quantidadeInicial), estoqueMinimo: lerNumero(v.estoqueMinimo),
    centroCusto: v.centroCusto, fornecedor: v.fornecedor || null, fotoKey: v.fotoKey, version: v.version,
    ficha: v.tipo === 'COMPOSTO' ? ficha.value.filter((l) => l.insumoId).map((l) => ({ insumoId: l.insumoId, quantidade: lerNumero(l.quantidade) ?? 0 })) : undefined,
  }
  try {
    await estoqueApi.salvarProduto(corpo, props.produtoId)
    aviso.sucesso(editando.value ? 'Produto atualizado' : 'Produto cadastrado')
    emit('salvo')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase :titulo="editando ? 'Editar produto' : 'Novo produto'" :subtitulo="subtitulo" largura="900px" @fechar="emit('fechar')">
    <form class="produto-form numeros" @submit.prevent="salvar">
      <!-- foto -->
      <aside class="coluna-foto">
        <ImagemDrop :chave="f.fotoKey" :carregando="enviandoFoto" removivel altura="230px" @escolhido="enviarFoto" @remover="f.fotoKey = null" />
        <div v-if="f.tipo !== 'INSUMO'" class="previa" :class="nivelMargem">
          <span class="previa-nome">{{ f.nome || 'Nome do produto' }}</span>
          <span class="previa-preco">{{ moeda(venda) }}</span>
          <span v-if="margem !== null" class="previa-margem">Margem {{ margem }}% · lucro {{ moeda(venda - custo) }}</span>
          <span v-else class="previa-margem">Informe o preço de venda</span>
        </div>
      </aside>

      <div class="coluna-campos">
        <!-- tipo (só ao cadastrar: depois não muda) -->
        <section v-if="!editando" class="bloco">
          <p class="rotulo">Tipo</p>
          <div class="tipos" role="radiogroup" aria-label="Tipo do produto">
            <button v-for="t in TIPOS" :key="t.id" type="button" role="radio" class="tipo" :class="{ ativa: f.tipo === t.id }" :aria-checked="f.tipo === t.id" @click="escolherTipo(t.id)">
              <strong>{{ t.nome }}</strong>
              <small>{{ t.descricao }}</small>
            </button>
          </div>
        </section>

        <!-- dados -->
        <section class="bloco">
          <label class="campo">
            <span class="campo-rotulo">Nome</span>
            <input v-model="f.nome" class="entrada grande" maxlength="80" placeholder="Ex.: Heineken Long Neck" :aria-invalid="!!erros.nome" />
            <span class="campo-erro">{{ erros.nome }}</span>
          </label>
          <div class="duas">
            <label class="campo">
              <span class="campo-rotulo">Categoria</span>
              <select v-model="f.categoriaId" class="entrada">
                <option :value="null">Sem categoria</option>
                <option v-for="c in categorias" :key="c.id" :value="c.id">{{ c.nome }}</option>
              </select>
              <span class="campo-erro">{{ erros.categoriaId }}</span>
            </label>
            <label class="campo">
              <span class="campo-rotulo">Centro de custo</span>
              <select v-model="f.centroCusto" class="entrada">
                <option v-for="(n, c) in NOMES_CENTRO" :key="c" :value="c">{{ n }}</option>
              </select>
            </label>
          </div>
        </section>

        <!-- preço e custo -->
        <section class="bloco">
          <p class="rotulo">Preço e custo</p>
          <div class="duas">
            <label v-if="f.tipo !== 'INSUMO'" class="campo">
              <span class="campo-rotulo">Preço de venda</span>
              <input v-model="f.precoVenda" v-dinheiro class="entrada" :aria-invalid="!!erros.precoVenda" />
              <span class="campo-erro">{{ erros.precoVenda }}</span>
            </label>
            <label v-if="f.tipo !== 'COMPOSTO'" class="campo">
              <span class="campo-rotulo">Custo por {{ un }}</span>
              <input v-model="f.precoCusto" v-dinheiro="f.unidade === 'UN' ? 2 : 4" class="entrada" :disabled="editando" :aria-invalid="!!erros.precoCusto" />
              <span v-if="editando" class="ajuda">Muda pelas entradas (custo médio)</span>
              <span class="campo-erro">{{ erros.precoCusto }}</span>
            </label>
            <div v-else class="campo">
              <span class="campo-rotulo">Custo pela ficha</span>
              <span class="valor-fixo">{{ moeda(custoFicha) }}</span>
            </div>
          </div>
        </section>

        <!-- estoque -->
        <section v-if="f.tipo !== 'COMPOSTO'" class="bloco">
          <p class="rotulo">Estoque</p>
          <div class="segmento" role="radiogroup" aria-label="Unidade de estoque">
            <button v-for="u in UNIDADES" :key="u.id" type="button" role="radio" :class="{ ativa: f.unidade === u.id }" :aria-checked="f.unidade === u.id" :disabled="editando" @click="f.unidade = u.id">{{ u.nome }}</button>
          </div>
          <div class="tres">
            <label v-if="!editando" class="campo">
              <span class="campo-rotulo">Quantidade inicial</span>
              <span class="com-sufixo"><input v-model="f.quantidadeInicial" class="entrada" inputmode="decimal" placeholder="0" /><i>{{ un }}</i></span>
            </label>
            <label class="campo">
              <span class="campo-rotulo">Estoque mínimo</span>
              <span class="com-sufixo"><input v-model="f.estoqueMinimo" class="entrada" inputmode="decimal" /><i>{{ un }}</i></span>
              <span class="campo-erro">{{ erros.estoqueMinimo }}</span>
            </label>
            <label class="campo">
              <span class="campo-rotulo">Fornecedor <em>(opcional)</em></span>
              <input v-model="f.fornecedor" class="entrada" maxlength="80" />
            </label>
          </div>
        </section>

        <!-- ficha técnica -->
        <section v-else class="bloco">
          <div class="cab-ficha">
            <p class="rotulo">Ficha técnica</p>
            <span>o que sai do estoque a cada venda</span>
          </div>
          <div v-for="(l, i) in ficha" :key="i" class="linha-ficha">
            <select v-model="l.insumoId" class="entrada" :aria-label="`Insumo ${i + 1}`">
              <option value="">Escolha o insumo</option>
              <option v-for="ins in insumos" :key="ins.id" :value="ins.id">{{ ins.nome }}</option>
            </select>
            <span class="com-sufixo"><input v-model="l.quantidade" class="entrada" inputmode="decimal" :aria-label="`Quantidade do insumo ${i + 1}`" /><i>{{ l.insumoId ? NOMES_UNIDADE[insumoDe(l.insumoId)?.unidade ?? 'UN'] : '' }}</i></span>
            <span class="custo-linha">{{ moeda(custoLinha(l)) }}</span>
            <button type="button" class="remover" :aria-label="`Remover insumo ${i + 1}`" @click="ficha.splice(i, 1)">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13" /></svg>
            </button>
          </div>
          <span class="campo-erro">{{ erros.ficha }}</span>
          <div class="rodape-ficha">
            <button type="button" class="bt bt-pequeno" @click="ficha.push({ insumoId: '', quantidade: '1' })">+ Adicionar insumo</button>
            <span>Custo total <b>{{ moeda(custoFicha) }}</b></span>
          </div>
        </section>
      </div>
      <button type="submit" hidden></button>
    </form>

    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando || enviandoFoto || !carregou" @click="salvar">{{ editando ? 'Salvar' : 'Cadastrar produto' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.produto-form {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  gap: 24px;
}
.coluna-foto {
  display: grid;
  gap: 12px;
  align-content: start;
}
.previa {
  display: grid;
  gap: 2px;
  padding: 14px 16px;
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.previa-nome {
  font-size: 14px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.previa-preco {
  font-size: 24px;
  font-weight: 700;
  letter-spacing: -0.02em;
  color: var(--cor-preco);
}
.previa-margem {
  font-size: 12px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.previa.boa .previa-margem {
  color: var(--cor-sucesso);
}
.previa.media .previa-margem {
  color: var(--cor-aviso, #e0a03a);
}
.previa.baixa .previa-margem {
  color: var(--cor-perigo);
}
.coluna-campos {
  display: grid;
  gap: 18px;
  min-width: 0;
}
.bloco {
  display: grid;
  gap: 10px;
}
.bloco + .bloco {
  padding-top: 18px;
  border-top: 1px solid var(--cor-linha);
}
.rotulo {
  margin: 0;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.tipos {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.tipo {
  display: grid;
  gap: 4px;
  padding: 12px 14px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.tipo strong {
  font-size: 14px;
}
.tipo small {
  font-size: 12px;
  line-height: 1.35;
  opacity: 0.7;
}
.tipo.ativa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.campo {
  display: grid;
  align-content: start;
  gap: 6px;
  min-width: 0;
}
.campo-rotulo em {
  font-style: normal;
  font-weight: 400;
  text-transform: none;
}
.entrada.grande {
  height: 46px;
  font-size: 16px;
  font-weight: 600;
}
.duas {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
.tres {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}
.ajuda {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.valor-fixo {
  display: flex;
  align-items: center;
  height: 40px;
  font-size: 18px;
  font-weight: 700;
}
.segmento {
  display: flex;
  gap: 2px;
  padding: 3px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-m);
  background: var(--cor-painel);
  justify-self: start;
}
.segmento button {
  height: 32px;
  padding: 0 14px;
  border: 0;
  border-radius: 9px;
  background: none;
  color: var(--cor-texto-apagado);
  font-family: inherit;
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
}
.segmento button.ativa {
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
.segmento button:disabled {
  cursor: not-allowed;
}
.segmento button:disabled:not(.ativa) {
  opacity: 0.4;
}
.com-sufixo {
  position: relative;
  display: block;
}
.com-sufixo .entrada {
  width: 100%;
  padding-right: 40px;
}
.com-sufixo i {
  position: absolute;
  right: 12px;
  top: 50%;
  transform: translateY(-50%);
  font-style: normal;
  font-size: 13px;
  color: var(--cor-texto-apagado);
  pointer-events: none;
}
.cab-ficha {
  display: flex;
  align-items: baseline;
  gap: 8px;
}
.cab-ficha span {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.linha-ficha {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 130px 84px 36px;
  gap: 8px;
  align-items: center;
}
.custo-linha {
  text-align: right;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.remover {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 10px;
  background: none;
  color: var(--cor-texto-apagado);
  cursor: pointer;
}
.remover:hover {
  background: var(--cor-painel-2);
  color: var(--cor-perigo);
}
.rodape-ficha {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 14px;
  color: var(--cor-texto-apagado);
}
.rodape-ficha b {
  color: var(--cor-texto);
}
.acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}

@media (max-width: 700px) {
  .produto-form {
    grid-template-columns: minmax(0, 1fr);
    gap: 18px;
  }
  .tipos,
  .tres {
    grid-template-columns: minmax(0, 1fr);
  }
  .tipo {
    grid-template-columns: auto 1fr;
    align-items: baseline;
    column-gap: 10px;
  }
  .linha-ficha {
    grid-template-columns: minmax(0, 1fr) auto 36px;
    grid-template-areas: 'insumo insumo remover' 'qtd custo custo';
    padding: 10px;
    border-radius: 14px;
    background: var(--cor-painel);
  }
  .linha-ficha select {
    grid-area: insumo;
  }
  .linha-ficha .com-sufixo {
    grid-area: qtd;
  }
  .custo-linha {
    grid-area: custo;
  }
  .remover {
    grid-area: remover;
  }
  .acao {
    min-width: 0;
  }
}
</style>
