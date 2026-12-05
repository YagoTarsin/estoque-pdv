<script setup lang="ts">
import { computed, ref } from 'vue'
import JanelaTutorial, { type Destaque, type PassoTutorial } from '@/components/comum/JanelaTutorial.vue'
import { useCelular } from '@/composables/useCelular'
import { moeda } from '@/utils/formatacao'
import { abaixoDoMinimo, barraSaldo, linhaContagem, margemPercentual, nivelMargem, precoMedio, valoresPerda } from './calculos'

/**
 * Tutorial do Estoque: tipos de item, saldo e mínimo, custo médio, margem, perda, contagem, movimentações e cadastro,
 * com simuladores que usam as mesmas contas da tela (calculos.ts). Os destaques do painel de detalhe (aba "detalhe")
 * escolhem um produto com entrada; no celular abrem o detalhe em tela cheia.
 */
defineProps<{ passo: number }>()
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()
const celular = useCelular()

const d = (alvo: string, aba: 'lista' | 'detalhe', titulo: string, texto: string): Destaque => ({ alvo, aba, titulo, texto })
const t = (nome: string) => `[data-tutorial="${nome}"]`
const PASSOS = computed<PassoTutorial[]>(() => [
  { id: 'tela', titulo: 'A tela do Estoque', destaque: d(t('es-resumo'), 'lista', 'Resumo do estoque', 'Quanto vale o que está na prateleira (pelo custo), quantos itens e quantos estão abaixo do mínimo.') },
  { id: 'tipos', titulo: 'Tipos de item', destaque: d(t('es-abas'), 'lista', 'Filtrar por tipo', 'Cada aba mostra um tipo e quantos itens tem. Abaixo do mínimo fica em destaque quando há alerta.') },
  { id: 'saldo', titulo: 'Saldo, mínimo e alerta', destaque: d(`${t('es-lista')} .linha, ${t('es-lista')} .cartao-item`, 'lista', 'Um item', 'Saldo com a barrinha (cheia = 4 vezes o mínimo), custo, venda e margem. Clique para ver o detalhe.') },
  { id: 'entrada', titulo: 'Entrada e custo médio', destaque: d(t('es-entrada'), 'detalhe', 'Registrar entrada', 'Quando a mercadoria chega: quantidade e custo desta compra. O custo médio é recalculado.') },
  { id: 'margem', titulo: 'Preço, custo e margem', destaque: d(t('es-numeros'), 'detalhe', 'Números do item', 'Saldo, mínimo, custo médio e margem do item escolhido.') },
  { id: 'perda', titulo: 'Registrar perda', destaque: d(t('es-perda'), 'detalhe', 'Perda', 'Quebrou, venceu, estragou: tira do saldo e manda o custo para o Financeiro.') },
  { id: 'contagem', titulo: 'Contagem (inventário)', destaque: d(t(celular.value ? 'es-mais' : 'es-contagem'), 'lista', 'Fazer contagem', celular.value ? 'Fica no menu ⋯: Fazer contagem.' : 'Digite o que contou na prateleira; só as diferenças viram ajuste.') },
  { id: 'historico', titulo: 'Movimentações', destaque: d(t('es-historico'), 'detalhe', 'Últimas movimentações', 'Tudo o que mexeu no saldo, com data e quem fez. O histórico completo mostra o saldo depois de cada uma.') },
  { id: 'cadastro', titulo: 'Cadastrar e excluir', destaque: d(t('es-novo'), 'lista', 'Novo produto', 'Tipo, nome, categoria, centro de custo, preço, custo, unidade, mínimo e foto.') },
  { id: 'atalhos', titulo: 'Receitas, chopp e planilha', destaque: d(t(celular.value ? 'es-mais' : 'es-atalhos'), 'lista', 'Atalhos', 'Drinks e porções, chopp e barris, contagem e exportar a planilha.') },
  { id: 'rotina', titulo: 'Rotina' },
])

// ------------------------------------------------------------ saldo e mínimo
const saldo = ref(30)
const minimo = ref(12)
const alerta = computed(() => abaixoDoMinimo(saldo.value, minimo.value))
const barra = computed(() => barraSaldo(saldo.value, minimo.value))

// ------------------------------------------------------------ entrada
const SALDO_ENT = 10
const CUSTO_ENT = 5
const chegou = ref(20)
const custoCompra = ref(6)
const medio = computed(() => precoMedio(SALDO_ENT, CUSTO_ENT, chegou.value, custoCompra.value))

// ------------------------------------------------------------ margem
const venda = ref(10)
const custoMargem = ref(4.2)
const margem = computed(() => margemPercentual(venda.value, custoMargem.value))
const faixa = computed(() => nivelMargem(margem.value))
const NOMES_FAIXA = { baixa: 'Margem baixa', media: 'Margem média', boa: 'Margem boa', '': 'Informe o preço' }

// ------------------------------------------------------------ perda
const qtdPerda = ref(3)
const perda = computed(() => valoresPerda(qtdPerda.value, 4.2, 10))

// ------------------------------------------------------------ contagem
const SISTEMA = 24
const contado = ref(21)
const cont = computed(() => linhaContagem(SISTEMA, contado.value, 4.2, 10))

const MOVIMENTOS = [
  { nome: 'Entrada', sinal: '+', quando: 'compra registrada aqui' },
  { nome: 'Produção', sinal: '+', quando: 'pré-preparo produzido em Receitas' },
  { nome: 'Barril', sinal: '+', quando: 'barril de chopp cadastrado' },
  { nome: 'Venda', sinal: '−', quando: 'venda no Caixa' },
  { nome: 'Saída por conta', sinal: '−', quando: 'item lançado numa conta' },
  { nome: 'Devolução', sinal: '+', quando: 'item tirado de uma conta' },
  { nome: 'Venda cancelada', sinal: '+', quando: 'cancelamento devolve o estoque' },
  { nome: 'Perda', sinal: '−', quando: 'perda registrada' },
  { nome: 'Contagem', sinal: '±', quando: 'ajuste do inventário' },
  { nome: 'Ajuste', sinal: '±', quando: 'correções do chopp (medição, barril removido)' },
]
</script>

<template>
  <JanelaTutorial titulo="Como usar o Estoque" :passos="PASSOS" :passo="passo" @update:passo="(n) => emit('update:passo', n)" @fechar="emit('fechar')" @mostrar="(x) => emit('mostrar', x)">
    <template #default="{ id }">
      <!-- tela -------------------------------------------------------- -->
      <template v-if="id === 'tela'">
        <h2>A tela do Estoque</h2>
        <p class="lead">Aqui fica tudo o que o bar compra e vende: <b>quanto tem</b>, <b>quanto custa</b> e <b>quanto deixa de margem</b>. O saldo muda sozinho com as vendas, as contas e as perdas.</p>
        <div class="tres">
          <div><b>Em estoque (R$)</b><span>Saldo × custo médio de cada item, somados. Drinks e porções ficam fora: o valor deles já está nos ingredientes.</span></div>
          <div><b>Itens</b><span>Quantos itens estão cadastrados, de todos os tipos.</span></div>
          <div><b>Abaixo do mínimo</b><span>Quantos chegaram no estoque mínimo. Clique para ver só eles: é a lista de compras.</span></div>
        </div>
        <p class="explica">Clique num item da tabela para ver o detalhe ao lado (no celular, abre em tela cheia). A lista mostra 20 itens por página; a busca procura pelo nome ou pela categoria.</p>
      </template>

      <!-- tipos ------------------------------------------------------- -->
      <template v-else-if="id === 'tipos'">
        <h2>Tipos de item</h2>
        <dl class="campos">
          <div><dt>Produto</dt><dd>Vendido como chega: cerveja, refrigerante, água. Tem saldo e aparece no Caixa.</dd></div>
          <div><dt>Ficha técnica</dt><dd>Drink, porção: feito com ingredientes. <b>Não tem saldo próprio</b>: cada venda baixa os ingredientes da ficha.</dd></div>
          <div><dt>Insumo</dt><dd>Ingrediente (cachaça, limão, batata). Tem saldo e custo, mas não aparece no Caixa.</dd></div>
          <div><dt>Pré-preparo</dt><dd>Feito na casa e guardado (molho, massa). Entra pela produção, na tela de Receitas. Fica junto dos Insumos.</dd></div>
          <div><dt>Chopp</dt><dd>Controlado em litros, pelos barris. Entrada, troca e medição ficam na tela do Chopp.</dd></div>
          <div><dt>Abaixo do mínimo</dt><dd>Não é um tipo: é a aba com os itens que chegaram no mínimo, de qualquer tipo.</dd></div>
        </dl>
      </template>

      <!-- saldo ------------------------------------------------------- -->
      <template v-else-if="id === 'saldo'">
        <h2>Saldo, mínimo e alerta</h2>
        <p class="lead">O <b>estoque mínimo</b> é o ponto em que é hora de comprar. Quando o saldo <b>chega</b> nele, o item entra em Abaixo do mínimo.</p>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Heineken long neck</p>
            <label class="campo">
              <span class="campo-rotulo">Saldo: {{ saldo }} un</span>
              <input v-model.number="saldo" type="range" min="0" max="60" step="1" aria-label="Saldo" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Mínimo: {{ minimo }} un</span>
              <input v-model.number="minimo" type="range" min="0" max="24" step="1" aria-label="Estoque mínimo" />
            </label>
          </div>
          <div class="controles">
            <div class="saldo-demo">
              <b :class="{ ruim: alerta }">{{ saldo }} un</b>
              <span class="trilha" aria-hidden="true"><span :class="{ baixo: alerta }" :style="{ width: `${barra}%` }" /></span>
            </div>
            <p class="resultado" :class="alerta ? 'ruim' : minimo === 0 ? '' : 'bom'">{{ minimo === 0 ? 'Sem mínimo: nunca avisa' : alerta ? 'Abaixo do mínimo: hora de comprar' : 'Estoque em dia' }}</p>
            <p class="explica">A barrinha fica cheia com 4 vezes o mínimo ({{ minimo * 4 }} un) ou mais.</p>
          </div>
        </div>
        <ul class="pontos">
          <li>Mínimo zero desliga o alerta. Um bom mínimo é o que o bar gasta até a próxima entrega chegar, com uma folga.</li>
          <li>Itens em ml e g aparecem em <b>L</b> e <b>kg</b> a partir de 1.000 (2.500 ml = 2,5 L).</li>
          <li>Saldo negativo quer dizer que se vendeu mais do que estava registrado: faltou dar entrada ou fazer a contagem.</li>
        </ul>
      </template>

      <!-- entrada ----------------------------------------------------- -->
      <template v-else-if="id === 'entrada'">
        <h2>Entrada de mercadoria e custo médio</h2>
        <p class="lead">Chegou mercadoria? <b>Registrar entrada</b> (ou Entrada, na tabela): a quantidade que chegou e o <b>custo desta compra</b>, por unidade. O saldo soma e o custo vira o <b>custo médio</b>.</p>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Tinha {{ SALDO_ENT }} un a {{ moeda(CUSTO_ENT) }}</p>
            <label class="campo">
              <span class="campo-rotulo">Chegaram: {{ chegou }} un</span>
              <input v-model.number="chegou" type="range" min="1" max="60" step="1" aria-label="Quantidade que chegou" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Custo desta compra: {{ moeda(custoCompra) }} cada</span>
              <input v-model.number="custoCompra" type="range" min="3" max="9" step="0.1" aria-label="Custo desta compra" />
            </label>
          </div>
          <dl class="numeros-demo">
            <div><dt>Total da compra</dt><dd>{{ moeda(chegou * custoCompra) }}</dd></div>
            <div><dt>Saldo depois</dt><dd>{{ SALDO_ENT + chegou }} un</dd></div>
            <div><dt>Conta</dt><dd class="conta">({{ SALDO_ENT }} × {{ moeda(CUSTO_ENT) }} + {{ chegou }} × {{ moeda(custoCompra) }}) ÷ {{ SALDO_ENT + chegou }}</dd></div>
            <div class="forte"><dt>Novo custo médio</dt><dd>{{ moeda(medio) }}</dd></div>
          </dl>
        </div>
        <ul class="pontos">
          <li>O custo do cadastro só é digitado ao criar o item. Depois ele <b>muda só pelas entradas</b>: assim o custo segue o que o bar realmente pagou.</li>
          <li>Se o saldo estava negativo, ele conta como zero no custo médio.</li>
          <li>Itens em ml e g têm custo por ml ou g; a tabela mostra por litro ou por kg.</li>
          <li>Drink e porção não têm entrada (dê entrada nos ingredientes); chopp entra por barril; pré-preparo, pela produção em Receitas.</li>
        </ul>
      </template>

      <!-- margem ------------------------------------------------------ -->
      <template v-else-if="id === 'margem'">
        <h2>Preço, custo e margem</h2>
        <p class="lead">A <b>margem</b> é quanto do preço de venda sobra depois de pagar o custo do item: (venda − custo) ÷ venda.</p>
        <div class="demo dupla">
          <div class="controles">
            <label class="campo">
              <span class="campo-rotulo">Preço de venda: {{ moeda(venda) }}</span>
              <input v-model.number="venda" type="range" min="0" max="30" step="0.5" aria-label="Preço de venda" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Custo: {{ moeda(custoMargem) }}</span>
              <input v-model.number="custoMargem" type="range" min="0" max="20" step="0.1" aria-label="Custo" />
            </label>
          </div>
          <div class="controles">
            <p class="resultado" :class="{ ruim: faixa === 'baixa', alerta: faixa === 'media', bom: faixa === 'boa' }">{{ margem === null ? NOMES_FAIXA[''] : `${NOMES_FAIXA[faixa]}: ${margem}%` }}</p>
            <p class="explica">Lucro por unidade: <b>{{ moeda(venda - custoMargem) }}</b>. No cadastro, a prévia fica vermelha abaixo de 20%, amarela até 45% e verde acima.</p>
          </div>
        </div>
        <ul class="pontos">
          <li>Na ficha técnica o custo vem da ficha (a soma dos ingredientes), e muda sozinho quando o custo de um ingrediente muda.</li>
          <li>Insumo e chopp não têm preço de venda aqui: o preço do chopp fica em cada tamanho de copo, no cadastro do chopp.</li>
          <li>Custo zerado faz a margem parecer 100%. Confira os itens com custo zero: eles enganam o lucro do Financeiro.</li>
        </ul>
      </template>

      <!-- perda ------------------------------------------------------- -->
      <template v-else-if="id === 'perda'">
        <h2>Registrar perda</h2>
        <p class="lead">Quebrou, venceu, estragou, a equipe consumiu: <b>Perda</b> no detalhe do item. Escolha o motivo e a quantidade; a tela mostra quanto fica e quanto custou.</p>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Heineken: custo {{ moeda(4.2) }}, venda {{ moeda(10) }}</p>
            <label class="campo">
              <span class="campo-rotulo">Quantidade perdida: {{ qtdPerda }} un</span>
              <input v-model.number="qtdPerda" type="range" min="1" max="12" step="1" aria-label="Quantidade perdida" />
            </label>
          </div>
          <dl class="numeros-demo">
            <div><dt>Custo da perda</dt><dd class="ruim">{{ moeda(perda.custo) }}</dd></div>
            <div><dt>Deixou de faturar</dt><dd>{{ moeda(perda.deixouDeFaturar) }}</dd></div>
          </dl>
        </div>
        <ul class="pontos">
          <li>Os motivos são os <b>tipos de perda</b> (Configurações). Os marcados como consumo da casa aparecem à parte no Financeiro.</li>
          <li>O custo vai para o Financeiro, em Perdas e no lucro. “Deixou de faturar” é quantidade × preço de venda.</li>
          <li>Drink e porção: registre a perda dos ingredientes. Chopp: o desperdício é medido na troca do barril.</li>
        </ul>
      </template>

      <!-- contagem ---------------------------------------------------- -->
      <template v-else-if="id === 'contagem'">
        <h2>Contagem (inventário)</h2>
        <p class="lead">De tempos em tempos, conte a prateleira e digite o que encontrou. O sistema compara com o saldo e ajusta <b>só o que estiver diferente</b>.</p>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Heineken: {{ SISTEMA }} un no sistema</p>
            <label class="campo">
              <span class="campo-rotulo">Contado na prateleira: {{ contado }} un</span>
              <input v-model.number="contado" type="range" min="15" max="30" step="1" aria-label="Quantidade contada" />
            </label>
          </div>
          <div class="controles">
            <p class="resultado" :class="{ bom: cont.tipo === 'igual', ruim: cont.tipo === 'falta', sobra: cont.tipo === 'sobra' }">
              {{ cont.tipo === 'igual' ? 'Bateu: nada a ajustar' : cont.tipo === 'falta' ? `Faltam ${-cont.diferenca} un` : `Sobram ${cont.diferenca} un` }}
            </p>
            <p class="explica">{{ cont.tipo === 'falta' ? `O saldo vai para ${contado} un e a falta vira perda “Quebra de inventário”: custo de ${moeda(cont.custo)}.` : cont.tipo === 'sobra' ? `O saldo vai para ${contado} un. Sobra não vira perda nem lucro: só corrige o saldo.` : 'Item igual ao sistema não gera ajuste.' }}</p>
          </div>
        </div>
        <ul class="pontos">
          <li>Deixe em branco o que não contou: só os preenchidos e diferentes viram ajuste.</li>
          <li>Drink e porção não entram na contagem (não têm saldo próprio).</li>
          <li>No fim, a tela mostra quantos itens foram ajustados, as faltas, as sobras e o custo das faltas.</li>
          <li>Falta grande e frequente no mesmo item é sinal de perda não registrada, dose servida a mais ou desvio.</li>
        </ul>
      </template>

      <!-- histórico --------------------------------------------------- -->
      <template v-else-if="id === 'historico'">
        <h2>Movimentações</h2>
        <p class="lead">Todo o saldo tem explicação: cada entrada e saída fica registrada com data, hora e quem fez. O detalhe mostra as 6 últimas; <b>Ver histórico completo</b> mostra todas, com o saldo depois de cada uma.</p>
        <ul class="conf movimentos">
          <li v-for="m in MOVIMENTOS" :key="m.nome">
            <span><b>{{ m.nome }}</b></span>
            <small>{{ m.quando }}</small>
            <b :class="m.sinal === '+' ? 'bom' : m.sinal === '−' ? 'ruim' : ''">{{ m.sinal }}</b>
          </li>
        </ul>
        <p class="explica">Saldo que não bate com a prateleira? Olhe o histórico do item antes de contar: ele mostra se faltou uma entrada ou se houve perda.</p>
      </template>

      <!-- cadastro ---------------------------------------------------- -->
      <template v-else-if="id === 'cadastro'">
        <h2>Cadastrar e excluir</h2>
        <dl class="campos">
          <div><dt>Tipo e unidade</dt><dd>Escolhidos só no cadastro; depois não mudam. Unidade: un, ml ou g.</dd></div>
          <div><dt>Categoria</dt><dd>Organiza o catálogo do Caixa e das Contas (Cervejas, Petiscos...).</dd></div>
          <div><dt>Centro de custo</dt><dd>Bar ou Cozinha: decide para qual impressora vai a comanda de produção.</dd></div>
          <div><dt>Preço, custo e mínimo</dt><dd>A prévia mostra a margem enquanto você digita. Quantidade inicial só no cadastro.</dd></div>
          <div><dt>Foto</dt><dd>Clique, arraste ou cole (Ctrl+V). A foto aparece no catálogo.</dd></div>
          <div><dt>Ficha técnica</dt><dd>Para drink e porção: os ingredientes e quanto vai de cada um. O custo vem da ficha.</dd></div>
        </dl>
        <p class="explica"><b>Excluir</b> fica no fim do detalhe. Um item usado em ficha técnica ou combo não pode ser excluído (o sistema diz onde ele é usado). As vendas antigas continuam com o nome gravado. Chopp se exclui na tela do Chopp.</p>
      </template>

      <!-- atalhos ----------------------------------------------------- -->
      <template v-else-if="id === 'atalhos'">
        <h2>Receitas, chopp e planilha</h2>
        <dl class="campos">
          <div><dt>Drinks, porções e ingredientes</dt><dd>Fichas em kg e L, fator de correção, pré-preparo, produção, validade e desperdício. Tem tutorial próprio.</dd></div>
          <div><dt>Chopp e barris</dt><dd>Torneiras, troca de barril, fila e medição. Também tem tutorial próprio.</dd></div>
          <div><dt>Fazer contagem</dt><dd>O inventário do passo anterior.</dd></div>
          <div><dt>Exportar CSV</dt><dd>Planilha com os itens da lista atual (com o filtro e a busca), para abrir no Excel: saldo, custo, valor em estoque e fornecedor.</dd></div>
        </dl>
        <p class="explica">No computador ficam como botões no topo; no celular, no menu <b>⋯</b>.</p>
      </template>

      <!-- rotina ------------------------------------------------------ -->
      <template v-else>
        <h2>Rotina</h2>
        <ol class="rotina">
          <li><b>Antes de comprar</b>: aba Abaixo do mínimo. Exporte a planilha se quiser mandar ao fornecedor.</li>
          <li><b>Quando a mercadoria chega</b>: Registrar entrada com o custo da nota, no mesmo dia.</li>
          <li><b>Na hora que acontece</b>: Perda com o motivo certo (quebra, validade, consumo da casa).</li>
          <li><b>Toda semana</b>: contagem dos itens que mais vendem. <b>Todo mês</b>: contagem de tudo.</li>
          <li>Item com custo zero ou margem estranha? Corrija: o lucro do Financeiro depende desses números.</li>
        </ol>
        <p class="dica">Este tutorial fica sempre no botão <b>?</b> no topo do Estoque.</p>
      </template>
    </template>
  </JanelaTutorial>
</template>

<style scoped src="@/components/comum/tutorial.css"></style>
<style scoped src="@/components/comum/tutorial-simulador.css"></style>
<style scoped>
.rotulo-demo {
  margin: 0;
  font-weight: 700;
  font-size: 14px;
}
.saldo-demo {
  display: grid;
  gap: 8px;
  padding: 12px 14px;
  border-radius: 10px;
  background: var(--cor-painel);
}
.saldo-demo b {
  font-size: 20px;
}
.trilha {
  display: block;
  height: 6px;
  border-radius: 3px;
  background: var(--cor-linha);
}
.trilha span {
  display: block;
  height: 6px;
  border-radius: 3px;
  background: var(--cor-sucesso);
  transition: width 0.2s;
}
.trilha span.baixo {
  background: var(--cor-perigo);
}
.numeros-demo .conta {
  font-weight: 500;
  font-size: 12.5px;
  color: var(--cor-texto-apagado);
  text-align: right;
}
.movimentos li {
  grid-template-columns: 150px minmax(0, 1fr) 24px;
}
.movimentos li > b:last-child {
  text-align: center;
  font-size: 16px;
}
@media (max-width: 760px) {
  .movimentos li {
    grid-template-columns: 120px minmax(0, 1fr) 20px;
  }
}
</style>
