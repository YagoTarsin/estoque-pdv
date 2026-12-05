<script setup lang="ts">
import { computed, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { fatorTela, paraTela, pct, qtd, receitasApi, UNIDADE_TELA, type Receita } from '@/services/estoque/receitas'
import { useAvisoStore } from '@/stores/aviso'
import { lerNumero, moeda } from '@/utils/formatacao'

/**
 * Produzir pré-preparo: quantas receitas; o sistema mostra o que sai de cada ingrediente (e o que falta). Depois,
 * quanto rendeu de verdade (a diferença vira o rendimento real) e o lote entra com a validade.
 */
const props = defineProps<{ receita: Receita }>()
const emit = defineEmits<{ fechar: []; feito: [] }>()
const aviso = useAvisoStore()

const receitas = ref(1)
const rendeu = ref('')
const observacao = ref('')
const erros = ref<Record<string, string>>({})
const salvando = ref(false)
const u = props.receita.unidade

const previsto = computed(() => (props.receita.rendimento ?? 0) * receitas.value)
const produzido = computed(() => (rendeu.value.trim() ? (lerNumero(rendeu.value) ?? 0) * fatorTela(u) : previsto.value))
const gasto = computed(() => props.receita.itens.map((i) => ({ ...i, total: i.bruta * receitas.value, falta: Math.max(0, i.bruta * receitas.value - i.saldo) })))
const custo = computed(() => gasto.value.reduce((s, i) => s + i.total * i.custoUnitario, 0))
const validade = computed(() => {
  if (props.receita.validadeDias === null) return null
  const d = new Date(Date.now() + props.receita.validadeDias * 86400_000)
  return d.toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' })
})

async function produzir() {
  erros.value = {}
  if (rendeu.value.trim() && !(lerNumero(rendeu.value) ?? 0)) {
    erros.value.produzido = 'Informe quanto rendeu.'
    return
  }
  salvando.value = true
  try {
    await receitasApi.produzir(props.receita.id, { receitas: receitas.value, produzido: rendeu.value.trim() ? produzido.value : null, observacao: observacao.value.trim() || null })
    aviso.sucesso(`${props.receita.nome}: ${qtd(produzido.value, u)} no estoque`)
    emit('feito')
    emit('fechar')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase titulo="Produzir" :subtitulo="`${receita.nome} · uma receita rende ${qtd(receita.rendimento, u)}`" largura="520px" @fechar="emit('fechar')">
    <form class="form-aj numeros" @submit.prevent="produzir">
      <div class="duas-aj">
        <div class="campo">
          <span class="campo-rotulo">Receitas</span>
          <div class="passo">
            <button type="button" aria-label="Menos uma" :disabled="receitas <= 1" @click="receitas--">−</button>
            <output>{{ receitas }}</output>
            <button type="button" aria-label="Mais uma" :disabled="receitas >= 100" @click="receitas++">+</button>
          </div>
        </div>
        <label class="campo">
          <span class="campo-rotulo">Rendeu ({{ UNIDADE_TELA[u] }})</span>
          <input v-model="rendeu" class="entrada grande" inputmode="decimal" :placeholder="paraTela(previsto, u)" :aria-invalid="!!erros.produzido" />
          <span v-if="erros.produzido" class="campo-erro">{{ erros.produzido }}</span>
        </label>
      </div>
      <p class="explica">Deixe "rendeu" vazio se saiu o previsto ({{ qtd(previsto, u) }}). Se rendeu menos, o custo de cada {{ UNIDADE_TELA[u] }} sobe e o rendimento real fica registrado.</p>

      <section class="bloco">
        <h3>Sai do estoque</h3>
        <ul class="lista-aj">
          <li v-for="i in gasto" :key="i.insumoId" class="linha-aj">
            <span class="texto-aj"><strong>{{ i.nome }}</strong><small>tem {{ qtd(i.saldo, i.unidade) }}</small></span>
            <span class="valor-aj"><b>{{ qtd(i.total, i.unidade) }}</b><small v-if="i.falta > 0" class="falta">faltam {{ qtd(i.falta, i.unidade) }}</small></span>
          </li>
        </ul>
      </section>
      <div class="resumo">
        <span>Custo <b>{{ moeda(custo) }}</b></span>
        <span>{{ UNIDADE_TELA[u] }} sai a <b>{{ produzido > 0 ? moeda((custo / produzido) * fatorTela(u)) : '—' }}</b></span>
        <span v-if="rendeu.trim() && previsto > 0">Rendimento <b>{{ pct((produzido / previsto) * 100) }}</b></span>
        <span v-if="validade">Vence <b>{{ validade }}</b></span>
      </div>
      <label class="campo">
        <span class="campo-rotulo">Observação <i>(opcional)</i></span>
        <input v-model="observacao" class="entrada" maxlength="200" />
      </label>
      <button type="submit" hidden></button>
    </form>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando" @click="produzir">Produzir {{ qtd(produzido, u) }}</button>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped src="../chopp/dialogos.css"></style>
<style scoped>
.falta {
  color: var(--cor-perigo) !important;
  font-weight: 600;
}
.resumo {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
  padding: 12px 14px;
  border-radius: var(--raio-m);
  background: var(--cor-carrinho);
  font-size: 13.5px;
  color: var(--cor-texto-apagado);
}
.resumo b {
  color: var(--cor-texto);
}
</style>
