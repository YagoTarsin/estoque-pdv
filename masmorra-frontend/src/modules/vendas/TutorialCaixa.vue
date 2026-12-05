<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import JanelaTutorial, { type Destaque, type PassoTutorial } from '@/components/comum/JanelaTutorial.vue'
import { useCelular } from '@/composables/useCelular'
import { moeda } from '@/utils/formatacao'
import { calcularDesconto, conferenciaTurno, disponibilidade, faltaNasPartes, gavetaDepois, sugestoesDeNotas, troco } from './tutorial'

/**
 * Tutorial do Caixa (venda de balcão): do abrir ao fechar o caixa, com simuladores das contas da tela
 * (disponibilidade do catálogo, troco, desconto, pagamento dividido, sangria e conferência), com as regras do sistema.
 * `temPedido`: no celular o pedido só aparece (barra embaixo) quando há itens; sem itens, aponta um produto.
 */
const props = defineProps<{ passo: number; temPedido: boolean }>()
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()
const celular = useCelular()

const d = (alvo: string, titulo: string, texto: string): Destaque => ({ alvo, titulo, texto })
const CARTAO = '[data-tutorial="cx-catalogo"] .produto'
const PASSOS = computed<PassoTutorial[]>(() => {
  const pedidoCel = props.temPedido
    ? d('[data-tutorial="cx-carrinho"]', 'Pedido atual', 'Quantos itens e o total. Toque para ver o pedido, mudar as quantidades e pagar.')
    : d(CARTAO, 'Comece pelo produto', 'Toque num produto: a barra do pedido aparece embaixo da tela, com o total.')
  return [
    { id: 'tela', titulo: 'A tela do Caixa' },
    { id: 'abrir', titulo: 'Abrir o caixa', destaque: d('[data-tutorial="cx-status"]', 'O caixa', 'Mostra se está aberto, desde quando e o operador. Clique para abrir o caixa ou ver as ações do turno.') },
    { id: 'catalogo', titulo: 'Montar o pedido', destaque: d(CARTAO, 'Um produto', 'Toque para pôr no pedido. Se ele tiver adicionais, a escolha abre antes.') },
    { id: 'disponivel', titulo: 'Esgotado e Restam', destaque: d(CARTAO, 'Selos do produto', 'Esgotado, Sem insumo e Sem chopp aparecem sobre a foto; Restam N quando sobram 5 ou menos.') },
    { id: 'pedido', titulo: 'Pedido atual', destaque: celular.value ? pedidoCel : d('[data-tutorial="cx-pedido"]', 'Pedido atual', 'Os itens, o total e o botão de pagamento. Nada é gravado até o pagamento ser confirmado.') },
    { id: 'pagamento', titulo: 'Receber e dar troco', destaque: celular.value ? pedidoCel : d('[data-tutorial="cx-cobrar"]', 'Pagamento', 'Abre a janela de pagamento. Atalhos: F5 dinheiro, F6 cartão, F7 Pix.') },
    { id: 'desconto', titulo: 'Desconto' },
    { id: 'dividir', titulo: 'Pagamento dividido' },
    { id: 'depois', titulo: 'Ao confirmar a venda' },
    { id: 'ultimas', titulo: 'Últimas vendas e cancelar', destaque: d('[data-tutorial="cx-ultimas"]', 'Últimas vendas', 'As 30 vendas mais recentes. Toque numa para ver o detalhe ou cancelar.') },
    { id: 'turno', titulo: 'Sangria e reforço', destaque: d('[data-tutorial="cx-status"]', 'Ações do turno', 'Clique no status do caixa: Ver resumo, Sangria / reforço, Caixas anteriores e Fechar caixa.') },
    { id: 'fechar', titulo: 'Fechar o caixa', destaque: d('[data-tutorial="cx-status"]', 'Fechar caixa', 'Fica no fim da lista do caixa, em vermelho. Confere dinheiro, cartão e Pix antes de encerrar.') },
    { id: 'rotina', titulo: 'Rotina e atalhos' },
  ]
})

// ------------------------------------------------------------ disponibilidade
const cachaca = ref(700)
const limao = ref(900)
const acucar = ref(1000)
const ingredientes = computed(() => [
  { nome: 'Cachaça', saldo: cachaca.value, porUnidade: 60, fator: 1, un: 'ml' },
  { nome: 'Limão', saldo: limao.value, porUnidade: 80, fator: 1.25, un: 'g' },
  { nome: 'Açúcar', saldo: acucar.value, porUnidade: 20, fator: 1, un: 'g' },
])
const disp = computed(() => disponibilidade(ingredientes.value))
const daPara = (i: { saldo: number; porUnidade: number; fator: number }) => disponibilidade([{ nome: '', ...i }]).restam

// ------------------------------------------------------------ troco
const totalVenda = ref(47.5)
const recebido = ref<number | null>(null)
const notas = computed(() => sugestoesDeNotas(totalVenda.value))
const trocoDemo = computed(() => (recebido.value === null ? 0 : troco(totalVenda.value, recebido.value)))
watch(totalVenda, () => (recebido.value = null))

// ------------------------------------------------------------ desconto
const subtotal = ref(120)
const tipoDesconto = ref<'PERCENTUAL' | 'VALOR'>('PERCENTUAL')
const descontoDigitado = ref(10)
const desconto = computed(() => calcularDesconto(subtotal.value, tipoDesconto.value, descontoDigitado.value))
const pctDesconto = computed(() => (subtotal.value > 0 ? Math.round((desconto.value / subtotal.value) * 1000) / 10 : 0))
function trocarTipo(t: 'PERCENTUAL' | 'VALOR') {
  tipoDesconto.value = t
  descontoDigitado.value = t === 'PERCENTUAL' ? 10 : 15
}

// ------------------------------------------------------------ dividido
const totalDividido = 150
const parteDinheiro = ref(50)
const parteCartao = ref(70)
const faltaDividido = computed(() => faltaNasPartes(totalDividido, [parteDinheiro.value, parteCartao.value]))

// ------------------------------------------------------------ sangria / reforço
const naGaveta = 1100
const tipoMov = ref<'SANGRIA' | 'REFORCO'>('SANGRIA')
const valorMov = ref(600)
const ficaNaGaveta = computed(() => gavetaDepois(naGaveta, tipoMov.value, valorMov.value))

// ------------------------------------------------------------ fechamento
const TURNO = { troco: 200, dinheiro: 1500, cartao: 2300, pix: 900, sangrias: 600, reforcos: 50 }
const contadoDinheiro = ref(1140)
const contadoPix = ref(900)
const conf = computed(() => conferenciaTurno(TURNO, { dinheiro: contadoDinheiro.value, cartao: TURNO.cartao, pix: contadoPix.value }))
const linhasConf = computed(() => [
  { nome: 'Dinheiro', esperado: conf.value.esperado.dinheiro, contado: contadoDinheiro.value, dif: conf.value.diferenca.dinheiro },
  { nome: 'Cartão', esperado: conf.value.esperado.cartao, contado: TURNO.cartao, dif: conf.value.diferenca.cartao },
  { nome: 'Pix', esperado: conf.value.esperado.pix, contado: contadoPix.value, dif: conf.value.diferenca.pix },
])
const textoDif = (v: number) => (v === 0 ? 'Confere' : v > 0 ? `Sobra ${moeda(v)}` : `Falta ${moeda(-v)}`)
const classeDif = (v: number) => (v === 0 ? 'bom' : v > 0 ? 'sobra' : 'ruim')
</script>

<template>
  <JanelaTutorial titulo="Como usar o Caixa" :passos="PASSOS" :passo="passo" @update:passo="(n) => emit('update:passo', n)" @fechar="emit('fechar')" @mostrar="(x) => emit('mostrar', x)">
    <template #default="{ id }">
      <!-- tela -------------------------------------------------------- -->
      <template v-if="id === 'tela'">
        <h2>A tela do Caixa</h2>
        <p class="lead">O Caixa é a <b>venda de balcão</b>: o cliente pede, paga e leva na hora. Para consumo que vai sendo anotado e pago no fim (mesa, comanda), use <b>Contas</b>.</p>
        <div class="tres">
          <div><b>Catálogo</b><span>Os produtos com foto e preço, por categoria. Tocar num produto põe no pedido.</span></div>
          <div><b>Pedido atual</b><span>O que o cliente está levando, o total e o botão Pagamento. No celular, vira a barra embaixo da tela.</span></div>
          <div><b>Status do caixa</b><span>Se o caixa está aberto, desde quando e o operador. Também é o botão das ações do caixa.</span></div>
        </div>
        <p class="explica">O preço vem sempre do <b>cadastro do produto</b>: não dá para digitar outro preço na hora da venda. Para mudar um preço, edite o produto em Estoque.</p>
      </template>

      <!-- abrir ------------------------------------------------------- -->
      <template v-else-if="id === 'abrir'">
        <h2>Abrir o caixa</h2>
        <p class="lead">O caixa é o <b>turno do dinheiro</b>: começa quando alguém abre com o troco da gaveta e termina no fechamento, quando tudo é conferido.</p>
        <dl class="campos">
          <div><dt>Troco inicial</dt><dd>O dinheiro que já está na gaveta para dar troco. Entra na conta do dinheiro esperado no fechamento.</dd></div>
          <div><dt>Operador</dt><dd>Quem responde pelo caixa neste turno. Vem com o seu nome, mas pode ser outra pessoa.</dd></div>
          <div><dt>Um caixa para o bar</dt><dd>Todos os computadores e celulares vendem no mesmo caixa aberto. Não precisa abrir um por máquina.</dd></div>
          <div><dt>Caixa fechado</dt><dd>Dá para vender mesmo assim (o sistema avisa antes), mas a venda fica fora do turno e <b>fora da conferência</b> do fechamento.</dd></div>
        </dl>
        <p class="explica">As ações do caixa aparecem conforme o acesso de cada pessoa: abrir, ver o resumo, sangria e reforço, fechar e caixas anteriores. Quem não tem a permissão não vê a ação.</p>
      </template>

      <!-- catálogo ---------------------------------------------------- -->
      <template v-else-if="id === 'catalogo'">
        <h2>Montar o pedido</h2>
        <ul class="pontos">
          <li><b>Tocar no produto</b> põe 1 no pedido; tocar de novo põe mais um. O número sobre a foto é quanto já está no pedido.</li>
          <li><b>Categorias</b>: no computador dá para marcar várias ao mesmo tempo (Cervejas + Petiscos); <b>Todos</b> desmarca. No celular, escolha uma na lista.</li>
          <li><b>Buscar</b> (<kbd>F2</kbd> no computador) procura pelo nome em todas as categorias. <kbd>Esc</kbd> limpa a busca.</li>
          <li><b>Adicionais</b> (bacon extra, sem gelo): a escolha abre antes do item entrar. O preço dos adicionais soma no item, e eles aparecem numa linha própria no pedido.</li>
          <li>O mesmo item com adicionais diferentes fica em linhas separadas.</li>
          <li>O catálogo mostra <b>20 produtos por página</b>; as setas embaixo passam a página.</li>
        </ul>
      </template>

      <!-- disponibilidade --------------------------------------------- -->
      <template v-else-if="id === 'disponivel'">
        <h2>Esgotado, Sem insumo e Restam</h2>
        <p class="lead">O catálogo olha o estoque antes de você vender. Um produto indisponível fica apagado e não entra no pedido.</p>
        <dl class="campos">
          <div><dt>Esgotado</dt><dd>Produto vendido como chega (cerveja, refrigerante) com saldo zero. No combo: quando não há unidades do produto base para 1 combo.</dd></div>
          <div><dt>Sem insumo</dt><dd>Drink ou porção em que algum ingrediente não dá para fazer 1 unidade.</dd></div>
          <div><dt>Sem chopp</dt><dd>O mesmo, quando quem falta é o chopp: o barril na torneira acabou.</dd></div>
          <div><dt>Restam N</dt><dd>Aparece quando sobram 5 ou menos. No drink, quem manda é o ingrediente que acaba primeiro.</dd></div>
        </dl>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Caipirinha: mexa no estoque</p>
            <label v-for="(i, n) in ingredientes" :key="i.nome" class="campo">
              <span class="campo-rotulo">{{ i.nome }}: {{ i.saldo.toLocaleString('pt-BR') }} {{ i.un }} <small>(leva {{ i.porUnidade }} {{ i.un }}{{ i.fator !== 1 ? `, fator ${i.fator.toLocaleString('pt-BR')}` : '' }})</small></span>
              <input v-if="n === 0" v-model.number="cachaca" type="range" min="0" max="1500" step="10" aria-label="Estoque de cachaça" />
              <input v-else-if="n === 1" v-model.number="limao" type="range" min="0" max="2000" step="10" aria-label="Estoque de limão" />
              <input v-else v-model.number="acucar" type="range" min="0" max="1000" step="10" aria-label="Estoque de açúcar" />
            </label>
          </div>
          <div class="controles">
            <p class="resultado" :class="disp.motivo ? 'ruim' : disp.restam <= 5 ? 'alerta' : 'bom'">
              {{ disp.motivo ? 'Sem insumo: o cartão fica apagado' : disp.restam <= 5 ? `Restam ${disp.restam}` : `Saem ${disp.restam} caipirinhas` }}
            </p>
            <ul class="conf">
              <li v-for="i in ingredientes" :key="i.nome" :class="{ limita: i.nome === disp.limitante }">
                <span>{{ i.nome }} <small>{{ i.fator !== 1 ? `${i.porUnidade} × ${i.fator.toLocaleString('pt-BR')} = ${i.porUnidade * i.fator} ${i.un} por drink` : `${i.porUnidade} ${i.un} por drink` }}</small></span>
                <small>dá para</small>
                <b>{{ daPara(i) }}</b>
              </li>
            </ul>
          </div>
        </div>
        <p class="explica">O <b>fator de correção</b> é o que se perde no preparo (casca, aparas). Por isso 90 g de limão não fazem uma caipirinha que leva 80 g: são precisos 100 g brutos.</p>
        <p class="explica ruim">Apareceu Esgotado com o produto na geladeira? O saldo do sistema está errado: dê entrada da compra ou faça a contagem em Estoque.</p>
      </template>

      <!-- pedido ------------------------------------------------------ -->
      <template v-else-if="id === 'pedido'">
        <h2>Pedido atual</h2>
        <dl class="campos">
          <div><dt>− e +</dt><dd>Mudam a quantidade. Chegando a zero, o item sai do pedido.</dd></div>
          <div><dt>Limpar</dt><dd>Tira tudo e começa de novo.</dd></div>
          <div><dt>Subtotal</dt><dd>A soma dos itens pelo preço do cadastro (com os adicionais).</dd></div>
          <div><dt>Desconto e Total</dt><dd>O desconto, para quem tem permissão, e o valor a cobrar, em destaque.</dd></div>
        </dl>
        <p class="destaque-texto">Nada é gravado até o pagamento ser confirmado: dá para montar, mudar e limpar à vontade. O estoque só baixa quando a venda é registrada.</p>
        <p class="explica">No celular, o pedido vira a <b>barra embaixo da tela</b>, com quantos itens e o total. Toque nela para ver o pedido, mudar as quantidades e pagar.</p>
      </template>

      <!-- pagamento --------------------------------------------------- -->
      <template v-else-if="id === 'pagamento'">
        <h2>Receber e dar troco</h2>
        <p class="lead">Clique em <b>Pagamento</b>{{ celular ? ' (no celular, na barra do pedido)' : ' ou use as teclas' }}. A janela mostra o resumo do pedido de um lado e a forma de pagar do outro.</p>
        <dl v-if="!celular" class="teclas">
          <kbd>F5</kbd><span>Dinheiro, com o troco calculado</span>
          <kbd>F6</kbd><span>Cartão: escolha débito ou crédito</span>
          <kbd>F7</kbd><span>Pix</span>
          <kbd>F8</kbd><span>Dividir em várias formas (dentro da janela)</span>
        </dl>
        <div class="demo dupla">
          <div class="controles">
            <label class="campo">
              <span class="campo-rotulo">Total da venda: {{ moeda(totalVenda) }}</span>
              <input v-model.number="totalVenda" type="range" min="5" max="300" step="0.5" aria-label="Total da venda" />
            </label>
            <span class="campo-rotulo">O cliente entregou</span>
            <div class="notas">
              <button type="button" :class="{ ativa: recebido === null }" @click="recebido = null">Valor exato</button>
              <button v-for="n in notas" :key="n" type="button" :class="{ ativa: recebido === n }" @click="recebido = n">{{ moeda(n) }}</button>
            </div>
          </div>
          <div class="controles">
            <p class="resultado" :class="trocoDemo > 0 ? 'bom' : ''">{{ recebido === null ? 'Sem troco: pagou o valor exato' : `Troco ${moeda(trocoDemo)}` }}</p>
            <p class="explica">As notas sugeridas são o próximo valor redondo acima do total. Sem digitar o recebido, o sistema entende que o cliente pagou o valor exato.</p>
          </div>
        </div>
        <p class="explica">No cartão, marcar <b>débito ou crédito</b> importa: o fechamento e o resumo separam os dois para bater com o relatório da maquininha.</p>
      </template>

      <!-- desconto ---------------------------------------------------- -->
      <template v-else-if="id === 'desconto'">
        <h2>Desconto</h2>
        <p class="lead">No pedido, <b>Desconto → Adicionar</b> abre o pagamento já com o campo de desconto. Também dá para adicionar dentro da janela de pagamento.</p>
        <div class="demo dupla">
          <div class="controles">
            <label class="campo">
              <span class="campo-rotulo">Subtotal: {{ moeda(subtotal) }}</span>
              <input v-model.number="subtotal" type="range" min="10" max="500" step="5" aria-label="Subtotal" />
            </label>
            <div class="alterna" role="radiogroup" aria-label="Tipo de desconto">
              <button type="button" role="radio" :aria-checked="tipoDesconto === 'PERCENTUAL'" :class="{ ativa: tipoDesconto === 'PERCENTUAL' }" @click="trocarTipo('PERCENTUAL')">%</button>
              <button type="button" role="radio" :aria-checked="tipoDesconto === 'VALOR'" :class="{ ativa: tipoDesconto === 'VALOR' }" @click="trocarTipo('VALOR')">R$</button>
            </div>
            <label class="campo">
              <span class="campo-rotulo">Desconto digitado: {{ tipoDesconto === 'PERCENTUAL' ? `${descontoDigitado}%` : moeda(descontoDigitado) }}</span>
              <input v-model.number="descontoDigitado" type="range" min="0" :max="tipoDesconto === 'PERCENTUAL' ? 120 : 600" :step="tipoDesconto === 'PERCENTUAL' ? 1 : 5" aria-label="Desconto" />
            </label>
            <div v-if="tipoDesconto === 'PERCENTUAL'" class="notas">
              <button v-for="p in [5, 10, 15, 20]" :key="p" type="button" :class="{ ativa: descontoDigitado === p }" @click="descontoDigitado = p">{{ p }}%</button>
            </div>
          </div>
          <dl class="numeros-demo">
            <div><dt>Subtotal</dt><dd>{{ moeda(subtotal) }}</dd></div>
            <div><dt>− Desconto ({{ pctDesconto.toLocaleString('pt-BR') }}%)</dt><dd>{{ moeda(desconto) }}</dd></div>
            <div class="forte"><dt>= Total a cobrar</dt><dd>{{ moeda(subtotal - desconto) }}</dd></div>
          </dl>
        </div>
        <ul class="pontos">
          <li>Em <b>%</b>: vale sobre o subtotal, no máximo 100%. Em <b>R$</b>: no máximo o subtotal. A conta nunca fica negativa.</li>
          <li>Só aparece para quem tem a permissão de dar desconto, e o sistema confere de novo ao gravar.</li>
          <li>O desconto fica gravado na venda: aparece no resumo do caixa e é descontado do faturamento no Financeiro.</li>
        </ul>
      </template>

      <!-- dividido ---------------------------------------------------- -->
      <template v-else-if="id === 'dividir'">
        <h2>Pagamento dividido</h2>
        <p class="lead">Quando o cliente paga parte numa forma e parte em outra (R$ 50 em dinheiro e o resto no cartão, ou cada amigo pagando a sua parte), use <b>Dividir</b>, tecla <kbd>F8</kbd> na janela de pagamento.</p>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Total: {{ moeda(totalDividido) }}</p>
            <label class="campo">
              <span class="campo-rotulo">Dinheiro: {{ moeda(parteDinheiro) }}</span>
              <input v-model.number="parteDinheiro" type="range" min="0" :max="totalDividido" step="5" aria-label="Parte em dinheiro" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Cartão: {{ moeda(parteCartao) }}</span>
              <input v-model.number="parteCartao" type="range" min="0" :max="totalDividido" step="5" aria-label="Parte no cartão" />
            </label>
            <div class="botoes"><button type="button" class="bt" @click="parteCartao = Math.max(0, totalDividido - parteDinheiro)">Restante no cartão</button></div>
          </div>
          <div class="controles">
            <p class="resultado" :class="faltaDividido === 0 ? 'bom' : faltaDividido < 0 ? 'ruim' : 'alerta'">
              {{ faltaDividido === 0 ? 'Valores conferem: pode confirmar' : faltaDividido > 0 ? `Faltam ${moeda(faltaDividido)}` : `Passou ${moeda(-faltaDividido)}` }}
            </p>
            <p class="explica">O botão de confirmar só libera quando a soma das partes bate <b>no centavo</b> com o total.</p>
          </div>
        </div>
        <ul class="pontos">
          <li>Cada parte tem a forma (e débito ou crédito no cartão) e o valor. <b>Restante</b> completa a parte com o que falta.</li>
          <li>Na divisão, a parte em dinheiro é o valor que fica no caixa. Se o cliente der uma nota maior, o troco dessa parte é feito à parte: o sistema não calcula troco no dividido.</li>
          <li>Vira <b>uma venda só</b>, com várias formas. No caixa e no Financeiro, cada forma entra pelo valor pago nela.</li>
        </ul>
      </template>

      <!-- depois ------------------------------------------------------ -->
      <template v-else-if="id === 'depois'">
        <h2>Ao confirmar a venda</h2>
        <ol class="rotina">
          <li>A venda é gravada com número, hora, quem vendeu e o terminal.</li>
          <li><b>O estoque baixa na hora</b>: produto sai 1 por 1; drink e porção baixam os ingredientes da ficha (com o fator de correção); chopp sai do barril na torneira; combo baixa as unidades do produto base.</li>
          <li>O <b>custo do momento</b> fica gravado em cada item. O lucro da venda continua certo mesmo se o custo mudar depois.</li>
          <li>A <b>comanda de produção</b> vai para a impressora do bar ou da cozinha (pelo centro de custo do produto), e o comprovante é impresso.</li>
          <li>No computador aparece um aviso com o total e o troco. No celular, uma tela com o troco grande e o botão para a próxima venda.</li>
          <li>O resumo do caixa e os selos do catálogo (Esgotado, Restam) se atualizam.</li>
        </ol>
        <p class="destaque-texto">Se der erro (sem internet, por exemplo), nada fica pela metade: a venda não é gravada e o pedido continua na tela para tentar de novo.</p>
      </template>

      <!-- últimas ----------------------------------------------------- -->
      <template v-else-if="id === 'ultimas'">
        <h2>Últimas vendas e cancelamento</h2>
        <p class="lead">O relógio no topo abre as <b>30 vendas mais recentes</b>, separadas por dia, com hora, itens, formas de pagamento e total. Fechamentos de conta também aparecem.</p>
        <ul class="pontos">
          <li>Toque numa venda para ver os itens, os pagamentos, o troco e quem vendeu.</li>
          <li><b>Cancelar venda</b> (só com permissão) pede um motivo, opcional (ex.: lançada errado), e <b>devolve o estoque</b>: os ingredientes voltam e o chopp volta ao barril na torneira.</li>
          <li>A venda cancelada continua na lista, marcada, mas sai do total do caixa, da conferência e do Financeiro.</li>
          <li>Um cancelamento não se desfaz. Se cancelou a venda errada, lance a venda de novo.</li>
        </ul>
      </template>

      <!-- turno ------------------------------------------------------- -->
      <template v-else-if="id === 'turno'">
        <h2>Durante o turno: resumo, sangria e reforço</h2>
        <dl class="campos">
          <div><dt>Ver resumo</dt><dd>Dinheiro esperado na gaveta (com a conta), total vendido, número de vendas, ticket médio, descontos e quanto entrou em cada forma.</dd></div>
          <div><dt>Sangria</dt><dd>Tirar dinheiro da gaveta (levar ao cofre, pagar um entregador). Diminui o dinheiro esperado.</dd></div>
          <div><dt>Reforço</dt><dd>Colocar dinheiro na gaveta (mais troco). Aumenta o dinheiro esperado.</dd></div>
          <div><dt>Motivo</dt><dd>Opcional, mas ajuda a explicar a conferência depois. Fica no resumo com a hora e quem fez.</dd></div>
        </dl>
        <div class="demo dupla">
          <div class="controles">
            <p class="rotulo-demo">Na gaveta agora: {{ moeda(naGaveta) }}</p>
            <div class="alterna" role="radiogroup" aria-label="Tipo de movimento">
              <button type="button" role="radio" :aria-checked="tipoMov === 'SANGRIA'" :class="{ ativa: tipoMov === 'SANGRIA' }" @click="tipoMov = 'SANGRIA'">Sangria</button>
              <button type="button" role="radio" :aria-checked="tipoMov === 'REFORCO'" :class="{ ativa: tipoMov === 'REFORCO' }" @click="tipoMov = 'REFORCO'">Reforço</button>
            </div>
            <label class="campo">
              <span class="campo-rotulo">Valor: {{ moeda(valorMov) }}</span>
              <input v-model.number="valorMov" type="range" min="0" max="1300" step="10" aria-label="Valor do movimento" />
            </label>
            <div class="notas">
              <button v-for="v in [20, 50, 100, 200]" :key="v" type="button" :class="{ ativa: valorMov === v }" @click="valorMov = v">{{ moeda(v).replace(',00', '') }}</button>
            </div>
          </div>
          <div class="controles">
            <p class="resultado" :class="ficaNaGaveta < 0 ? 'ruim' : ''">Fica na gaveta: {{ moeda(ficaNaGaveta) }}</p>
            <p v-if="ficaNaGaveta < 0" class="explica ruim">O valor é maior que o dinheiro esperado na gaveta. A tela avisa assim: confira antes de registrar.</p>
            <p v-else class="explica">Gaveta muito cheia é risco. Uma sangria leva o excesso para o cofre sem bagunçar a conferência.</p>
          </div>
        </div>
      </template>

      <!-- fechar ------------------------------------------------------ -->
      <template v-else-if="id === 'fechar'">
        <h2>Fechar o caixa</h2>
        <p class="lead">No fechamento você confere três coisas. A tela mostra o esperado e o resultado na hora, enquanto você digita.</p>
        <div class="demo dupla">
          <div class="controles">
            <dl class="numeros-demo">
              <div><dt>Troco inicial</dt><dd>{{ moeda(TURNO.troco) }}</dd></div>
              <div><dt>+ Vendas em dinheiro</dt><dd>{{ moeda(TURNO.dinheiro) }}</dd></div>
              <div><dt>− Sangrias</dt><dd>{{ moeda(TURNO.sangrias) }}</dd></div>
              <div><dt>+ Reforços</dt><dd>{{ moeda(TURNO.reforcos) }}</dd></div>
              <div class="forte"><dt>= Dinheiro esperado</dt><dd>{{ moeda(conf.esperado.dinheiro) }}</dd></div>
            </dl>
            <label class="campo">
              <span class="campo-rotulo">Dinheiro contado na gaveta: {{ moeda(contadoDinheiro) }}</span>
              <input v-model.number="contadoDinheiro" type="range" min="1100" max="1200" step="5" aria-label="Dinheiro contado" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Pix no extrato: {{ moeda(contadoPix) }}</span>
              <input v-model.number="contadoPix" type="range" min="880" max="920" step="5" aria-label="Pix conferido" />
            </label>
          </div>
          <div class="controles">
            <ul class="conf">
              <li v-for="l in linhasConf" :key="l.nome">
                <span>{{ l.nome }} <small>esperado {{ moeda(l.esperado) }}</small></span>
                <small>contou {{ moeda(l.contado) }}</small>
                <b :class="classeDif(l.dif)">{{ textoDif(l.dif) }}</b>
              </li>
            </ul>
            <p class="resultado" :class="classeDif(conf.total)">Diferença total: {{ textoDif(conf.total) }}</p>
          </div>
        </div>
        <ul class="pontos">
          <li><b>Dinheiro</b>: conte as notas e moedas da gaveta. <b>Cartão</b>: confira o relatório da maquininha. <b>Pix</b>: confira o extrato do banco.</li>
          <li>Cartão e Pix já vêm preenchidos com o esperado; o dinheiro você digita. <b>Igual ao esperado</b> preenche quando bateu.</li>
          <li><b>Sobra</b> quando contou mais, <b>Falta</b> quando contou menos. Escreva na observação o que aconteceu (ex.: troco dado errado).</li>
          <li>Depois de fechado, o turno vai para <b>Caixas anteriores</b> (últimos 7 dias) e para o Financeiro, na seção Caixa.</li>
        </ul>
      </template>

      <!-- rotina ------------------------------------------------------ -->
      <template v-else>
        <h2>{{ celular ? 'Rotina do turno' : 'Rotina e atalhos' }}</h2>
        <ol class="rotina">
          <li><b>Abrir</b> o caixa com o troco contado.</li>
          <li><b>Vender</b>: monte o pedido, Pagamento, escolha a forma e confirme.</li>
          <li>Gaveta cheia? Faça uma <b>sangria</b> e anote o motivo.</li>
          <li>Errou uma venda? <b>Últimas vendas → Cancelar venda</b> e lance de novo.</li>
          <li>No fim: <b>Fechar caixa</b>, contando a gaveta e conferindo a maquininha e o Pix.</li>
        </ol>
        <dl v-if="!celular" class="teclas">
          <kbd>F2</kbd><span>Buscar produto</span>
          <kbd>Esc</kbd><span>Limpar a busca (ou fechar a janela aberta)</span>
          <kbd>F5</kbd><span>Pagamento em dinheiro</span>
          <kbd>F6</kbd><span>Pagamento no cartão</span>
          <kbd>F7</kbd><span>Pagamento no Pix</span>
          <kbd>F8</kbd><span>Dividir (dentro da janela de pagamento)</span>
        </dl>
        <p class="dica">Este tutorial fica sempre no botão <b>?</b> no topo do Caixa.</p>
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
.campo-rotulo small {
  font-weight: 400;
  color: var(--cor-texto-apagado);
}
.conf li.limita {
  box-shadow: inset 3px 0 0 var(--cor-alerta);
}
kbd {
  padding: 1px 6px;
  border: 1px solid var(--cor-linha);
  border-bottom-width: 2px;
  border-radius: 5px;
  background: var(--cor-painel);
  font: 700 12px/1.3 inherit;
}
</style>
