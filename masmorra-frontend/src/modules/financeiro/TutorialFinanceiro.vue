<script setup lang="ts">
import { computed, ref } from 'vue'
import JanelaTutorial, { type Destaque, type PassoTutorial } from '@/components/comum/JanelaTutorial.vue'
import { moeda } from '@/utils/formatacao'
import { conferencia, demonstrativo, pontoEquilibrio, ritmoMeta, ticketMedio } from './tutorial'

/**
 * Tutorial do Financeiro: o que é cada número, cada gráfico e cada função, com simuladores das contas principais
 * (mesmas regras do backend). "Mostrar na tela" troca de seção quando precisa e aponta o cartão de verdade.
 */
defineProps<{ passo: number }>()
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()

const d = (alvo: string, aba: string, titulo: string, texto: string): Destaque => ({ alvo: `[data-tutorial="${alvo}"]`, aba, titulo, texto })
const PASSOS: PassoTutorial[] = [
  { id: 'periodo', titulo: 'Período e comparação', destaque: { alvo: '[data-tutorial="fin-periodo"]', titulo: 'Período', texto: 'Escolha o período. Todos os números da tela mudam juntos e são comparados com o período anterior do mesmo tamanho.' } },
  { id: 'kpis', titulo: 'Os números do topo', destaque: d('fin-kpis', 'geral', 'Os números do período', 'Faturamento, lucro líquido, margem, ticket médio e vendas, com a seta comparando com o período anterior.') },
  { id: 'dre', titulo: 'Do faturamento ao lucro', destaque: d('fin-cascata', 'geral', 'Para onde foi o dinheiro', 'O faturamento bruto e cada saída até sobrar o resultado, com quanto cada uma representa.') },
  { id: 'dias', titulo: 'Receita e lucro por dia', destaque: d('fin-dias', 'geral', 'Receita e lucro por dia', 'Barras: quanto entrou em cada dia. Linha: quanto sobrou das vendas. Passe o mouse para ver o dia.') },
  { id: 'meta', titulo: 'Meta do mês', destaque: d('fin-meta', 'geral', 'Meta do mês', 'Defina a meta e acompanhe se o mês está no ritmo, quanto falta por dia e a previsão.') },
  { id: 'equilibrio', titulo: 'Ponto de equilíbrio', destaque: d('fin-meta', 'geral', 'Ponto de equilíbrio', 'Quanto o bar precisa faturar no mês para pagar os custos fixos. Fica no fim do cartão da meta.') },
  { id: 'formas', titulo: 'Formas de pagamento', destaque: d('fin-formas', 'geral', 'Formas de pagamento', 'Quanto entrou em dinheiro, cartão e Pix no período.') },
  { id: 'calor', titulo: 'Quando o bar vende', destaque: d('fin-calor', 'vendas', 'Mapa de calor', 'Receita por dia da semana e hora. Quanto mais forte a cor, mais vendeu naquele horário.') },
  { id: 'cardapio', titulo: 'Engenharia de cardápio', destaque: d('fin-matriz', 'vendas', 'Engenharia de cardápio', 'Cada ponto é um item: para a direita vende mais, para cima deixa mais lucro por unidade.') },
  { id: 'abc', titulo: 'Curva ABC e parados', destaque: d('fin-abc', 'vendas', 'Curva ABC', 'Os itens em ordem de receita, separados em A, B e C.') },
  { id: 'contas', titulo: 'Contas a pagar', destaque: d('fin-nova-conta', 'contas', 'Nova conta', 'Lance aluguel, fornecedor, salário. Com vencimento, ela entra na lista a pagar; marcada como mensal, se repete.') },
  { id: 'perdas', titulo: 'Perdas', destaque: d('fin-perdas', 'perdas', 'Perdas do período', 'Quanto custou o que se perdeu, quanto deixou de faturar e quanto a casa consumiu.') },
  { id: 'caixa', titulo: 'Conferência do caixa', destaque: d('fin-caixa', 'caixa', 'Diferença por caixa', 'Cada barra é um fechamento: para cima sobrou dinheiro, para baixo faltou.') },
  { id: 'rotina', titulo: 'Rotina' },
]

const v = (n: number, c = 1) => n.toLocaleString('pt-BR', { maximumFractionDigits: c })

// ------------------------------------------------------------ demonstrativo
const bruto = ref(50000)
const descontos = ref(1000)
const cmv = ref(15000)
const perdas = ref(800)
const casa = ref(400)
const despesas = ref(20000)
const dem = computed(() => demonstrativo(bruto.value, descontos.value, cmv.value, perdas.value, casa.value, despesas.value))
const linhasDre = computed(() => [
  { nome: 'Faturamento bruto', valor: bruto.value, tipo: 'base' },
  { nome: '− Descontos', valor: -descontos.value, tipo: 'saida' },
  { nome: '= Faturamento', valor: dem.value.faturamento, tipo: 'sub' },
  { nome: '− Custo do que foi vendido', valor: -cmv.value, tipo: 'saida' },
  { nome: '= Lucro bruto', valor: dem.value.lucroBruto, tipo: 'sub', nota: `margem bruta ${v(dem.value.margemBruta)}%` },
  { nome: '− Perdas', valor: -perdas.value, tipo: 'saida' },
  { nome: '− Consumo da casa', valor: -casa.value, tipo: 'saida' },
  { nome: '− Despesas pagas', valor: -despesas.value, tipo: 'saida' },
  { nome: '= Lucro líquido (resultado)', valor: dem.value.resultado, tipo: 'fim', nota: `margem líquida ${v(dem.value.margemLiquida)}%` },
])
const vendasDemo = ref(980)

// ------------------------------------------------------------ meta
const meta = ref(60000)
const diaHoje = ref(10)
const realizado = ref(18000)
const rit = computed(() => ritmoMeta(meta.value, realizado.value, diaHoje.value, 30))

// ------------------------------------------------------------ ponto de equilíbrio
const fixos = ref(15000)
const receitaMes = ref(30000)
const margemDemo = ref(68)
const eq = computed(() => pontoEquilibrio(fixos.value, receitaMes.value, receitaMes.value * (1 - margemDemo.value / 100), 0))

// ------------------------------------------------------------ cardápio
const QUADRANTES = [
  { id: 'oportunidade', nome: 'Oportunidades', onde: 'vende pouco · lucra bem', dica: 'Divulgue, ofereça, ponha em destaque no cardápio.', ex: 'Gin tônica' },
  { id: 'destaque', nome: 'Destaques', onde: 'vende muito · lucra bem', dica: 'Mantenha em evidência e nunca deixe faltar.', ex: 'Chopp' },
  { id: 'rever', nome: 'Rever', onde: 'vende pouco · lucra pouco', dica: 'Repense a receita e o preço, ou tire do cardápio.', ex: 'Vinho em taça' },
  { id: 'giro', nome: 'Giro', onde: 'vende muito · lucra pouco', dica: 'Reveja preço ou custo: um pouco a mais aqui rende muito.', ex: 'Long neck' },
] as const
const quadrante = ref<(typeof QUADRANTES)[number]['id']>('destaque')

// ------------------------------------------------------------ caixa
const declarado = ref(1080)
const conf = computed(() => conferencia(200, 1500, 600, 0, declarado.value))
</script>

<template>
  <JanelaTutorial titulo="Como usar o Financeiro" :passos="PASSOS" :passo="passo" @update:passo="(n) => emit('update:passo', n)" @fechar="emit('fechar')" @mostrar="(x) => emit('mostrar', x)">
    <template #default="{ id }">
      <!-- período ------------------------------------------------------ -->
      <template v-if="id === 'periodo'">
        <h2>Período e comparação</h2>
        <p class="lead">Tudo no Financeiro vale para o <b>período escolhido no topo</b>: Hoje, 7 dias, 30 dias, Este mês, Mês passado ou datas que você escolhe. E todo número vem <b>comparado com o período anterior do mesmo tamanho</b>.</p>
        <dl class="campos">
          <div><dt>Hoje</dt><dd>comparado com ontem até a mesma hora</dd></div>
          <div><dt>Este mês</dt><dd>comparado com o mês passado até o mesmo dia (dia 10 com dia 10)</dd></div>
          <div><dt>7 e 30 dias</dt><dd>comparados com os 7 ou 30 dias antes deles</dd></div>
          <div><dt>Datas</dt><dd>comparadas com a mesma quantidade de dias logo antes</dd></div>
        </dl>
        <div class="setas">
          <span class="seta bom">▲ 12%</span><span>melhorou</span>
          <span class="seta ruim">▼ 8%</span><span>piorou</span>
          <span class="seta bom">▼ 5%</span><span>em perdas e descontos, cair é bom (fica verde)</span>
        </div>
        <p class="explica">Nas margens, a comparação é em <b>p.p.</b> (pontos percentuais): margem de 20% que vai para 23% sobe 3 p.p. A tela lembra o período e a seção que você usou por último.</p>
      </template>

      <!-- KPIs --------------------------------------------------------- -->
      <template v-else-if="id === 'kpis'">
        <h2>Os números do topo</h2>
        <p class="lead">Só contam vendas <b>concluídas</b>: venda cancelada não entra em nenhum número.</p>
        <dl class="campos">
          <div><dt>Faturamento</dt><dd>O que os clientes pagaram: soma das vendas depois dos descontos.</dd></div>
          <div><dt>Lucro líquido</dt><dd>O que sobrou depois de tirar o custo do que foi vendido, as perdas, o consumo da casa e as despesas pagas (próximo passo).</dd></div>
          <div><dt>Margem líquida</dt><dd>Lucro líquido ÷ faturamento. De cada R$ 100 vendidos, quanto ficou.</dd></div>
          <div><dt>Ticket médio</dt><dd>Faturamento ÷ número de vendas. Quanto cada cliente (ou mesa) gasta em média.</dd></div>
          <div><dt>Vendas</dt><dd>Quantas vendas foram feitas. Venda dividida em vários pagamentos conta uma vez só.</dd></div>
        </dl>
        <div class="demo demo-linha">
          <label class="campo">
            <span class="campo-rotulo">Vendas no período: {{ vendasDemo }}</span>
            <input v-model.number="vendasDemo" type="range" min="200" max="2000" step="10" aria-label="Número de vendas" />
          </label>
          <p>Faturamento de {{ moeda(dem.faturamento) }} em {{ vendasDemo }} vendas: ticket médio de <b>{{ moeda(ticketMedio(dem.faturamento, vendasDemo)) }}</b>. Mesmo faturamento com menos vendas quer dizer que cada cliente está gastando mais.</p>
        </div>
      </template>

      <!-- demonstrativo -------------------------------------------------- -->
      <template v-else-if="id === 'dre'">
        <h2>Do faturamento ao lucro</h2>
        <p class="lead">O cartão <b>Para onde foi o dinheiro</b> mostra, de cima para baixo, o que sai do faturamento até sobrar o lucro. Mexa nos valores:</p>
        <div class="demo dupla dre-grade">
          <div class="controles">
            <label class="campo"><span class="campo-rotulo">Faturamento bruto: {{ moeda(bruto) }}</span><input v-model.number="bruto" type="range" min="10000" max="100000" step="500" /></label>
            <label class="campo"><span class="campo-rotulo">Descontos: {{ moeda(descontos) }}</span><input v-model.number="descontos" type="range" min="0" max="5000" step="50" /></label>
            <label class="campo"><span class="campo-rotulo">Custo do que foi vendido: {{ moeda(cmv) }}</span><input v-model.number="cmv" type="range" min="0" max="50000" step="250" /></label>
            <label class="campo"><span class="campo-rotulo">Perdas: {{ moeda(perdas) }}</span><input v-model.number="perdas" type="range" min="0" max="5000" step="50" /></label>
            <label class="campo"><span class="campo-rotulo">Despesas pagas: {{ moeda(despesas) }}</span><input v-model.number="despesas" type="range" min="0" max="60000" step="500" /></label>
          </div>
          <ol class="dre">
            <li v-for="l in linhasDre" :key="l.nome" :class="[l.tipo, { neg: l.tipo === 'fim' && l.valor < 0 }]">
              <span>{{ l.nome }}<small v-if="l.nota">{{ l.nota }}</small></span><b>{{ moeda(l.valor) }}</b>
            </li>
          </ol>
        </div>
        <ul class="pontos">
          <li><b>Custo do que foi vendido</b> (CMV): o custo de cada item no momento da venda × a quantidade. Por isso é importante manter o preço de custo dos produtos e as fichas em dia.</li>
          <li><b>Despesas</b> entram quando são <b>pagas</b>, na data do pagamento. Conta lançada e ainda não paga não diminui o lucro.</li>
          <li><b>Consumo da casa</b> são as perdas marcadas como consumo (refeição da equipe): entram no resultado, mas separadas das perdas.</li>
        </ul>
      </template>

      <!-- dias ------------------------------------------------------- -->
      <template v-else-if="id === 'dias'">
        <h2>Receita e lucro por dia</h2>
        <div class="grafico-exemplo" aria-hidden="true">
          <span v-for="(b, i) in [55, 30, 0, 70, 90, 100, 45]" :key="i" class="barra-ex" :style="{ height: `${b}%` }"><i :style="{ bottom: `${b * 0.62}%` }" /></span>
        </div>
        <ul class="pontos">
          <li><b>Barras</b>: a receita de cada dia (o faturamento daquele dia).</li>
          <li><b>Linha</b>: o lucro das vendas do dia = receita − custo do que foi vendido − perdas.</li>
          <li>As <b>despesas não entram no gráfico do dia a dia</b>: o aluguel pago num dia só faria aquele dia parecer um prejuízo enorme. Elas entram no lucro do período, nos números do topo.</li>
          <li>Dia sem movimento aparece como zero, para o tempo não "pular". Passe o mouse (ou toque) numa barra para ver os valores do dia.</li>
        </ul>
      </template>

      <!-- meta ------------------------------------------------------- -->
      <template v-else-if="id === 'meta'">
        <h2>Meta do mês</h2>
        <p class="lead">Em <b>Definir meta</b> você põe quanto quer faturar no mês. O cartão mostra se o mês está no ritmo. Simule (mês de 30 dias):</p>
        <div class="demo dupla">
          <div class="controles">
            <label class="campo"><span class="campo-rotulo">Meta: {{ moeda(meta) }}</span><input v-model.number="meta" type="range" min="10000" max="150000" step="1000" /></label>
            <label class="campo"><span class="campo-rotulo">Hoje é dia {{ diaHoje }}</span><input v-model.number="diaHoje" type="range" min="1" max="30" step="1" /></label>
            <label class="campo"><span class="campo-rotulo">Faturado até agora: {{ moeda(realizado) }}</span><input v-model.number="realizado" type="range" min="0" max="150000" step="500" /></label>
          </div>
          <div class="meta-demo">
            <strong>{{ moeda(realizado) }}</strong>
            <span>de {{ moeda(meta) }} · {{ v(rit.percentual) }}%</span>
            <div class="trilho"><i class="feito" :style="{ width: `${Math.min(rit.percentual, 100)}%` }" /><i class="marca" :style="{ left: `${(diaHoje / 30) * 100}%` }" /></div>
            <p :class="rit.noRitmo ? 'bom' : 'ruim'">{{ rit.noRitmo ? '✓ No ritmo da meta' : `▼ Abaixo do ritmo · precisa de ${moeda(rit.necessarioPorDia ?? 0)} por dia` }}</p>
            <dl class="numeros-demo">
              <div><dt>Esperado até hoje</dt><dd>{{ moeda(rit.esperado) }}</dd></div>
              <div><dt>Média por dia</dt><dd>{{ moeda(rit.media) }}</dd></div>
              <div><dt>Previsão do mês</dt><dd>{{ moeda(rit.previsao) }}</dd></div>
            </dl>
          </div>
        </div>
        <ul class="pontos">
          <li>O <b>tracinho na barra</b> é onde você deveria estar hoje: meta × dias passados ÷ dias do mês.</li>
          <li><b>Precisa por dia</b>: o que falta da meta ÷ os dias que restam, contando hoje.</li>
          <li><b>Previsão</b>: a média por dia até agora × os dias do mês. É o mês se continuar no mesmo ritmo.</li>
        </ul>
      </template>

      <!-- equilíbrio -------------------------------------------------- -->
      <template v-else-if="id === 'equilibrio'">
        <h2>Ponto de equilíbrio</h2>
        <p class="lead">Quanto o bar precisa <b>faturar no mês para pagar os custos fixos</b> (aluguel, salários). Abaixo disso o mês fecha no prejuízo; acima, cada venda é lucro.</p>
        <div class="demo dupla">
          <div class="controles">
            <label class="campo"><span class="campo-rotulo">Custos fixos do mês: {{ moeda(fixos) }}</span><input v-model.number="fixos" type="range" min="1000" max="60000" step="500" /></label>
            <label class="campo"><span class="campo-rotulo">Margem de contribuição: {{ margemDemo }}%</span><input v-model.number="margemDemo" type="range" min="10" max="90" step="1" /></label>
            <label class="campo"><span class="campo-rotulo">Faturado no mês: {{ moeda(receitaMes) }}</span><input v-model.number="receitaMes" type="range" min="0" max="100000" step="500" /></label>
          </div>
          <div class="eq-demo">
            <small>Ponto de equilíbrio</small>
            <strong>{{ eq.ponto === null ? '—' : moeda(eq.ponto) }}</strong>
            <p :class="eq.coberto ? 'bom' : 'ruim'">{{ eq.coberto ? `✓ Custos fixos cobertos: tudo o que entrar agora é lucro` : `Faltam ${moeda(eq.falta ?? 0)} de faturamento para cobrir os custos fixos` }}</p>
          </div>
        </div>
        <ul class="pontos">
          <li><b>Custos fixos</b>: as contas a pagar de categoria <b>Fixo</b> e <b>Salário</b> com vencimento no mês. Sem elas cadastradas, o ponto não aparece.</li>
          <li><b>Margem de contribuição</b>: (faturamento − custo do que foi vendido − perdas) ÷ faturamento. De cada R$ 100 vendidos, quanto sobra para pagar os fixos.</li>
          <li><b>Ponto de equilíbrio</b> = custos fixos ÷ margem de contribuição. Com R$ 15.000 de fixos e margem de 68%, o bar precisa faturar ≈ R$ 22.059 no mês.</li>
        </ul>
      </template>

      <!-- formas ----------------------------------------------------- -->
      <template v-else-if="id === 'formas'">
        <h2>Formas de pagamento</h2>
        <div class="formas-ex">
          <div><i class="f1" style="width: 48%" /><span>Cartão</span><b>48%</b></div>
          <div><i class="f2" style="width: 31%" /><span>Pix</span><b>31%</b></div>
          <div><i class="f3" style="width: 21%" /><span>Dinheiro</span><b>21%</b></div>
        </div>
        <ul class="pontos">
          <li>Quanto entrou por <b>dinheiro, cartão e Pix</b> no período, e a parte de cada um.</li>
          <li>Conta pelos <b>pagamentos</b>: uma venda dividida em cartão e Pix entra metade em cada.</li>
          <li>Serve para planejar troco, conferir o extrato da maquininha e ver quanto paga de taxa de cartão.</li>
        </ul>
      </template>

      <!-- mapa de calor ---------------------------------------------- -->
      <template v-else-if="id === 'calor'">
        <h2>Quando o bar vende</h2>
        <p class="lead">Na seção <b>Vendas</b>, o mapa de calor cruza <b>dia da semana × hora</b>. Cada quadradinho é a receita naquele horário: quanto mais forte a cor, mais vendeu.</p>
        <div class="calor-ex" aria-hidden="true">
          <template v-for="(linha, i) in [[10, 20, 35, 30, 15], [15, 30, 50, 45, 20], [40, 70, 95, 100, 60], [35, 65, 90, 85, 55]]" :key="i">
            <span class="dia-ex">{{ ['Qua', 'Qui', 'Sex', 'Sáb'][i] }}</span>
            <i v-for="(c, j) in linha" :key="j" :style="{ opacity: 0.12 + c / 115 }" />
          </template>
          <span />
          <small v-for="h in ['19h', '21h', '23h', '0h', '2h']" :key="h">{{ h }}</small>
        </div>
        <ul class="pontos">
          <li>As horas seguem a noite do bar: da tarde até a madrugada, com 0h, 1h e 2h <b>depois</b> das 23h. Cada venda fica no dia em que aconteceu: 1h da manhã de sábado aparece na linha de sábado.</li>
          <li>Use para montar a <b>escala</b> (mais gente no pico) e as <b>promoções</b> (happy hour no horário fraco).</li>
          <li>Na mesma seção ficam os números de vendas, incluindo os <b>descontos dados</b>: se subirem, a seta fica vermelha.</li>
        </ul>
      </template>

      <!-- cardápio --------------------------------------------------- -->
      <template v-else-if="id === 'cardapio'">
        <h2>Engenharia de cardápio</h2>
        <p class="lead">Cruza quanto cada item <b>vende</b> com quanto ele <b>deixa de lucro por unidade</b> (preço − custo). Cada item cai num dos quatro grupos. Toque num grupo:</p>
        <div class="matriz">
          <span class="eixo-y">lucro por unidade ↑</span>
          <div class="quadros">
            <button v-for="q in QUADRANTES" :key="q.id" type="button" :class="[q.id, { ativo: quadrante === q.id }]" @click="quadrante = q.id">
              <b>{{ q.nome }}</b><small>{{ q.onde }}</small>
            </button>
          </div>
          <span class="eixo-x">vende mais →</span>
        </div>
        <p class="destaque-texto"><b>{{ QUADRANTES.find((q) => q.id === quadrante)!.nome }}</b> (ex.: {{ QUADRANTES.find((q) => q.id === quadrante)!.ex }}): {{ QUADRANTES.find((q) => q.id === quadrante)!.dica }}</p>
        <ul class="pontos">
          <li><b>Vende muito</b> = vendeu pelo menos 70% da média de unidades dos itens do período.</li>
          <li><b>Lucra bem</b> = lucro por unidade acima do lucro médio por unidade (ponderado pelo que vendeu).</li>
          <li>Depende do custo cadastrado: item com custo zerado parece lucrar 100% do preço.</li>
        </ul>
      </template>

      <!-- abc -------------------------------------------------------- -->
      <template v-else-if="id === 'abc'">
        <h2>Curva ABC, categorias e parados</h2>
        <dl class="campos">
          <div><dt>Curva A</dt><dd>Os poucos itens que fazem os primeiros <b>80%</b> da receita. Nunca podem faltar: estoque, compra e preço com atenção.</dd></div>
          <div><dt>Curva B</dt><dd>Os que levam a receita de 80% a <b>95%</b>. Importantes, mas sem urgência.</dd></div>
          <div><dt>Curva C</dt><dd>Os últimos <b>5%</b> da receita, quase sempre muitos itens. Candidatos a sair do cardápio ou ter menos estoque.</dd></div>
          <div><dt>Parados no estoque</dt><dd>Têm estoque e <b>não venderam nada</b> no período: é dinheiro parado na prateleira. Faça promoção ou pare de comprar.</dd></div>
        </dl>
        <p class="explica"><b>Por categoria</b> mostra a receita de cada categoria do cardápio no período, para ver o peso de cada uma (bebidas × cozinha, por exemplo).</p>
      </template>

      <!-- contas ----------------------------------------------------- -->
      <template v-else-if="id === 'contas'">
        <h2>Contas a pagar</h2>
        <dl class="campos">
          <div><dt>Vencidas</dt><dd>Pendentes com vencimento antes de hoje. Aparecem com um número na aba e um aviso na Visão geral.</dd></div>
          <div><dt>Vencem em 7 dias</dt><dd>De hoje até daqui a uma semana, para não ser pego de surpresa.</dd></div>
          <div><dt>Total a pagar</dt><dd>Tudo o que está pendente, vencido ou não.</dd></div>
          <div><dt>Pago no período</dt><dd>O que foi pago nas datas escolhidas. É isso que entra como despesa no lucro.</dd></div>
        </dl>
        <ul class="pontos">
          <li><b>Nova conta</b>: descrição, categoria (Fixo, Variável, Salário, Outro), valor e vencimento. Pode lançar já paga.</li>
          <li><b>Repetir todo mês</b>: ao pagar, a conta do mês seguinte já entra na lista (aluguel, internet, salários).</li>
          <li><b>Pagar</b> registra o pagamento. Errou? <b>Desfazer pagamento</b> volta a conta para a lista.</li>
          <li>As categorias <b>Fixo</b> e <b>Salário</b> formam os custos fixos do ponto de equilíbrio.</li>
        </ul>
      </template>

      <!-- perdas ----------------------------------------------------- -->
      <template v-else-if="id === 'perdas'">
        <h2>Perdas</h2>
        <dl class="campos">
          <div><dt>Custo das perdas</dt><dd>Quanto custou o que quebrou, venceu, estragou ou não foi pago (pelo custo do produto). Se subir, a seta fica vermelha.</dd></div>
          <div><dt>Deixou de faturar</dt><dd>Quanto esses itens renderiam se tivessem sido vendidos pelo preço de venda.</dd></div>
          <div><dt>Sobre o faturamento</dt><dd>Custo das perdas ÷ faturamento do período, em %.</dd></div>
          <div><dt>Consumo da casa</dt><dd>O que a equipe consumiu (tipos marcados como consumo da casa). Aparece à parte, fora do prejuízo.</dd></div>
        </dl>
        <p class="explica">Abaixo ficam as perdas <b>por motivo</b> (quanto custou cada tipo), os <b>produtos que mais perdem</b> e a lista de <b>ocorrências</b>, com quem lançou e quando.</p>
      </template>

      <!-- caixa ------------------------------------------------------ -->
      <template v-else-if="id === 'caixa'">
        <h2>Conferência do caixa</h2>
        <p class="lead">No fechamento, o operador declara quanto tem em dinheiro, cartão e Pix. O sistema compara com o <b>esperado</b>. Simule a gaveta:</p>
        <div class="demo dupla">
          <dl class="numeros-demo">
            <div><dt>Troco inicial</dt><dd>{{ moeda(200) }}</dd></div>
            <div><dt>+ Vendas em dinheiro</dt><dd>{{ moeda(1500) }}</dd></div>
            <div><dt>− Sangrias</dt><dd>{{ moeda(600) }}</dd></div>
            <div><dt>+ Reforços</dt><dd>{{ moeda(0) }}</dd></div>
            <div class="forte"><dt>= Esperado na gaveta</dt><dd>{{ moeda(conf.esperado) }}</dd></div>
          </dl>
          <div class="controles">
            <label class="campo"><span class="campo-rotulo">Operador contou: {{ moeda(declarado) }}</span><input v-model.number="declarado" type="range" min="1000" max="1200" step="5" /></label>
            <p class="resultado-caixa" :class="conf.diferenca < 0 ? 'ruim' : conf.diferenca > 0 ? 'sobra' : 'bom'">{{ conf.diferenca === 0 ? '✓ Bateu certinho' : conf.diferenca < 0 ? `▼ Faltaram ${moeda(-conf.diferenca)}` : `▲ Sobraram ${moeda(conf.diferenca)}` }}</p>
          </div>
        </div>
        <ul class="pontos">
          <li>Cartão e Pix esperados = as vendas daquela forma no turno. A <b>diferença</b> do caixa soma as três formas.</li>
          <li>O gráfico <b>Diferença por caixa</b> mostra cada fechamento: barra para cima sobrou, para baixo faltou.</li>
          <li><b>Saldo da conferência</b> soma as diferenças; <b>Caixas com diferença</b> conta quantos não bateram; <b>A receber em contas</b> é o consumo lançado em contas que ainda estão abertas.</li>
        </ul>
      </template>

      <!-- rotina ----------------------------------------------------- -->
      <template v-else>
        <h2>Rotina</h2>
        <ol class="rotina">
          <li><b>Todo dia</b>: Caixa, para ver se o fechamento de ontem bateu.</li>
          <li><b>Toda semana</b>: Contas a pagar (o que vence nos próximos 7 dias) e Perdas.</li>
          <li><b>Todo mês</b>: Visão geral em Este mês (meta e ponto de equilíbrio) e Vendas em 30 dias (cardápio, curva ABC e parados).</li>
          <li>No começo do mês: Mês passado, para fechar o resultado e definir a meta nova.</li>
        </ol>
        <p class="dica">Este tutorial fica sempre no botão <b>?</b> no topo do Financeiro.</p>
      </template>
    </template>
  </JanelaTutorial>
</template>

<style scoped src="@/components/comum/tutorial.css"></style>
<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped>
.dupla {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  align-items: start;
  gap: 20px;
}
.controles {
  display: grid;
  gap: 10px;
}
.setas {
  display: grid;
  grid-template-columns: auto 1fr;
  align-items: center;
  gap: 8px 12px;
  font-size: 14px;
}
.seta {
  justify-self: start;
  padding: 2px 10px;
  border-radius: 999px;
  font-weight: 700;
  font-size: 13px;
}
.seta.bom,
.bom {
  color: var(--cor-sucesso);
}
.seta.bom {
  background: color-mix(in srgb, var(--cor-sucesso) 14%, transparent);
}
.seta.ruim,
.ruim {
  color: var(--cor-perigo);
}
.seta.ruim {
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
}
.sobra {
  color: var(--cor-info);
}
.dre {
  display: grid;
  gap: 2px;
  margin: 0;
  padding: 0;
  list-style: none;
  font-size: 14px;
}
.dre li {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 10px;
  border-radius: 8px;
}
.dre li span {
  display: grid;
  min-width: 0;
}
.dre li b {
  flex: none;
  white-space: nowrap;
}
.dre-grade {
  grid-template-columns: minmax(0, 0.8fr) minmax(0, 1.2fr);
}
.dre small {
  font-size: 11.5px;
  color: var(--cor-texto-apagado);
}
.dre .saida {
  color: var(--cor-texto-apagado);
}
.dre .sub {
  background: var(--cor-painel);
  font-weight: 600;
}
.dre .fim {
  background: color-mix(in srgb, var(--cor-sucesso) 14%, transparent);
  color: var(--cor-sucesso);
  font-weight: 700;
}
.dre .fim.neg {
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
  color: var(--cor-perigo);
}
.grafico-exemplo {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  height: 120px;
  padding: 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel-2);
}
.barra-ex {
  position: relative;
  flex: 1;
  min-height: 2px;
  border-radius: 4px 4px 0 0;
  background: color-mix(in srgb, var(--viz-1) 55%, transparent);
}
.barra-ex i {
  position: absolute;
  left: 50%;
  width: 9px;
  height: 9px;
  margin: 0 0 -4px -4px;
  border-radius: 50%;
  background: var(--cor-sucesso);
  box-shadow: 0 0 0 2px var(--cor-painel-2);
}
.meta-demo,
.eq-demo {
  display: grid;
  gap: 8px;
  padding: 14px;
  border-radius: 12px;
  background: var(--cor-painel);
}
.meta-demo strong,
.eq-demo strong {
  font-size: 24px;
}
.meta-demo > span,
.eq-demo small {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.meta-demo p,
.eq-demo p {
  margin: 0;
  font-size: 14px;
  font-weight: 600;
}
.trilho {
  position: relative;
  height: 10px;
  border-radius: 999px;
  background: var(--cor-painel-2);
}
.trilho .feito {
  position: absolute;
  inset: 0 auto 0 0;
  border-radius: 999px;
  background: var(--cor-chopp);
}
.trilho .marca {
  position: absolute;
  top: -4px;
  width: 2px;
  height: 18px;
  background: var(--cor-texto);
}
.formas-ex {
  display: grid;
  gap: 8px;
  padding: 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel-2);
}
.formas-ex div {
  display: grid;
  grid-template-columns: 200px 80px auto;
  align-items: center;
  gap: 10px;
  font-size: 14px;
}
.formas-ex i {
  display: block;
  height: 12px;
  border-radius: 4px;
}
.f1 {
  background: var(--viz-2);
}
.f2 {
  background: var(--viz-3);
}
.f3 {
  background: var(--viz-1);
}
.calor-ex {
  display: grid;
  grid-template-columns: 40px repeat(5, minmax(0, 1fr));
  gap: 4px;
  padding: 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 14px;
  background: var(--cor-painel-2);
  font-size: 12px;
}
.calor-ex i {
  height: 26px;
  border-radius: 5px;
  background: var(--viz-1);
}
.calor-ex small {
  text-align: center;
  color: var(--cor-texto-apagado);
}
.dia-ex {
  align-self: center;
  color: var(--cor-texto-apagado);
}
.matriz {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  grid-template-areas: 'y q' '. x';
  gap: 6px 10px;
}
.eixo-y {
  grid-area: y;
  align-self: center;
  writing-mode: vertical-rl;
  transform: rotate(180deg);
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.eixo-x {
  grid-area: x;
  justify-self: end;
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.quadros {
  grid-area: q;
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 6px;
}
.quadros button {
  display: grid;
  gap: 2px;
  min-height: 64px;
  padding: 10px 12px;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  text-align: left;
  cursor: pointer;
}
.quadros small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.quadros .ativo {
  border-color: var(--cor-chopp);
  box-shadow: inset 0 0 0 1px var(--cor-chopp);
}
.resultado-caixa {
  margin: 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--cor-painel);
  font-size: 15px;
  font-weight: 700;
}
@media (max-width: 760px) {
  .dupla {
    grid-template-columns: minmax(0, 1fr);
  }
  .formas-ex div {
    grid-template-columns: minmax(0, 1fr) 70px auto;
  }
}
</style>
