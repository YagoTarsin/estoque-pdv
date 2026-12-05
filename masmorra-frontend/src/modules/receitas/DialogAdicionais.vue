<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { fatorTela, paraTela, qtd, receitasApi, UNIDADE_TELA, type Adicional, type Ingrediente, type Receita } from '@/services/estoque/receitas'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { lerNumero, moeda, paraCampo } from '@/utils/formatacao'

/** Adicionais (Bacon extra, Dose dupla, Sem gelo): preço, o que tiram do estoque e em quais itens aparecem no caixa. */
const props = defineProps<{ adicionais: Adicional[]; ingredientes: Ingrediente[]; itens: Receita[] }>()
const emit = defineEmits<{ fechar: []; mudou: [] }>()
const aviso = useAvisoStore()
const dialogo = useDialogoStore()

interface Linha { insumoId: string; quantidade: string }
interface Form { id?: string; nome: string; preco: string; linhas: Linha[]; produtos: Set<string>; version?: number }
const form = ref<Form | null>(null)
const erros = ref<Record<string, string>>({})
const salvando = ref(false)
const porId = computed(() => new Map(props.ingredientes.map((i) => [i.id, i])))
const nomeItem = computed(() => new Map(props.itens.map((r) => [r.id, r.nome])))

function abrir(a?: Adicional) {
  erros.value = {}
  form.value = a
    ? { id: a.id, nome: a.nome, preco: paraCampo(a.precoVenda), linhas: a.itens.map((i) => ({ insumoId: i.insumoId, quantidade: paraTela(i.quantidade, i.unidade) })), produtos: new Set(a.produtoIds), version: a.version }
    : { nome: '', preco: '', linhas: [], produtos: new Set() }
}
function alternar(id: string) {
  const f = form.value!
  const n = new Set(f.produtos)
  if (n.has(id)) n.delete(id)
  else n.add(id)
  f.produtos = n
}

async function salvar() {
  const f = form.value!
  erros.value = {}
  if (!f.nome.trim()) erros.value.nome = 'Informe o nome.'
  const linhas = f.linhas.filter((l) => l.insumoId || l.quantidade.trim())
  if (linhas.some((l) => !l.insumoId || !(lerNumero(l.quantidade) ?? 0))) erros.value.itens = 'Escolha o ingrediente e a quantidade.'
  if (Object.keys(erros.value).length) return
  salvando.value = true
  try {
    await receitasApi.salvarAdicional({
      nome: f.nome.trim(), precoVenda: lerNumero(f.preco) ?? 0, produtoIds: [...f.produtos], version: f.version,
      itens: linhas.map((l) => ({ insumoId: l.insumoId, quantidade: (lerNumero(l.quantidade) ?? 0) * fatorTela(porId.value.get(l.insumoId)!.unidade), fator: null })),
    }, f.id)
    aviso.sucesso(f.id ? 'Adicional salvo' : 'Adicional cadastrado')
    form.value = null
    emit('mudou')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function excluir(a: Adicional) {
  if (!(await dialogo.confirmar('Excluir adicional', `Excluir "${a.nome}"? Ele some do caixa.`))) return
  try {
    await receitasApi.excluirAdicional(a.id)
    form.value = null
    emit('mudou')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  }
}
</script>

<template>
  <ModalBase titulo="Adicionais" subtitulo="Opções escolhidas na hora de vender" largura="620px" @fechar="emit('fechar')">
    <div class="gerenciador numeros">
      <div class="barra">
        <span class="contagem">{{ adicionais.length }} {{ adicionais.length === 1 ? 'adicional' : 'adicionais' }}</span>
        <button type="button" class="bt bt-primario novo" @click="abrir()">+ Novo adicional</button>
      </div>
      <ul v-if="adicionais.length" class="lista-aj">
        <li v-for="a in adicionais" :key="a.id" class="linha-aj clicavel" @click="abrir(a)">
          <span class="texto-aj">
            <strong>{{ a.nome }}</strong>
            <small>{{ a.itens.length ? a.itens.map((i) => `${qtd(i.quantidade, i.unidade)} ${i.nome}`).join(', ') : 'não tira nada do estoque' }} · {{ a.produtoIds.length }} {{ a.produtoIds.length === 1 ? 'item' : 'itens' }}</small>
          </span>
          <span class="valor-aj"><b>{{ a.precoVenda > 0 ? `+ ${moeda(a.precoVenda)}` : 'grátis' }}</b><small v-if="a.custo > 0">custo {{ moeda(a.custo) }}</small></span>
        </li>
      </ul>
      <p v-else class="vazio-aj"><strong>Nenhum adicional</strong>Ex.: Bacon extra (+ R$ 9, tira 80 g de bacon), Dose dupla, Sem gelo.</p>
    </div>

    <ModalBase v-if="form" :titulo="form.id ? 'Editar adicional' : 'Novo adicional'" largura="560px" @fechar="form = null">
      <form class="form-aj numeros" @submit.prevent="salvar">
        <div class="duas-aj">
          <label class="campo">
            <span class="campo-rotulo">Nome</span>
            <input v-model="form.nome" class="entrada grande" maxlength="60" placeholder="Ex.: Bacon extra" :aria-invalid="!!erros.nome" />
            <span v-if="erros.nome" class="campo-erro">{{ erros.nome }}</span>
          </label>
          <label class="campo">
            <span class="campo-rotulo">Preço</span>
            <input v-model="form.preco" v-dinheiro class="entrada grande" />
          </label>
        </div>
        <section class="bloco">
          <h3>Tira do estoque</h3>
          <ul class="linhas">
            <li v-for="(l, n) in form.linhas" :key="n">
              <select v-model="l.insumoId" class="entrada" :aria-label="`Ingrediente ${n + 1}`">
                <option value="" disabled>Escolha</option>
                <option v-for="i in ingredientes" :key="i.id" :value="i.id">{{ i.nome }}</option>
              </select>
              <label class="com-unidade">
                <input v-model="l.quantidade" class="entrada" inputmode="decimal" placeholder="0" :aria-label="`Quantidade ${n + 1}`" />
                <span>{{ porId.get(l.insumoId) ? UNIDADE_TELA[porId.get(l.insumoId)!.unidade] : '' }}</span>
              </label>
              <button type="button" class="icone-aj perigo" :aria-label="`Tirar o ingrediente ${n + 1}`" @click="form.linhas.splice(n, 1)">
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" aria-hidden="true"><path d="M6 6l12 12M18 6L6 18" /></svg>
              </button>
            </li>
          </ul>
          <button type="button" class="chip-add" @click="form.linhas.push({ insumoId: '', quantidade: '' })">+ Ingrediente</button>
          <span v-if="erros.itens" class="campo-erro">{{ erros.itens }}</span>
          <p class="explica">Sem ingrediente, só aparece na comanda (ex.: "Sem gelo").</p>
        </section>
        <section class="bloco">
          <h3>Aparece em</h3>
          <div class="itens">
            <button v-for="r in itens" :key="r.id" type="button" class="ad" :class="{ ativa: form.produtos.has(r.id) }" :aria-pressed="form.produtos.has(r.id)" @click="alternar(r.id)">{{ r.nome }}</button>
          </div>
          <small v-if="form.produtos.size" class="explica">{{ [...form.produtos].map((id) => nomeItem.get(id)).filter(Boolean).join(', ') }}</small>
        </section>
        <button v-if="form.id" type="button" class="link-perigo" @click="excluir(adicionais.find((a) => a.id === form!.id)!)">Excluir adicional</button>
        <button type="submit" hidden></button>
      </form>
      <template #rodape>
        <button type="button" class="bt acao" @click="form = null">Cancelar</button>
        <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="salvar">Salvar</button>
      </template>
    </ModalBase>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="../chopp/dialogos.css"></style>
<style scoped>
.linhas {
  margin: 0;
  padding: 0;
  list-style: none;
  display: grid;
  gap: 6px;
}
.linhas li {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 120px 34px;
  gap: 8px;
  align-items: center;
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
.itens {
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
.ad.ativa {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
</style>
