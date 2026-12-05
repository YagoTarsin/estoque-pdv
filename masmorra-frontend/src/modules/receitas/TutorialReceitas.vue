<script setup lang="ts">
import { computed, ref } from 'vue'
import JanelaTutorial, { type Destaque, type PassoTutorial } from '@/components/comum/JanelaTutorial.vue'
import { moeda } from '@/utils/formatacao'
import { bruta, desvio, margem, podeFazer, producao } from './tutorial'

/**
 * Tutorial de Drinks e porções, no mesmo formato do tutorial do chopp: passos curtos, cada um com uma demonstração
 * que dá para mexer, e "Mostrar na tela" apontando o botão de verdade (trocando de aba quando precisa).
 */
defineProps<{ passo: number }>()
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()

const PASSOS: PassoTutorial[] = [
  { id: 'inicio', titulo: 'Como funciona' },
  {
    id: 'liquido', titulo: 'O que vai em cada um',
    destaque: { alvo: '[data-tutorial="receita"]', aba: 'PORCAO', titulo: 'A receita', texto: 'Cada porção e drink mostra o que vai nele em kg e L e, quando há fator de correção, quanto sai do estoque de verdade.' },
  },
  {
    id: 'dapara', titulo: 'Quantas dá para fazer',
    destaque: { alvo: '[data-tutorial="estado"]', aba: 'PORCAO', titulo: 'Quantas dá para fazer', texto: 'Contado pelo ingrediente que acaba primeiro. Laranja: só dá para 5 ou menos. Vermelho: falta ingrediente.' },
  },
  {
    id: 'cadastro', titulo: 'Cadastrar a receita',
    destaque: { alvo: '[data-tutorial="nova"]', titulo: 'Nova receita', texto: 'Cadastre aqui o drink, a porção ou o pré-preparo. Para editar, é só tocar no cartão.' },
  },
  {
    id: 'adicionais', titulo: 'Adicionais',
    destaque: { alvo: '[data-tutorial="adicionais"]', titulo: 'Adicionais', texto: 'Bacon extra, Cheddar, Dose dupla, Sem gelo: cadastre aqui o preço e o que cada um tira do estoque.' },
  },
  {
    id: 'preparo', titulo: 'Pré-preparo e produção',
    destaque: { alvo: '[data-tutorial="aba-PREPARO"]', titulo: 'Pré-preparos', texto: 'Molho da casa, xarope, carne porcionada: o que a cozinha faz antes e as porções usam. Produza aqui.' },
  },
  {
    id: 'entrada', titulo: 'Compra, embalagem e validade',
    destaque: { alvo: '[data-tutorial="aba-INGREDIENTES"]', titulo: 'Ingredientes', texto: 'Saldo em kg e L, entrada pela embalagem, o que vence primeiro e o descarte do vencido.' },
  },
  {
    id: 'desvio', titulo: 'Teórico × real',
    destaque: { alvo: '[data-tutorial="aba-CONSUMO"]', titulo: 'Teórico × real', texto: 'Quanto as fichas dizem que saiu, as perdas lançadas e o que a contagem achou a menos, em kg e em reais.' },
  },
  { id: 'caixa', titulo: 'No Caixa' },
  { id: 'fim', titulo: 'Rotina do dia a dia' },
]

const v = (n: number, casas = 2) => n.toLocaleString('pt-BR', { minimumFractionDigits: 0, maximumFractionDigits: casas })
const kg = (g: number) => `${v(g / 1000, 3)} kg`
const L = (ml: number) => `${v(ml / 1000, 3)} L`

// ------------------------------------------------------------ 2: líquido x bruto
const liquida = ref(400)
const fator = ref(1.18)
const saiDoEstoque = computed(() => bruta(liquida.value, fator.value))

// ------------------------------------------------------------ 3: quantas dá para fazer
const estBatata = ref(12000)
const estOleo = ref(9000)
const estMolho = ref(600)
const itensDemo = computed(() => [
  { nome: 'Batata in natura', saldo: estBatata.value, liquida: 400, fator: 1.18, un: 'g' },
  { nome: 'Óleo de soja', saldo: estOleo.value, liquida: 60, fator: 1, un: 'ml' },
  { nome: 'Molho da casa', saldo: estMolho.value, liquida: 40, fator: 1, un: 'ml' },
])
const fazer = computed(() => podeFazer(itensDemo.value))
const tomFazer = computed(() => (fazer.value.n <= 0 ? 'perigo' : fazer.value.n <= 5 ? 'alerta' : 'ok'))

// ------------------------------------------------------------ 4: margem
const preco = ref(32)
const custoPorcao = 4.45
const margemDemo = computed(() => margem(preco.value, custoPorcao))

// ------------------------------------------------------------ 5: adicionais
const ADICIONAIS = [
  { id: 'bacon', nome: 'Bacon extra', preco: 9, tira: '80 g de bacon' },
  { id: 'cheddar', nome: 'Cheddar', preco: 7, tira: '60 g de cheddar' },
  { id: 'sem', nome: 'Sem sal', preco: 0, tira: 'nada (só avisa a cozinha)' },
]
const marcados = ref<string[]>(['bacon'])
function alternar(id: string) {
  marcados.value = marcados.value.includes(id) ? marcados.value.filter((m) => m !== id) : [...marcados.value, id]
}
const escolhidos = computed(() => ADICIONAIS.filter((a) => marcados.value.includes(a.id)))
const precoFinal = computed(() => 32 + escolhidos.value.reduce((s, a) => s + a.preco, 0))
const nomeFinal = computed(() => (escolhidos.value.length ? `Batata Frita (${escolhidos.value.map((a) => `+ ${a.nome}`).join(', ')})` : 'Batata Frita'))

// ------------------------------------------------------------ 6: produção
const receitas = ref(2)
const rendeu = ref(1800)
const prod = computed(() => producao(receitas.value, 1000, Math.min(rendeu.value, receitas.value * 1200), 15.04))

// ------------------------------------------------------------ 7: entrada pela embalagem
const sacos = ref(2)
const precoSaco = ref(35)

// ------------------------------------------------------------ 8: desvio
const contado = ref(12000)
const dv = computed(() => desvio(20000, 7080, 300, contado.value))
const custoKgBatata = 7
</script>

<template>
  <JanelaTutorial titulo="Como usar drinks e porções" :passos="PASSOS" :passo="passo" @update:passo="(n) => emit('update:passo', n)" @fechar="emit('fechar')" @mostrar="(d) => emit('mostrar', d)">
    <template #default="{ id }">
      <!-- 1 ---------------------------------------------------------------- -->
      <template v-if="id === 'inicio'">
        <h2>Drinks e porções controlados pelos ingredientes</h2>
        <p class="lead">Cada drink e cada porção tem uma ficha: o que vai nele, em kg e L. Quando você vende no Caixa, o estoque de cada ingrediente baixa sozinho, e no fim dá para comparar o que deveria ter saído com o que saiu de verdade.</p>
        <div class="tres">
          <div><b>1. Cadastra</b><span>a receita com os ingredientes e quanto vai de cada um.</span></div>
          <div><b>2. Vende</b><span>no Caixa: cada venda baixa os ingredientes (e os adicionais escolhidos).</span></div>
          <div><b>3. Confere</b><span>na contagem: o que faltou além das fichas é desperdício.</span></div>
        </div>
        <p class="dica">Use as setas do teclado ou os botões abaixo para avançar. Nos passos com <b>Mostrar na tela</b>, o tutorial aponta o botão de verdade.</p>
      </template>

      <!-- 2 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'liquido'">
        <h2>O que vai em cada um: líquido e bruto</h2>
        <p class="lead">Na ficha você põe o que vai <b>no prato</b>, já limpo. Mas da batata se tira a casca, da carne as aparas: sai mais do estoque do que chega ao prato. Essa diferença é o <b>fator de correção</b>.</p>
        <div class="demo dupla">
          <div class="controles">
            <label class="campo">
              <span class="campo-rotulo">Vai no prato: {{ kg(liquida) }}</span>
              <input v-model.number="liquida" type="range" min="50" max="800" step="10" aria-label="Quantidade no prato em gramas" />
            </label>
            <label class="campo">
              <span class="campo-rotulo">Fator de correção: {{ v(fator) }}</span>
              <input v-model.number="fator" type="range" min="1" max="1.6" step="0.01" aria-label="Fator de correção" />
            </label>
          </div>
          <div class="conta">
            <div class="caixa-prato"><small>No prato</small><b>{{ kg(liquida) }}</b></div>
            <span class="vezes">× {{ v(fator) }} =</span>
            <div class="caixa-estoque"><small>Sai do estoque</small><b>{{ kg(saiDoEstoque) }}</b></div>
          </div>
        </div>
        <p class="explica">Fatores comuns: batata com casca 1,18 · cebola 1,10 · contra-filé 1,25 · alho 1,15 · bebidas e ingredientes prontos 1. Cadastre o fator padrão no ingrediente ("Como compra") e ele entra sozinho em toda receita nova.</p>
      </template>

      <!-- 3 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'dapara'">
        <h2>Quantas dá para fazer</h2>
        <p class="lead">Com o estoque de cada ingrediente, o sistema conta quantas porções saem. Quem manda é o ingrediente que <b>acaba primeiro</b>. Mexa no estoque:</p>
        <div class="demo">
          <div class="estoques">
            <label v-for="(i, n) in itensDemo" :key="i.nome" class="campo" :class="{ limita: fazer.limitante === i.nome }">
              <span class="campo-rotulo">{{ i.nome }}: {{ i.un === 'g' ? kg(i.saldo) : L(i.saldo) }} <i>· usa {{ i.un === 'g' ? kg(bruta(i.liquida, i.fator)) : L(i.liquida) }} por porção</i></span>
              <input v-if="n === 0" v-model.number="estBatata" type="range" min="0" max="15000" step="100" :aria-label="`Estoque de ${i.nome}`" />
              <input v-else-if="n === 1" v-model.number="estOleo" type="range" min="0" max="10000" step="100" :aria-label="`Estoque de ${i.nome}`" />
              <input v-else v-model.number="estMolho" type="range" min="0" max="1500" step="20" :aria-label="`Estoque de ${i.nome}`" />
            </label>
          </div>
          <div class="resultado-fazer">
            <span class="chip" :class="tomFazer">{{ fazer.n <= 0 ? `Falta ${fazer.limitante}` : fazer.n <= 5 ? `Só dá para ${fazer.n}` : `Dá para ${fazer.n}` }}</span>
            <span v-if="fazer.n > 0" class="explica">O {{ fazer.limitante?.toLowerCase() }} acaba primeiro.</span>
          </div>
        </div>
        <p class="explica">No Caixa, quando restam 5 ou menos, o card do produto mostra <b>Restam 3</b>. Quando falta ingrediente, o produto fica indisponível.</p>
      </template>

      <!-- 4 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'cadastro'">
        <h2>Cadastrar a receita</h2>
        <p class="lead">Em <b>Nova receita</b> você escolhe se é drink, porção ou pré-preparo e preenche:</p>
        <dl class="campos">
          <div><dt>Nome, preço e categoria</dt><dd>Como aparece no Caixa. A categoria decide em que aba do Caixa ela fica.</dd></div>
          <div><dt>Ingredientes</dt><dd>Cada um com a quantidade no prato (kg, L ou un) e o fator de correção. Ao lado aparece quanto sai do estoque.</dd></div>
          <div><dt>Adicionais</dt><dd>Quais adicionais podem ser escolhidos nessa receita.</dd></div>
          <div><dt>Resumo ao vivo</dt><dd>Custo pelos ingredientes, margem e quantas dá para fazer, mudando enquanto você digita.</dd></div>
        </dl>
        <div class="demo demo-linha">
          <label class="campo">
            <span class="campo-rotulo">Preço de venda: {{ moeda(preco) }} <i>(custo pelos ingredientes: {{ moeda(custoPorcao) }})</i></span>
            <input v-model.number="preco" type="range" min="5" max="60" step="1" aria-label="Preço de venda" />
          </label>
          <p>Margem: <b :class="{ baixa: (margemDemo ?? 0) < 60 }">{{ margemDemo === null ? '—' : `${v(margemDemo, 1)}%` }}</b>. <template v-if="(margemDemo ?? 0) < 60">Abaixo de 60% a margem aparece em laranja: confira o preço ou as quantidades.</template><template v-else>O custo vem do preço médio de compra de cada ingrediente, então muda sozinho quando o fornecedor sobe o preço.</template></p>
        </div>
      </template>

      <!-- 5 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'adicionais'">
        <h2>Adicionais</h2>
        <p class="lead">Adicional é o que o cliente pede a mais: tem preço e tira ingrediente do estoque. No Caixa, ao tocar num produto com adicionais, abre a escolha. Experimente:</p>
        <div class="demo dupla">
          <div class="opcoes" role="group" aria-label="Adicionais">
            <label v-for="a in ADICIONAIS" :key="a.id" class="opcao" :class="{ marcado: marcados.includes(a.id) }">
              <input type="checkbox" :checked="marcados.includes(a.id)" @change="alternar(a.id)" />
              <span>{{ a.nome }}</span>
              <small>{{ a.preco ? `+ ${moeda(a.preco)}` : 'grátis' }}</small>
            </label>
          </div>
          <div class="pedido">
            <small>Vai para o pedido</small>
            <b>{{ nomeFinal }}</b>
            <span class="preco">{{ moeda(precoFinal) }}</span>
            <small v-if="escolhidos.length">Tira do estoque, além da porção: {{ escolhidos.map((a) => a.tira).join(' + ') }}</small>
          </div>
        </div>
        <p class="explica">O mesmo item com adicionais diferentes vira linhas separadas no pedido e na conta. Se a venda for cancelada, os ingredientes dos adicionais voltam junto.</p>
      </template>

      <!-- 6 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'preparo'">
        <h2>Pré-preparo e produção</h2>
        <p class="lead">Molho, xarope, carne porcionada: a cozinha faz antes, e as porções usam. O pré-preparo tem receita e estoque próprios. Ao <b>Produzir</b>, saem os ingredientes e entra o pronto.</p>
        <div class="demo dupla">
          <div class="controles">
            <div class="campo">
              <span class="campo-rotulo">Molho da casa: quantas receitas (1 receita rende 1 L)</span>
              <div class="passo">
                <button type="button" aria-label="Menos" :disabled="receitas <= 1" @click="receitas--; rendeu = Math.min(rendeu, receitas * 1200)">−</button>
                <output>{{ receitas }}</output>
                <button type="button" aria-label="Mais" :disabled="receitas >= 4" @click="receitas++">+</button>
              </div>
            </div>
            <label class="campo">
              <span class="campo-rotulo">Rendeu de verdade: {{ L(Math.min(rendeu, receitas * 1200)) }}</span>
              <input v-model.number="rendeu" type="range" min="0" :max="receitas * 1200" step="50" aria-label="Quanto rendeu" />
            </label>
          </div>
          <dl class="numeros-demo">
            <div><dt>Saem do estoque</dt><dd>{{ kg(700 * receitas) }} de maionese, {{ kg(34.5 * receitas) }} de alho</dd></div>
            <div><dt>Previsto</dt><dd>{{ L(prod.previsto) }}</dd></div>
            <div><dt>Rendimento</dt><dd :class="{ ruim: (prod.rendimento ?? 100) < 90 }">{{ prod.rendimento === null ? '—' : `${v(prod.rendimento, 1)}%` }}</dd></div>
            <div><dt>Custo da produção</dt><dd>{{ moeda(prod.custoTotal) }}</dd></div>
            <div class="forte"><dt>Custo do litro pronto</dt><dd>{{ moeda(prod.custoUnidade * 1000) }}</dd></div>
          </dl>
        </div>
        <p class="explica">Rendeu menos que o previsto? O custo de cada litro sobe, e as porções que usam o molho ficam com o custo real. A produção também cria um lote com validade (o molho dura 3 dias).</p>
      </template>

      <!-- 7 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'entrada'">
        <h2>Compra, embalagem e validade</h2>
        <p class="lead">Na aba <b>Ingredientes</b>, a entrada é como você compra: em sacos, garrafas, pacotes. O sistema converte para kg e L.</p>
        <div class="demo dupla">
          <div class="controles">
            <div class="campo">
              <span class="campo-rotulo">Chegaram sacos de batata (5 kg)</span>
              <div class="passo">
                <button type="button" aria-label="Menos" :disabled="sacos <= 1" @click="sacos--">−</button>
                <output>{{ sacos }}</output>
                <button type="button" aria-label="Mais" @click="sacos++">+</button>
              </div>
            </div>
            <label class="campo">
              <span class="campo-rotulo">Preço de cada saco: {{ moeda(precoSaco) }}</span>
              <input v-model.number="precoSaco" type="range" min="10" max="80" step="1" aria-label="Preço do saco" />
            </label>
          </div>
          <dl class="numeros-demo">
            <div><dt>Entram</dt><dd>{{ kg(sacos * 5000) }}</dd></div>
            <div><dt>Total da compra</dt><dd>{{ moeda(sacos * precoSaco) }}</dd></div>
            <div class="forte"><dt>Custo do kg</dt><dd>{{ moeda(precoSaco / 5) }}</dd></div>
          </dl>
        </div>
        <div class="lotes-demo">
          <span class="lote perigo">vencido 03/12 · 0,5 kg <em>Descartar</em></span>
          <span class="lote alerta">vence amanhã · 1 kg <em>Descartar</em></span>
          <span class="lote">vence 24/12 · 1,8 kg</span>
        </div>
        <p class="explica">Com validade na entrada, cada compra vira um lote. Quem entrou primeiro sai primeiro, e o que vence nos próximos 2 dias aparece em laranja. <b>Descartar</b> tira o vencido do estoque e lança como perda "Produto vencido".</p>
      </template>

      <!-- 8 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'desvio'">
        <h2>Teórico × real</h2>
        <p class="lead">O sistema sabe quanto <b>deveria</b> ter de cada ingrediente. Quando você faz a contagem do estoque, a diferença é o desvio: porção servida maior, sobra jogada fora sem lançar, consumo sem registro.</p>
        <div class="demo dupla">
          <dl class="numeros-demo">
            <div><dt>Entrou (compras)</dt><dd>20 kg</dd></div>
            <div><dt>Saiu pelas fichas (vendas)</dt><dd>− {{ kg(7080) }}</dd></div>
            <div><dt>Perdas lançadas</dt><dd>− {{ kg(300) }}</dd></div>
            <div><dt>Deveria ter</dt><dd>{{ kg(dv.esperado) }}</dd></div>
          </dl>
          <div class="controles">
            <label class="campo">
              <span class="campo-rotulo">A contagem achou: {{ kg(contado) }}</span>
              <input v-model.number="contado" type="range" min="10500" max="13000" step="20" aria-label="Quanto a contagem achou" />
            </label>
            <p class="resultado-desvio" :class="{ ruim: dv.desvio > 0 }">
              <template v-if="dv.desvio > 0">Faltou <b>{{ kg(dv.desvio) }}</b> ({{ v(dv.pct ?? 0, 1) }}% do que saiu pelas fichas) · <b>{{ moeda((dv.desvio / 1000) * custoKgBatata) }}</b> perdidos</template>
              <template v-else-if="dv.desvio < 0">Sobrou {{ kg(-dv.desvio) }}: porção servida abaixo da ficha ou entrada não lançada.</template>
              <template v-else>Bateu certinho com as fichas.</template>
            </p>
          </div>
        </div>
        <p class="explica">Na aba <b>Teórico × real</b> isso aparece por ingrediente e em reais, para 7, 30 ou 90 dias. Um desvio de até uns 3% é comum. Acima disso, vale conferir como as porções estão sendo servidas.</p>
      </template>

      <!-- 9 ---------------------------------------------------------------- -->
      <template v-else-if="id === 'caixa'">
        <h2>No Caixa</h2>
        <div class="demo caixa-demo">
          <div class="card-demo">
            <span class="foto-demo" aria-hidden="true"><span class="restam">Restam 3</span></span>
            <b>Batata Frita da Casa</b>
            <span>R$ 32,00</span>
          </div>
          <ul class="pontos">
            <li><b>Restam N</b> no card: só dá para fazer poucas com o estoque de agora.</li>
            <li><b>Sem insumo</b>: falta ingrediente, e o produto não vende até a entrada.</li>
            <li>Produto com adicionais abre a escolha antes de ir para o pedido, e o adicional aparece numa linha abaixo do nome.</li>
            <li>Na conta (garçom) funciona igual: cada item lançado baixa os ingredientes; removido, devolve.</li>
          </ul>
        </div>
      </template>

      <!-- 10 --------------------------------------------------------------- -->
      <template v-else>
        <h2>Rotina do dia a dia</h2>
        <ol class="rotina">
          <li><b>Chegou compra</b>: Ingredientes → Entrada, pela embalagem e com a validade.</li>
          <li><b>Antes de abrir</b>: Pré-preparos → Produzir o que a cozinha fez (molho, xarope).</li>
          <li><b>Todo dia</b>: Ingredientes → Vencendo, e descarte o que venceu.</li>
          <li><b>Uma vez por semana</b>: contagem do estoque e Teórico × real, para ver o desperdício em reais.</li>
        </ol>
        <p class="dica">Este tutorial fica sempre no botão <b>?</b> no topo da tela de Drinks e porções.</p>
      </template>
    </template>
  </JanelaTutorial>
</template>

<style scoped src="@/components/comum/tutorial.css"></style>
<style scoped src="../chopp/dialogos.css"></style>
<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped>
.dupla {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  align-items: center;
  gap: 20px;
}
.controles {
  display: grid;
  gap: 12px;
}
.campo-rotulo i {
  font-style: normal;
  font-weight: 500;
  text-transform: none;
  color: var(--cor-texto-apagado);
}
.conta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 10px;
}
.conta > div {
  display: grid;
  gap: 2px;
  min-width: 110px;
  padding: 12px 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: var(--cor-painel);
  text-align: center;
}
.conta small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.conta b {
  font-size: 20px;
}
.caixa-estoque {
  border-color: var(--cor-chopp) !important;
}
.caixa-estoque b {
  color: var(--cor-chopp);
}
.vezes {
  font-size: 15px;
  font-weight: 600;
  color: var(--cor-texto-apagado);
}
.estoques {
  display: grid;
  gap: 12px;
}
.estoques .campo {
  padding: 8px 10px;
  border: 1px solid transparent;
  border-radius: 10px;
}
.estoques .limita {
  border-color: var(--cor-chopp);
  background: color-mix(in srgb, var(--cor-chopp) 8%, transparent);
}
.resultado-fazer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  margin-top: 12px;
}
.resultado-fazer .chip {
  font-size: 14px;
  padding: 6px 14px;
}
.baixa {
  color: var(--cor-alerta);
}
.opcoes {
  display: grid;
  gap: 8px;
}
.opcao {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 48px;
  padding: 0 14px;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: var(--cor-painel);
  cursor: pointer;
}
.opcao input {
  width: 18px;
  height: 18px;
  accent-color: var(--cor-chopp);
}
.opcao span {
  flex: 1;
  font-weight: 600;
}
.opcao small {
  color: var(--cor-texto-apagado);
}
.opcao.marcado {
  border-color: var(--cor-chopp);
}
.pedido {
  display: grid;
  gap: 4px;
  padding: 14px;
  border-radius: 12px;
  background: var(--cor-painel);
}
.pedido small {
  font-size: 12.5px;
  color: var(--cor-texto-apagado);
}
.pedido b {
  font-size: 15px;
}
.pedido .preco {
  font-size: 22px;
  font-weight: 700;
  color: var(--cor-chopp);
}
.numeros-demo .ruim {
  color: var(--cor-alerta);
}
.lotes-demo {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.lote {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  height: 28px;
  padding: 0 12px;
  border-radius: 999px;
  background: var(--cor-painel-2);
  color: var(--cor-texto-apagado);
  font-size: 12.5px;
  font-weight: 600;
}
.lote.alerta {
  color: var(--cor-alerta);
  background: color-mix(in srgb, var(--cor-alerta) 14%, transparent);
}
.lote.perigo {
  color: var(--cor-perigo);
  background: color-mix(in srgb, var(--cor-perigo) 14%, transparent);
}
.lote em {
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--cor-painel);
  font-style: normal;
  font-size: 11px;
}
.resultado-desvio {
  margin: 0;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--cor-painel);
  font-size: 14px;
  line-height: 1.45;
}
.resultado-desvio.ruim {
  color: var(--cor-alerta);
  background: color-mix(in srgb, var(--cor-alerta) 12%, transparent);
}
.caixa-demo {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  align-items: center;
  gap: 20px;
}
.card-demo {
  display: grid;
  gap: 6px;
  padding: 10px;
  border: 1px solid var(--cor-linha);
  border-radius: 16px;
  background: var(--cor-painel);
}
.card-demo b {
  font-size: 14px;
}
.card-demo > span:last-child {
  font-weight: 700;
}
.foto-demo {
  position: relative;
  height: 110px;
  border-radius: 12px;
  background: var(--cor-painel-2);
}
.restam {
  position: absolute;
  top: 8px;
  left: 8px;
  padding: 2px 8px;
  border-radius: 999px;
  background: var(--cor-painel);
  color: var(--cor-alerta);
  font-size: 12px;
  font-weight: 700;
}
@media (max-width: 760px) {
  .dupla,
  .caixa-demo {
    grid-template-columns: minmax(0, 1fr);
  }
  .card-demo {
    max-width: 220px;
  }
}
</style>
