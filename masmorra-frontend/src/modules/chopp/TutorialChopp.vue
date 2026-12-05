<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import JanelaTutorial, { type Destaque, type PassoTutorial } from '@/components/comum/JanelaTutorial.vue'
import { moeda } from '@/utils/formatacao'
import NivelBarril from './NivelBarril.vue'
import { AVALIACAO, litros, pct } from './chopp'
import { estimadoNoBarril, litrosPeloPeso, simularTroca } from './tutorial'

/**
 * Tutorial do chopp: passos curtos, cada um com uma demonstração que dá para mexer (vender copos, simular a troca,
 * pesar o barril). "Mostrar na tela" fecha a janela e aponta o botão de verdade na tela do Chopp; voltando, o
 * tutorial continua no mesmo passo.
 */
defineProps<{ passo: number }>()
const emit = defineEmits<{ fechar: []; 'update:passo': [n: number]; mostrar: [d: Destaque] }>()

const PASSOS: PassoTutorial[] = [
  { id: 'inicio', titulo: 'Como funciona' },
  {
    id: 'barril', titulo: 'O barril e os copos',
    destaque: { alvo: '[data-tutorial="nivel"]', titulo: 'O barril na torneira', texto: 'Cada chopp mostra o barril que está vendendo agora: quanto deve ter de verdade e quanto já saiu em copos.' },
  },
  {
    id: 'cadastro', titulo: 'Cadastrar o chopp',
    destaque: { alvo: '[data-tutorial="novo"]', titulo: 'Novo chopp', texto: 'Cadastre aqui o chopp com os copos, o barril que você compra e a perda normal. Para mudar depois: menu ⋯ do chopp → Editar chopp.' },
  },
  {
    id: 'fila', titulo: 'Barris que chegaram',
    destaque: { alvo: '[data-tutorial="barril"]', titulo: 'Lançar barril', texto: 'Chegou barril? Lance aqui: ele entra na fila, cheio, esperando a vez dele.' },
  },
  {
    id: 'troca', titulo: 'Trocar o barril',
    destaque: { alvo: '[data-tutorial="trocar"]', titulo: 'Trocar barril', texto: 'Acabou o barril? Troque na torneira e registre aqui, na hora. O próximo da fila passa a vender.' },
  },
  { id: 'conta', titulo: 'A conta da troca' },
  {
    id: 'medir', titulo: 'Medir no meio do caminho',
    destaque: { alvo: '[data-tutorial="medir"]', titulo: 'Medir', texto: 'Pese o barril (ou informe quanto resta) para ver se o desperdício está normal antes de ele acabar.' },
  },
  {
    id: 'esqueceu', titulo: 'Esqueceu ou errou?',
    destaque: { alvo: '[data-tutorial="menu"]', titulo: 'Menu do chopp', texto: 'Aqui ficam Editar chopp, Medir, Lançar barris e Desfazer última troca (até 2 dias depois).' },
  },
  {
    id: 'historico', titulo: 'Barris trocados',
    destaque: { alvo: '[data-tutorial="historico"]', titulo: 'Barris trocados', texto: 'Cada barril que saiu da torneira, com quanto rendeu, quanto se perdeu e quanto custou.' },
  },
  { id: 'fim', titulo: 'Rotina do dia a dia' },
]

// ------------------------------------------------------------ demo 1: vender copos
const VOLUME = 50000
const PERDA = 8
const vendidoDemo = ref(0)
const coposDemo = ref(0)
function vender(ml: number) {
  vendidoDemo.value = Math.min(vendidoDemo.value + ml, VOLUME + 2000)
  coposDemo.value++
}
const estimadoDemo = computed(() => estimadoNoBarril(VOLUME, vendidoDemo.value, PERDA))
const contaDemo = computed(() => Math.max(0, VOLUME - vendidoDemo.value))

// ------------------------------------------------------------ demo 2: perda normal no cadastro
const perdaCadastro = ref(8)

// ------------------------------------------------------------ demo 3: motivo da troca
const MOTIVOS = [
  { id: 'SECOU', rotulo: 'Secou', explica: 'O barril acabou. O sistema compara o que saiu em copos com o volume do barril e separa a espuma normal do que passou disso.' },
  { id: 'PROBLEMA', rotulo: 'Deu problema', explica: 'Vazou, estragou, veio ruim. O que sobrou entra todo como desperdício, marcado como problema, para você cobrar do fornecedor ou investigar.' },
  { id: 'RETIRAR', rotulo: 'Tirar da torneira', explica: 'O barril ainda tem chopp (ex.: você trocou de sabor). Ele vai para a fila como reserva, com o que tinha, e volta depois sem perder nada.' },
] as const
const motivo = ref<(typeof MOTIVOS)[number]['id']>('SECOU')

// ------------------------------------------------------------ demo 4: simulador da troca
const simVolume = ref(50000)
const simVendido = ref(43000)
const simPerda = ref(8)
const simCusto = ref(550)
const simProblema = ref(false)
watch(simVolume, (v) => (simVendido.value = Math.min(simVendido.value, Math.round(v * 1.1))))
const sim = computed(() => simularTroca(simVolume.value, simVendido.value, simPerda.value, simCusto.value, simProblema.value))
const barra = computed(() => {
  const base = Math.max(simVolume.value, simVendido.value)
  const s = sim.value
  return {
    copos: (Math.min(simVendido.value, simVolume.value) / base) * 100,
    normal: (s.normalMl / base) * 100,
    excesso: (s.excessoMl / base) * 100,
    alem: (s.excedenteMl / base) * 100,
  }
})

// ------------------------------------------------------------ demo 5: medir pesando
const TARA = 13
const VENDIDO_MEDIR = 20000
const peso = ref(39)
const medidoMl = computed(() => litrosPeloPeso(peso.value, TARA) * 1000)
const esperadoMl = computed(() => estimadoNoBarril(VOLUME, VENDIDO_MEDIR, PERDA))
const perdidoAteAqui = computed(() => Math.max(0, VOLUME - VENDIDO_MEDIR - medidoMl.value))
const normalAteAqui = computed(() => (VENDIDO_MEDIR * PERDA) / (100 - PERDA))
const virgula = (n: number, casas = 1) => n.toLocaleString('pt-BR', { minimumFractionDigits: casas, maximumFractionDigits: casas })

const ORDEM_AVAL = ['NORMAL', 'ACIMA', 'PROBLEMA', 'SOBROU', 'RETIRADO', 'SEM_META'] as const
</script>

<template>
  <JanelaTutorial titulo="Como usar o chopp" :passos="PASSOS" :passo="passo" @update:passo="(n) => emit('update:passo', n)" @fechar="emit('fechar')" @mostrar="(d) => emit('mostrar', d)">
    <template #default="{ id }">
        <!-- 1 ---------------------------------------------------------------- -->
        <template v-if="id === 'inicio'">
          <h2>O chopp aqui é controlado de verdade</h2>
          <p class="lead">O sistema acompanha cada barril: quanto entrou, quanto saiu em copos e, quando você troca o barril, quanto virou espuma e limpeza (normal) e quanto foi desperdiçado além disso.</p>
          <div class="tres">
            <div><b>1. Lança</b><span>o barril que chegou, que entra na fila.</span></div>
            <div><b>2. Vende</b><span>os copos no Caixa, e o barril da torneira vai baixando sozinho.</span></div>
            <div><b>3. Troca</b><span>o barril quando acaba e registra. O sistema fecha a conta daquele barril.</span></div>
          </div>
          <p class="dica">Use as setas do teclado ou os botões abaixo para avançar. Nos passos com <b>Mostrar na tela</b>, o tutorial aponta o botão de verdade.</p>
        </template>

        <!-- 2 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'barril'">
          <h2>O barril e os copos</h2>
          <p class="lead">Cada copo vendido no Caixa sai do barril que está na torneira. Experimente vender alguns copos:</p>
          <div class="demo demo-barril">
            <NivelBarril :volume-ml="VOLUME" :estimado-ml="estimadoDemo" :restante-ml="contaDemo" :altura="170" :alerta="vendidoDemo > VOLUME" />
            <div class="lado">
              <div class="botoes">
                <button type="button" class="bt" @click="vender(300)">Vender copo 300 ml</button>
                <button type="button" class="bt" @click="vender(500)">Vender copo 500 ml</button>
                <button type="button" class="bt" @click="vender(5000)">Uma noite cheia (+5 L)</button>
                <button type="button" class="bt bt-texto" :disabled="!vendidoDemo" @click="vendidoDemo = 0; coposDemo = 0">Começar de novo</button>
              </div>
              <dl class="numeros-demo">
                <div><dt>Vendido em copos</dt><dd>{{ litros(vendidoDemo) }} L</dd></div>
                <div><dt>A conta (50 L − vendido)</dt><dd>{{ litros(contaDemo) }} L</dd></div>
                <div class="forte"><dt>Deve ter de verdade</dt><dd>≈ {{ litros(estimadoDemo) }} L</dd></div>
              </dl>
            </div>
          </div>
          <p class="explica">A <b>faixa listrada</b> no topo é o que a conta ainda mostra mas vira espuma e limpeza: de cada 100 ml que saem do barril, uns 8 ml não viram copo. Por isso o barril acaba antes de vender 50 L de copos, e isso é normal.</p>
          <p v-if="vendidoDemo > VOLUME" class="aviso-demo">Os copos já passaram de 50 L: na tela de verdade o cartão fica laranja pedindo para você registrar a troca.</p>
        </template>

        <!-- 3 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'cadastro'">
          <h2>Cadastrar o chopp</h2>
          <p class="lead">Em <b>Novo chopp</b> (ou ⋯ → Editar chopp) ficam quatro coisas:</p>
          <dl class="campos">
            <div><dt>Copos e preços</dt><dd>Os tamanhos que você vende, ex.: 300 ml a R$ 12 e 500 ml a R$ 18. Cada um vira um item no Caixa.</dd></div>
            <div><dt>Barril que você compra</dt><dd>Volume (30 L, 50 L) e quanto paga. Vira o padrão quando você lança um barril novo.</dd></div>
            <div><dt>Perda normal</dt><dd>Quanto do barril vira espuma e limpeza de linha. É a régua para dizer se a troca foi normal ou se teve desperdício.</dd></div>
            <div><dt>Peso do barril vazio <i>(opcional)</i></dt><dd>Com ele dá para medir o barril pesando na balança.</dd></div>
          </dl>
          <div class="demo demo-linha">
            <label class="campo">
              <span class="campo-rotulo">Perda normal: {{ virgula(perdaCadastro) }}%</span>
              <input v-model.number="perdaCadastro" type="range" min="0" max="20" step="0.5" aria-label="Perda normal em porcentagem" />
            </label>
            <p>Num barril de 50 L, até <b>≈ {{ litros(VOLUME * perdaCadastro / 100) }} L</b> de espuma e limpeza são aceitos como normais, e os copos devem render <b>≈ {{ litros(VOLUME * (100 - perdaCadastro) / 100) }} L</b>.<template v-if="perdaCadastro > 12"> Mais de 12% é alto: confira a regulagem da chopeira.</template><template v-else-if="perdaCadastro < 4"> Menos de 4% é difícil na prática; se a régua for apertada demais, toda troca vai parecer desperdício.</template></p>
          </div>
        </template>

        <!-- 4 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'fila'">
          <h2>Barris que chegaram: a fila</h2>
          <p class="lead">Quando o fornecedor entregar, toque em <b>+ Barril</b> no chopp e diga quantos chegaram. Eles entram na <b>fila</b>, na ordem.</p>
          <div class="demo fila-demo">
            <div class="torneira"><small>Na torneira</small><b>nº 27</b><span>≈ 12,4 L</span></div>
            <span class="seta-fila" aria-hidden="true">←</span>
            <div class="ficha reserva"><small>Reserva</small><b>nº 25</b><span>≈ 18,0 L</span></div>
            <div class="ficha"><small>Cheio</small><b>nº 28</b><span>50 L</span></div>
            <div class="ficha"><small>Cheio</small><b>nº 29</b><span>50 L</span></div>
          </div>
          <ul class="pontos">
            <li><b>Cheio:</b> barril fechado esperando a vez.</li>
            <li><b>Reserva:</b> barril que saiu da torneira com chopp dentro (ex.: trocou de sabor). Ele é o primeiro a voltar.</li>
            <li>Lançou errado? Em ⋯ → <b>Lançar barris</b> dá para remover um barril que ainda não foi usado.</li>
            <li>Sem barril nenhum na torneira (ex.: o primeiro barril), o <b>primeiro da fila entra sozinho</b> na primeira venda, para o Caixa não parar.</li>
            <li>Já com barril na torneira, a troca é sempre você que registra: só você sabe a hora em que o barril acabou.</li>
          </ul>
        </template>

        <!-- 5 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'troca'">
          <h2>Trocar o barril</h2>
          <p class="lead">Trocou o barril na chopeira? Toque em <b>Trocar barril</b> e escolha o que aconteceu:</p>
          <div class="motivos" role="radiogroup" aria-label="Motivo da troca">
            <button v-for="m in MOTIVOS" :key="m.id" type="button" role="radio" :aria-checked="motivo === m.id" :class="{ ativo: motivo === m.id }" @click="motivo = m.id">{{ m.rotulo }}</button>
          </div>
          <p class="explica destaque-texto">{{ MOTIVOS.find((m) => m.id === motivo)!.explica }}</p>
          <div class="linha-tempo">
            <div class="faixa">
              <span class="t1">22:10<small>trocou de verdade</small></span>
              <span class="meio-t">copos vendidos aqui vão para o barril novo</span>
              <span class="t2">23:00<small>registrou no sistema</small></span>
            </div>
            <p class="explica">Registrou mais tarde? Coloque o <b>horário em que trocou de verdade</b>. Os copos vendidos depois desse horário passam para o barril novo, e o barril velho fecha certinho.</p>
          </div>
        </template>

        <!-- 6 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'conta'">
          <h2>A conta da troca</h2>
          <p class="lead">Na troca, o sistema compara o barril com o que saiu em copos. Mexa nos valores e veja o resultado:</p>
          <div class="demo simulador">
            <div class="controles">
              <div class="seg" role="radiogroup" aria-label="Volume do barril">
                <button type="button" :class="{ ativa: simVolume === 30000 }" @click="simVolume = 30000">Barril 30 L</button>
                <button type="button" :class="{ ativa: simVolume === 50000 }" @click="simVolume = 50000">Barril 50 L</button>
              </div>
              <label class="campo">
                <span class="campo-rotulo">Vendido em copos: {{ litros(simVendido) }} L</span>
                <input v-model.number="simVendido" type="range" min="0" :max="Math.round(simVolume * 1.1)" step="100" aria-label="Litros vendidos em copos" />
              </label>
              <label class="campo">
                <span class="campo-rotulo">Perda normal: {{ virgula(simPerda) }}%</span>
                <input v-model.number="simPerda" type="range" min="0" max="20" step="0.5" aria-label="Perda normal" />
              </label>
              <label class="campo">
                <span class="campo-rotulo">Custo do barril</span>
                <input v-model.number="simCusto" class="entrada" type="number" min="0" step="10" inputmode="decimal" />
              </label>
              <label class="check"><input v-model="simProblema" type="checkbox" /> O barril deu problema</label>
            </div>
            <div class="resultado">
              <span class="chip" :class="AVALIACAO[sim.avaliacao].tom">{{ AVALIACAO[sim.avaliacao].rotulo }}</span>
              <div class="barra" role="img" :aria-label="`Copos ${litros(Math.min(simVendido, simVolume))} litros, normal ${litros(sim.normalMl)}, acima do normal ${litros(sim.excessoMl)}`">
                <i v-if="barra.copos > 0" class="copos" :style="{ flexGrow: barra.copos }" />
                <i v-if="barra.normal > 0" class="normal" :style="{ flexGrow: barra.normal }" />
                <i v-if="barra.excesso > 0" class="excesso" :style="{ flexGrow: barra.excesso }" />
                <i v-if="barra.alem > 0" class="alem" :style="{ flexGrow: barra.alem }" />
                <i v-if="barra.copos + barra.normal + barra.excesso + barra.alem < 99.9" class="resto" :style="{ flexGrow: 100 - barra.copos - barra.normal - barra.excesso - barra.alem }" />
              </div>
              <ul class="legenda">
                <li><i class="copos" />Copos: {{ litros(Math.min(simVendido, simVolume)) }} L ({{ pct(sim.rendimento) }} de rendimento)</li>
                <li v-if="sim.normalMl > 0"><i class="normal" />Espuma e limpeza normal: {{ litros(sim.normalMl) }} L · {{ moeda(sim.custoNormal) }}</li>
                <li v-if="sim.excessoMl > 0"><i class="excesso" />{{ simProblema ? 'Perdido com o problema' : 'Acima do normal' }}: {{ litros(sim.excessoMl) }} L · <b>{{ moeda(sim.custoExcesso) }}</b></li>
                <li v-if="sim.excedenteMl > 0"><i class="alem" />Vendido além do volume: {{ litros(sim.excedenteMl) }} L</li>
              </ul>
              <p class="explica">{{ AVALIACAO[sim.avaliacao].explica }}<template v-if="sim.avaliacao === 'ACIMA'"> Causas comuns: chopeira desregulada, muita espuma, copo servido acima da medida, chopp dado sem lançar.</template><template v-else-if="sim.avaliacao === 'NORMAL' && sim.excessoMl > 0"> Passou {{ litros(sim.excessoMl) }} L do normal, mas até 1% do barril ainda conta como normal.</template></p>
            </div>
          </div>
        </template>

        <!-- 7 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'medir'">
          <h2>Medir no meio do caminho</h2>
          <p class="lead">Não precisa esperar o barril acabar para saber se está perdendo chopp. Pese o barril (ou estime quanto resta) e o sistema compara com o que foi vendido.</p>
          <div class="demo demo-barril">
            <NivelBarril :volume-ml="VOLUME" :estimado-ml="medidoMl" :restante-ml="VOLUME - VENDIDO_MEDIR" :altura="170" />
            <div class="lado">
              <label class="campo">
                <span class="campo-rotulo">A balança marcou: {{ virgula(peso) }} kg</span>
                <input v-model.number="peso" type="range" :min="TARA" max="64" step="0.5" aria-label="Peso do barril na balança" />
              </label>
              <dl class="numeros-demo">
                <div><dt>Barril vazio (cadastrado)</dt><dd>{{ TARA }} kg</dd></div>
                <div><dt>Chopp no barril</dt><dd>{{ litros(medidoMl) }} L</dd></div>
                <div><dt>Vendido até agora</dt><dd>{{ litros(VENDIDO_MEDIR) }} L</dd></div>
                <div class="forte"><dt>Não virou copo até aqui</dt><dd>{{ litros(perdidoAteAqui) }} L</dd></div>
              </dl>
            </div>
          </div>
          <p class="explica" :class="{ ruim: perdidoAteAqui > normalAteAqui + VOLUME * 0.01 }">
            Para 20 L vendidos, o normal (8%) seria até ≈ {{ litros(normalAteAqui) }} L de espuma e limpeza, sobrando ≈ {{ litros(esperadoMl) }} L.
            <template v-if="perdidoAteAqui > normalAteAqui + VOLUME * 0.01"> Aqui já se perdeu mais que isso: vale olhar a chopeira hoje, sem esperar o barril acabar.</template>
            <template v-else> Está dentro do normal.</template>
            O sistema converte peso em litros tirando o barril vazio e dividindo pela densidade do chopp (1,01 kg por litro).
          </p>
        </template>

        <!-- 8 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'esqueceu'">
          <h2>Esqueceu de registrar ou errou?</h2>
          <div class="alerta-exemplo" role="img" aria-label="Exemplo do aviso no cartão do chopp">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M12 4l9 16H3z" /><path d="M12 10v4M12 17v.01" /></svg>
            <span>Os copos já somam 51,2 L num barril de 50 L. <b>Ele já foi trocado?</b> Registre a troca com o horário em que aconteceu.</span>
          </div>
          <ul class="pontos">
            <li><b>Esqueceu de registrar:</b> quando os copos passam do volume do barril, o cartão fica laranja e o chopp sobe para o topo da tela. Registre a troca com o horário real, e os copos se acertam entre os barris.</li>
            <li><b>Registrou errado:</b> em ⋯ → <b>Desfazer última troca</b> (até 2 dias depois), o barril anterior volta para a torneira com tudo como estava. Depois registre de novo.</li>
            <li><b>Lançou barril a mais:</b> em ⋯ → <b>Lançar barris</b>, remova o que ainda não foi usado.</li>
          </ul>
        </template>

        <!-- 9 ---------------------------------------------------------------- -->
        <template v-else-if="id === 'historico'">
          <h2>Barris trocados</h2>
          <p class="lead">Na aba <b>Barris trocados</b> fica cada barril que saiu da torneira: quanto rendeu, quanto se perdeu e quanto isso custou. No topo, o total do período e o rendimento médio.</p>
          <ul class="avaliacoes">
            <li v-for="a in ORDEM_AVAL" :key="a"><span class="chip" :class="AVALIACAO[a].tom">{{ AVALIACAO[a].rotulo }}</span>{{ AVALIACAO[a].explica }}</li>
          </ul>
          <p class="explica">Cada barril também tem <b>Casco devolvido</b>: marque quando o fornecedor recolher o barril vazio, para não perder a conta dos cascos.</p>
        </template>

        <!-- 10 --------------------------------------------------------------- -->
        <template v-else>
          <h2>Rotina do dia a dia</h2>
          <ol class="rotina">
            <li><b>Chegou barril</b>: + Barril no chopp.</li>
            <li><b>Acabou o barril</b>: troca na chopeira e Trocar barril na hora (ou depois, com o horário certo).</li>
            <li><b>De vez em quando</b>: Medir, para pegar desperdício antes de o barril acabar.</li>
            <li><b>Uma vez por semana</b>: Barris trocados, para ver o rendimento e o que se perdeu em reais.</li>
          </ol>
          <p class="dica">Este tutorial fica sempre no botão <b>?</b> no topo da tela do Chopp.</p>
        </template>
    </template>
  </JanelaTutorial>
</template>

<style scoped src="@/components/comum/tutorial.css"></style>
<style scoped src="./dialogos.css"></style>
<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped>
.demo-barril {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: 22px;
}
.fila-demo {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}
.fila-demo > div {
  display: grid;
  gap: 2px;
  min-width: 92px;
  padding: 10px 12px;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: var(--cor-painel);
}
.fila-demo small {
  font-size: 11.5px;
  color: var(--cor-texto-apagado);
}
.fila-demo span {
  font-size: 13px;
  color: var(--cor-texto-apagado);
}
.fila-demo .torneira {
  border-color: var(--cor-chopp);
}
.fila-demo .torneira b {
  color: var(--cor-chopp);
}
.fila-demo .reserva {
  border-style: dashed;
}
.seta-fila {
  font-size: 20px;
  color: var(--cor-texto-apagado);
}
.motivos {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.motivos button {
  height: 48px;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: var(--cor-painel-2);
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 14.5px;
  font-weight: 600;
  cursor: pointer;
}
.motivos .ativo {
  border-color: var(--cor-chopp);
  box-shadow: inset 0 0 0 1px var(--cor-chopp);
}
.linha-tempo {
  display: grid;
  gap: 10px;
}
.faixa {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr) auto;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--cor-painel-2);
}
.faixa .t1,
.faixa .t2 {
  display: grid;
  font-weight: 700;
  font-size: 16px;
}
.faixa small {
  font-weight: 500;
  font-size: 11.5px;
  color: var(--cor-texto-apagado);
}
.faixa .t2 {
  text-align: right;
}
.meio-t {
  position: relative;
  padding: 8px 10px;
  border-radius: 8px;
  background: color-mix(in srgb, var(--cor-chopp) 18%, transparent);
  color: var(--cor-chopp);
  font-size: 12.5px;
  font-weight: 600;
  text-align: center;
}
.simulador {
  display: grid;
  grid-template-columns: minmax(0, 0.9fr) minmax(0, 1.1fr);
  gap: 20px;
}
.controles {
  display: grid;
  align-content: start;
  gap: 12px;
}
.resultado {
  display: grid;
  align-content: start;
  gap: 12px;
}
.barra {
  display: flex;
  gap: 2px;
  height: 26px;
  padding: 2px;
  border-radius: 9px;
  overflow: hidden;
  background: var(--cor-painel);
}
.barra i {
  flex: 0 1 0;
  min-width: 3px;
  height: 100%;
  border-radius: 4px;
  transition: flex-grow 0.2s ease;
}
.barra .resto {
  background: none;
}
.copos {
  background: var(--cor-chopp);
}
.normal {
  background: color-mix(in srgb, var(--cor-chopp) 30%, var(--cor-painel-2));
  background-image: repeating-linear-gradient(135deg, transparent 0 4px, color-mix(in srgb, var(--cor-chopp) 45%, transparent) 4px 6px);
}
.excesso {
  background: var(--cor-perigo);
}
.alem {
  background: var(--cor-info);
}
.legenda {
  display: grid;
  gap: 6px;
  margin: 0;
  padding: 0;
  list-style: none;
  font-size: 13.5px;
}
.legenda li {
  display: flex;
  align-items: center;
  gap: 8px;
}
.legenda i {
  flex: none;
  width: 12px;
  height: 12px;
  border-radius: 3px;
}
.alerta-exemplo {
  display: flex;
  gap: 10px;
  padding: 12px 14px;
  border-radius: 12px;
  background: color-mix(in srgb, var(--cor-alerta) 14%, transparent);
  color: var(--cor-alerta);
  font-size: 14px;
  line-height: 1.45;
}
.alerta-exemplo svg {
  flex: none;
  margin-top: 1px;
}
.avaliacoes {
  display: grid;
  gap: 10px;
  margin: 0;
  padding: 0;
  list-style: none;
  font-size: 14px;
  line-height: 1.45;
  color: var(--cor-texto-apagado);
}
.avaliacoes li {
  display: grid;
  grid-template-columns: 170px minmax(0, 1fr);
  align-items: start;
  gap: 12px;
}
.avaliacoes .chip {
  justify-self: start;
}
@media (max-width: 760px) {
  .motivos,
  .simulador {
    grid-template-columns: minmax(0, 1fr);
  }
  .demo-barril {
    grid-template-columns: minmax(0, 1fr);
    justify-items: center;
    gap: 16px;
  }
  .lado {
    width: 100%;
  }
  .avaliacoes li {
    grid-template-columns: minmax(0, 1fr);
    gap: 4px;
  }
}
</style>
