<script setup lang="ts">
import { computed, ref } from 'vue'
import JanelaTutorial, { type Destaque, type PassoTutorial } from '@/components/comum/JanelaTutorial.vue'
import { useCelular } from '@/composables/useCelular'
import { moeda } from '@/utils/formatacao'
import { dividirIgual, lancarNaConta, totalItens, type ItemDemo } from './tutorial'

/**
 * Tutorial de Contas (comandas): abrir, lançar, corrigir, fechar e fechar como perda, com o estoque de cada passo.
 * Os destaques de dentro da conta (aba "conta") só existem quando há uma conta para abrir: a tela abre a primeira.
 */
const props = defineProps<{ passo: number; temContas: boolean }>()
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()
const celular = useCelular()

const d = (alvo: string, aba: 'lista' | 'conta', titulo: string, texto: string): Destaque => ({ alvo: `[data-tutorial="${alvo}"]`, aba, titulo, texto })
const naConta = (x: Destaque) => (props.temContas ? x : undefined)
const PASSOS = computed<PassoTutorial[]>(() => [
  { id: 'oque', titulo: 'O que é uma conta', destaque: d('ct-resumo', 'lista', 'Resumo das contas', 'Quantas estão abertas, quanto há para receber e há quanto tempo está aberta a mais antiga.') },
  { id: 'abrir', titulo: 'Abrir uma conta', destaque: d('ct-nova', 'lista', 'Nova conta', 'Nome do cliente ou da mesa; telefone e CPF são opcionais. A conta já abre pronta para lançar.') },
  {
    id: 'lista',
    titulo: 'Achar e organizar',
    destaque: props.temContas
      ? { alvo: '[data-tutorial="ct-lista"] .cartao-conta', aba: 'lista', titulo: 'Uma conta', texto: 'Total, quantos itens, há quanto tempo está aberta e quem abriu. Clique para abrir.' }
      : d('ct-busca', 'lista', 'Buscar', 'Procure pelo nome ou pelo número da conta.'),
  },
  {
    id: 'lancar',
    titulo: 'Lançar o consumo',
    destaque: naConta(
      celular.value
        ? d('ct-lancar', 'conta', 'Adicionar itens', 'Abre o catálogo. Toque nos produtos; a barra embaixo mostra o pedido e o botão Lançar na conta.')
        : d('ct-lancar', 'conta', 'Novo pedido', 'Os produtos tocados ficam aqui até você lançar na conta. Lançar manda a comanda para a produção.'),
    ),
  },
  { id: 'itens', titulo: 'Corrigir a conta', destaque: naConta(d('ct-na-conta', 'conta', 'Na conta', 'O que já foi lançado, com hora e quem lançou. − e + corrigem; a lixeira tira o item e devolve ao estoque.')) },
  { id: 'fechar', titulo: 'Fechar e dividir', destaque: naConta(d('ct-fechar', 'conta', 'Fechar conta', 'Abre a mesma tela de pagamento do Caixa: dinheiro, cartão, Pix, dividir e desconto.')) },
  { id: 'perda', titulo: 'Fechar como perda', destaque: naConta(d('ct-perda', 'conta', 'Fechar como perda', celular.value ? 'Para conta que não vai ser paga: fica neste menu ⋯ da conta.' : 'Para conta que não vai ser paga: os itens vão para as Perdas, sem venda.')) },
  { id: 'rotina', titulo: 'Boas práticas' },
])

// ------------------------------------------------------------ lançar
const CARDAPIO: ItemDemo[] = [
  { nome: 'Chopp 300ml', preco: 12, quantidade: 1 },
  { nome: 'Caipirinha', preco: 22, quantidade: 1 },
  { nome: 'Batata frita', preco: 32, quantidade: 1 },
]
const CONTA_INICIAL: ItemDemo[] = [{ nome: 'Chopp 300ml', preco: 12, quantidade: 2 }]
const pedido = ref<ItemDemo[]>([])
const conta = ref<ItemDemo[]>(CONTA_INICIAL.map((i) => ({ ...i })))
const lancado = ref('')
const qtdPedido = computed(() => pedido.value.reduce((s, i) => s + i.quantidade, 0))
function tocar(item: ItemDemo) {
  lancado.value = ''
  const igual = pedido.value.find((i) => i.nome === item.nome)
  if (igual) igual.quantidade++
  else pedido.value.push({ ...item })
}
function lancar() {
  const n = qtdPedido.value
  conta.value = lancarNaConta(conta.value, pedido.value)
  pedido.value = []
  lancado.value = `${n} ${n === 1 ? 'item lançado' : 'itens lançados'}: saíram do estoque e a comanda foi para a produção.`
}
function recomecar() {
  pedido.value = []
  conta.value = CONTA_INICIAL.map((i) => ({ ...i }))
  lancado.value = ''
}

// ------------------------------------------------------------ dividir
const totalConta = ref(187.5)
const pessoas = ref(4)
const partes = computed(() => dividirIgual(totalConta.value, pessoas.value))
</script>

<template>
  <JanelaTutorial titulo="Como usar as Contas" :passos="PASSOS" :passo="passo" @update:passo="(n) => emit('update:passo', n)" @fechar="emit('fechar')" @mostrar="(x) => emit('mostrar', x)">
    <template #default="{ id }">
      <!-- o que é ---------------------------------------------------- -->
      <template v-if="id === 'oque'">
        <h2>O que é uma conta</h2>
        <p class="lead">A conta é a <b>comanda</b> de uma mesa ou de um cliente: o consumo vai sendo lançado durante a noite e é pago de uma vez no fim. Venda paga na hora, no balcão, é no <b>Caixa</b>.</p>
        <div class="tres">
          <div><b>Abertas</b><span>Quantas contas estão abertas agora, em todos os terminais e celulares.</span></div>
          <div><b>Em aberto</b><span>A soma de todas as contas abertas: o que o bar ainda tem para receber.</span></div>
          <div><b>Mais antiga</b><span>Há quanto tempo está aberta a conta mais velha. Serve para achar conta esquecida.</span></div>
        </div>
        <p class="explica">Garçons no celular e o caixa no computador mexem nas mesmas contas. A lista se atualiza sozinha a cada 20 segundos.</p>
      </template>

      <!-- abrir ------------------------------------------------------ -->
      <template v-else-if="id === 'abrir'">
        <h2>Abrir uma conta</h2>
        <dl class="campos">
          <div><dt>Nome</dt><dd>Obrigatório. O nome do cliente ou o que identifica a mesa: “Mesa 4”, “João”, “Aniversário da Ana”.</dd></div>
          <div><dt>Telefone</dt><dd>Opcional. Ajuda a encontrar o cliente se ele for embora sem pagar.</dd></div>
          <div><dt>CPF</dt><dd>Opcional. Se preencher, precisa ter os 11 dígitos.</dd></div>
          <div><dt>Número</dt><dd>Automático (#12). Dá para buscar a conta por ele.</dd></div>
        </dl>
        <p class="explica">Ao salvar, a conta já abre, pronta para lançar. Os dados podem ser corrigidos depois pelo lápis, no cartão ou dentro da conta.</p>
      </template>

      <!-- lista ------------------------------------------------------ -->
      <template v-else-if="id === 'lista'">
        <h2>Achar e organizar</h2>
        <ul class="pontos">
          <li><b>Buscar</b> pelo nome ou pelo número da conta (12 ou #12).</li>
          <li><b>Ordenar</b> por Mais recentes, Nome ou Maior valor. No celular, pelo botão de setas.</li>
          <li>Cada cartão mostra o <b>total</b>, quantos itens, <b>há quanto tempo</b> está aberta e quem abriu. Clique no cartão para abrir a conta.</li>
          <li><b>Excluir</b> (lixeira) só aparece em conta <b>vazia</b>, aberta por engano. Conta com consumo se fecha: paga ou como perda.</li>
        </ul>
      </template>

      <!-- lançar ----------------------------------------------------- -->
      <template v-else-if="id === 'lancar'">
        <h2>Lançar o consumo</h2>
        <p class="lead">Dentro da conta, lançar tem <b>duas etapas de propósito</b>: você monta o pedido tocando nos produtos, confere com o cliente e lança tudo de uma vez. Experimente:</p>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Toque nos produtos</p>
            <div class="notas">
              <button v-for="c in CARDAPIO" :key="c.nome" type="button" @click="tocar(c)">+ {{ c.nome }}</button>
            </div>
            <div class="bloco-demo">
              <p class="rotulo-demo">Novo pedido <small>(ainda não está na conta)</small></p>
              <p v-if="!pedido.length" class="explica">Nenhum item.</p>
              <ul v-else class="conf">
                <li v-for="i in pedido" :key="i.nome"><span>{{ i.quantidade }}× {{ i.nome }}</span><small /><b>{{ moeda(i.preco * i.quantidade) }}</b></li>
              </ul>
              <div class="botoes">
                <button type="button" class="bt bt-primario" :disabled="!pedido.length" @click="lancar">Lançar na conta · {{ moeda(totalItens(pedido)) }}</button>
                <button type="button" class="bt bt-texto" @click="recomecar">Recomeçar</button>
              </div>
            </div>
          </div>
          <div class="controles">
            <p class="rotulo-demo">Na conta</p>
            <ul class="conf">
              <li v-for="i in conta" :key="i.nome + i.preco"><span>{{ i.quantidade }}× {{ i.nome }}</span><small>{{ moeda(i.preco) }}</small><b>{{ moeda(i.preco * i.quantidade) }}</b></li>
            </ul>
            <p class="resultado">Total da conta: {{ moeda(totalItens(conta)) }}</p>
            <p v-if="lancado" class="resultado bom">{{ lancado }}</p>
          </div>
        </div>
        <ul class="pontos">
          <li>O mesmo item lançado de novo <b>soma na mesma linha</b> da conta.</li>
          <li>Saiu da conta (ou foi fechar) com itens não lançados? O sistema pergunta antes de descartar.</li>
          <li>No celular: <b>Adicionar itens</b> abre o catálogo; a barra embaixo mostra o pedido e o botão <b>Lançar na conta</b>.</li>
        </ul>
      </template>

      <!-- itens ------------------------------------------------------ -->
      <template v-else-if="id === 'itens'">
        <h2>Corrigir a conta (e o estoque)</h2>
        <p class="lead">Na conta, <b>o estoque baixa no lançamento</b>, não no fechamento: o drink sai do bar na hora. Assim o Caixa já mostra Esgotado e Restam certos enquanto a conta está aberta.</p>
        <ul class="conf estoque">
          <li><span><b>Lançar na conta</b></span><small>comanda para a produção</small><b class="ruim">sai do estoque</b></li>
          <li><span><b>+</b> num item</span><small>comanda do acréscimo</small><b class="ruim">sai mais 1</b></li>
          <li><span><b>−</b> num item</span><small /><b class="bom">volta 1</b></li>
          <li><span><b>Lixeira</b> (pede confirmação)</span><small>o item sai da conta</small><b class="bom">volta tudo</b></li>
          <li><span><b>Fechar a conta</b></span><small>vira venda</small><b>não mexe</b></li>
          <li><span><b>Fechar como perda</b></span><small>vai para Perdas</small><b>não mexe</b></li>
        </ul>
        <ul class="pontos">
          <li>Cada item mostra o preço, a <b>hora</b> e <b>quem lançou</b>: útil quando o cliente pergunta “eu pedi isso?”.</li>
          <li>O <b>preço fica o do lançamento</b>. Se o preço mudar no cadastro, o que já está na conta não muda; o próximo lançamento entra com o preço novo, numa linha separada.</li>
          <li>Corrigir itens depende da permissão de editar contas.</li>
        </ul>
      </template>

      <!-- fechar ----------------------------------------------------- -->
      <template v-else-if="id === 'fechar'">
        <h2>Fechar e dividir</h2>
        <p class="lead"><b>Fechar conta</b> abre a mesma tela de pagamento do Caixa: dinheiro com troco, cartão (débito ou crédito), Pix, <b>dividir</b> e desconto (com permissão).</p>
        <div class="demo dupla">
          <div class="controles">
            <label class="campo">
              <span class="campo-rotulo">Total da conta: {{ moeda(totalConta) }}</span>
              <input v-model.number="totalConta" type="range" min="20" max="600" step="0.5" aria-label="Total da conta" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Pessoas: {{ pessoas }}</span>
              <input v-model.number="pessoas" type="range" min="1" max="10" step="1" aria-label="Número de pessoas" />
            </label>
          </div>
          <div class="controles">
            <ul class="conf">
              <li v-for="(p, i) in partes" :key="i"><span>Pessoa {{ i + 1 }}</span><small /><b>{{ moeda(p) }}</b></li>
            </ul>
            <p class="explica">Os centavos que sobram vão para os primeiros, para a soma bater exatamente com o total.</p>
          </div>
        </div>
        <ul class="pontos">
          <li>Cada amigo pagando a sua parte: em <b>Dividir</b>, uma parte por pessoa, cada uma na forma que ela usar. <b>Restante</b> completa a última.</li>
          <li>A conta vira <b>uma venda</b> com número, entra no caixa aberto e na conferência do fechamento, e o comprovante é impresso.</li>
          <li>Itens do novo pedido ainda não lançados ficam de fora: o sistema avisa antes.</li>
          <li>Dois terminais fechando a mesma conta ao mesmo tempo? Só o primeiro fecha; o outro recebe o aviso de que ela já foi fechada.</li>
        </ul>
      </template>

      <!-- perda ------------------------------------------------------ -->
      <template v-else-if="id === 'perda'">
        <h2>Fechar como perda</h2>
        <p class="lead">Para a conta que <b>não vai ser paga</b>: o cliente foi embora sem pagar, foi uma cortesia, foi lançada para a equipe.</p>
        <dl class="campos">
          <div><dt>Motivo</dt><dd>Escolha o tipo de perda (os da tela Tipos de perda). Os marcados como consumo da casa aparecem à parte no Financeiro.</dd></div>
          <div><dt>Não vira venda</dt><dd>Não entra no faturamento nem no caixa. Cada item vai para Perdas.</dd></div>
          <div><dt>Custo</dt><dd>O custo atual de cada item: o que o bar gastou.</dd></div>
          <div><dt>Deixou de faturar</dt><dd>O valor dos itens na conta: o que o bar receberia.</dd></div>
        </dl>
        <p class="explica">O estoque não mexe de novo (já saiu no lançamento). Fechar como perda pede a mesma permissão de excluir conta. No celular, fica no menu <b>⋯</b> dentro da conta.</p>
      </template>

      <!-- rotina ----------------------------------------------------- -->
      <template v-else>
        <h2>Boas práticas</h2>
        <ol class="rotina">
          <li>Abra a conta com um nome que <b>qualquer um da equipe reconheça</b> (mesa e nome do cliente).</li>
          <li><b>Lance assim que o pedido sai</b>: o estoque e os selos do Caixa ficam certos, e a produção recebe a comanda na hora.</li>
          <li>Antes de fechar, <b>confira com o cliente</b>: cada item tem a hora e quem lançou.</li>
          <li>Não deixe conta de um dia para o outro. A <b>mais antiga</b> no topo mostra a conta esquecida.</li>
          <li>Conta aberta é dinheiro a receber: o Financeiro mostra o total em <b>A receber em contas</b>.</li>
        </ol>
        <p class="dica">Este tutorial fica sempre no botão <b>?</b> no topo de Contas e dentro de cada conta.</p>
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
.rotulo-demo small {
  font-weight: 400;
  color: var(--cor-texto-apagado);
}
.bloco-demo {
  display: grid;
  gap: 8px;
  padding-top: 10px;
  border-top: 1px solid var(--cor-linha);
}
.estoque li {
  grid-template-columns: minmax(0, 1fr) auto 110px;
}
.estoque li > b:last-child {
  text-align: right;
}
@media (max-width: 760px) {
  .estoque li {
    grid-template-columns: minmax(0, 1fr) 92px;
  }
  .estoque li > small {
    display: none;
  }
}
</style>
