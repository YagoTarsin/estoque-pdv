import type { PassoSimples } from '@/components/comum/TutorialSimples.vue'

/**
 * Tutoriais curtos das telas de Ajustes: para que serve e como usar. O "Mostrar na tela" aponta elementos marcados
 * com data-tutorial nas próprias janelas.
 */

export const TUTORIAL_CATEGORIAS: PassoSimples[] = [
  {
    id: 'serve', titulo: 'Para que servem as categorias',
    serve: 'Organizar o cardápio. Cada categoria vira uma **aba no Caixa** e um **filtro no Estoque**, e o garçom acha o produto em dois toques em vez de rolar a lista inteira.',
    texto: ['Pense em como o cliente pede e como a equipe procura: Cervejas, Drinks, Doses, Cozinha, Não alcoólicos.'],
    exemplo: { titulo: 'Exemplo no Caixa', linhas: [['Todos', '95 produtos'], ['Cervejas', '12 produtos'], ['Drinks', '14 produtos'], ['Cozinha', '16 produtos']] },
  },
  {
    id: 'criar', titulo: 'Criar, renomear e excluir',
    texto: ['Toque em **Nova categoria** e dê um nome. Para renomear ou excluir, toque na categoria da lista.'],
    itens: [
      'O produto escolhe a categoria no cadastro dele (Estoque → produto → Categoria).',
      'Ao excluir, o sistema avisa quantos produtos ela tem. Mova esses produtos para outra categoria antes, para eles continuarem fáceis de achar.',
    ],
    destaque: { alvo: '[data-tutorial="cat-nova"]', titulo: 'Nova categoria', texto: 'Crie aqui. Para editar ou excluir, toque na categoria da lista.' },
  },
  {
    id: 'ordem', titulo: 'A ordem das abas',
    serve: 'A ordem desta lista é a **ordem das abas no Caixa**. Deixe primeiro o que mais sai, para o garçom achar mais rápido no movimento.',
    texto: ['Use as setas ao lado de cada categoria para subir ou descer.'],
    destaque: { alvo: '[data-tutorial="cat-ordem"]', titulo: 'Subir e descer', texto: 'As setas mudam a posição da categoria. A primeira da lista é a primeira aba do Caixa.' },
  },
  {
    id: 'onde', titulo: 'Onde a categoria aparece',
    texto: ['Na edição da categoria há duas chaves:'],
    itens: [
      '**No caixa**: desligada, a categoria some do Caixa. Serve para o que não se vende direto, como insumos e itens de uso interno. Aparece o selo "Fora do caixa".',
      '**No estoque**: desligada, some da lista do Estoque. Serve para o que não tem contagem própria, como porções feitas na hora. Aparece o selo "Fora do estoque".',
    ],
    dica: 'Desligar não apaga nada: os produtos e o histórico continuam lá, só ficam escondidos daquela tela.',
  },
]

export const TUTORIAL_COZINHA: PassoSimples[] = [
  {
    id: 'serve', titulo: 'Para que serve',
    serve: 'Separar o que a **cozinha precisa preparar**. No pedido, esses itens saem numa **comanda só da cozinha**, além da comanda geral, e o cozinheiro não precisa ler o pedido inteiro procurando o que é dele.',
    exemplo: { titulo: 'Pedido: 2 Heineken + 1 Batata Frita + 1 Caipirinha', linhas: [['Comanda geral (balcão)', 'os 4 itens'], ['Comanda da cozinha', 'só 1 Batata Frita']] },
  },
  {
    id: 'ligar', titulo: 'Como marcar',
    texto: ['Ligue a chave ao lado de cada produto que tem preparo na cozinha. Salva na hora: não tem botão de salvar.'],
    itens: [
      'Use a busca ou o filtro de categoria para achar rápido (ex.: filtre "Cozinha" e ligue tudo).',
      'Drinks feitos no bar normalmente ficam desligados: quem prepara é o próprio bar.',
    ],
    destaque: { alvo: '[data-tutorial="coz-chave"]', titulo: 'Item de cozinha', texto: 'Ligada: o produto sai também na comanda da cozinha. Desligada: só na comanda geral.' },
  },
  {
    id: 'imprimir', titulo: 'Onde a comanda sai',
    texto: ['A comanda da cozinha sai na **impressora da cozinha** deste computador (Ajustes → Impressoras).'],
    itens: [
      'Sem impressora da cozinha, ou com ela fora do ar, a comanda da cozinha sai na impressora principal. Nenhum pedido se perde.',
      'Marcar como item de cozinha também guarda a venda no centro de custo **Cozinha**, separado do Bar.',
    ],
  },
]

export const TUTORIAL_IMPRESSORA: PassoSimples[] = [
  {
    id: 'serve', titulo: 'Para que serve',
    serve: 'Escolher **onde sai cada papel** deste computador: comprovante, ficha de consumo, comanda geral e comanda da cozinha.',
    texto: ['A configuração é **por computador** (terminal). O caixa do balcão e o computador da cozinha podem ter impressoras diferentes.'],
  },
  {
    id: 'agente', titulo: 'O agente de impressão',
    serve: 'O sistema roda no navegador, e o navegador não consegue mandar direto para a impressora térmica. Quem imprime é um **programa pequeno instalado no computador**: o agente.',
    itens: [
      '**Instalar agente** gera um código (token) que o agente usa para receber as impressões deste terminal.',
      'Verde, "Agente conectado": tudo certo. Cinza: o agente está desligado ou o computador está sem internet.',
      '**Novo token** desconecta o agente que usa o código antigo. Use se trocar de computador ou se o código vazar.',
    ],
    destaque: { alvo: '[data-tutorial="imp-agente"]', titulo: 'Agente de impressão', texto: 'Mostra se o agente deste computador está conectado. Instale ou gere um novo código por aqui.' },
  },
  {
    id: 'principal', titulo: 'Principal e cozinha',
    itens: [
      '**Impressora principal**: comprovante, ficha de consumo e comanda geral.',
      '**Impressora da cozinha**: só a comanda dos itens marcados em Ajustes → Itens da cozinha.',
      'Cozinha desligada ou fora do ar: a comanda dela sai na principal.',
    ],
    destaque: { alvo: '[data-tutorial="imp-principal"]', titulo: 'Impressora principal', texto: 'Ligue e escolha a impressora. As opções vêm do agente instalado neste computador.' },
  },
  {
    id: 'testar', titulo: 'Testar',
    texto: ['Depois de salvar, toque em **Imprimir teste**. Se a página não sair, confira se o agente está conectado e se a impressora está ligada e com papel.'],
    destaque: { alvo: '[data-tutorial="imp-teste"]', titulo: 'Imprimir teste', texto: 'Manda uma página de teste para a impressora principal.' },
  },
]

export const TUTORIAL_TIPOS_PERDA: PassoSimples[] = [
  {
    id: 'serve', titulo: 'Para que serve',
    serve: 'Todo produto que sai do estoque **sem ser vendido** precisa de um motivo. Com o motivo, o Financeiro mostra **quanto se perde e por quê**: quebra, vencido, calote, consumo da equipe.',
    exemplo: { titulo: 'Exemplo no Financeiro → Perdas', linhas: [['Quebra', 'R$ 84,00'], ['Produto vencido', 'R$ 31,50'], ['Calote', 'R$ 120,00'], ['Consumo da casa (à parte)', 'R$ 210,00']] },
  },
  {
    id: 'casa', titulo: 'Perda ou consumo da casa',
    texto: ['Ao criar um tipo, você escolhe se é **consumo da casa**:'],
    itens: [
      '**Conta como perda (prejuízo)**: quebrou, venceu, estragou, cliente não pagou.',
      '**Consumo da casa**: o que a equipe ou a casa consumiu de propósito (refeição da equipe, bebida do dono). Aparece separado e não entra como prejuízo.',
    ],
    destaque: { alvo: '[data-tutorial="perda-novo"]', titulo: 'Novo tipo', texto: 'Crie o motivo com um nome claro e marque se é consumo da casa.' },
  },
  {
    id: 'sistema', titulo: 'Tipos do sistema',
    texto: ['Alguns tipos têm o selo **Do sistema**: o próprio sistema usa sozinho, e por isso não podem ser excluídos.'],
    itens: [
      '**Espuma e limpeza do chopp** e **Desperdício de chopp**: na troca do barril.',
      '**Quebra de inventário**: quando a contagem acha menos do que deveria.',
      '**Produto vencido**: ao descartar um lote vencido.',
    ],
  },
  {
    id: 'onde', titulo: 'Onde os tipos aparecem',
    itens: [
      '**Estoque** → no produto, **Registrar perda**: escolhe o tipo e a quantidade.',
      '**Contas** → **Fechar como perda**: os itens da conta viram perda do tipo escolhido (ex.: Calote).',
      '**Financeiro** → **Perdas**: quanto custou cada motivo no período.',
    ],
    dica: 'Poucos tipos e bem claros funcionam melhor do que muitos parecidos: fica fácil para a equipe escolher e fácil de ler no relatório.',
  },
]

export const TUTORIAL_USUARIOS: PassoSimples[] = [
  {
    id: 'serve', titulo: 'Para que serve',
    serve: 'Cada pessoa entra com **o próprio login**, e o sistema grava **quem fez** cada venda, abertura e fechamento de caixa, sangria e perda. E cada um só vê e faz o que o perfil dele permite.',
    dica: 'Não compartilhe login: se todos usam o mesmo, o histórico não diz quem fez o quê.',
  },
  {
    id: 'perfis', titulo: 'Perfis: o que cada um pode fazer',
    serve: 'O perfil é um **conjunto de permissões**. Em vez de configurar pessoa por pessoa, você monta o perfil uma vez (Garçom, Caixa, Gerente) e escolhe o perfil de cada usuário.',
    itens: [
      '**Administrador**: acesso a tudo, não dá para mudar.',
      'Nos outros, ligue as ações por módulo: ver, criar, editar, excluir, fechar.',
      'Ligar qualquer ação de um módulo liga também o "ver" dele. Sem "ver", o módulo nem aparece no menu.',
    ],
    destaque: { alvo: '[data-tutorial="usr-aba-perfis"]', titulo: 'Perfis', texto: 'Crie e edite os perfis aqui. Mudou o perfil, muda para todos os usuários dele.' },
  },
  {
    id: 'usuarios', titulo: 'Cadastrar um usuário',
    texto: ['Em **Novo usuário**, preencha:'],
    itens: [
      '**Nome**: é o que aparece nas vendas e no caixa.',
      '**Login** e **senha**: o que a pessoa digita para entrar. Na edição, senha vazia mantém a atual.',
      '**Perfil**: o que ela pode fazer.',
    ],
    destaque: { alvo: '[data-tutorial="usr-novo"]', titulo: 'Novo usuário', texto: 'Cadastre aqui. Para editar, toque no usuário da lista.' },
  },
  {
    id: 'saiu', titulo: 'Quando alguém sai da equipe',
    itens: [
      '**Desative** o usuário (chave **Ativo** na edição) em vez de excluir: ele não entra mais, e o histórico continua mostrando o nome dele.',
      'Você não pode desativar nem excluir o próprio usuário.',
      'Segurança: 5 senhas erradas seguidas bloqueiam o login por 15 minutos.',
    ],
  },
]

export const TUTORIAL_COMBOS: PassoSimples[] = [
  {
    id: 'serve', titulo: 'Para que servem os combos',
    serve: 'Vender um **kit com preço fechado** de um mesmo produto, como o balde de cerveja. No Caixa é um toque só, e o estoque baixa sozinho do **produto base**, na quantidade certa.',
    exemplo: { titulo: 'Exemplo: Balde 6 Heineken', linhas: [['Produto do combo', '6 × Heineken 473ml'], ['Preço do combo', 'R$ 60,00'], ['Se comprasse avulso', 'R$ 72,00'], ['Ao vender 1 balde', 'saem 6 Heineken do estoque']] },
  },
  {
    id: 'criar', titulo: 'Criar um combo',
    texto: ['Em **Novo combo**, preencha:'],
    itens: [
      '**Nome**: como aparece no Caixa (ex.: Balde 6 Heineken).',
      '**Produto do combo** e **quantidade**: o que vai no kit e quantos.',
      '**Preço do combo**: o valor fechado que o cliente paga.',
      '**Categoria no caixa**: em que aba ele aparece (ex.: Baldes). A foto é opcional.',
    ],
    destaque: { alvo: '[data-tutorial="combo-novo"]', titulo: 'Novo combo', texto: 'Crie aqui. Para editar ou excluir, toque no combo da lista.' },
  },
  {
    id: 'conta', titulo: 'Custo, lucro e margem',
    serve: 'Ver na hora se o preço do combo **ainda dá lucro**, antes de salvar.',
    itens: [
      '**Custo**: preço de custo do produto × quantidade.',
      '**Lucro** e **margem**: o que sobra do preço do combo. Margem abaixo de 20% ou lucro negativo aparecem em vermelho.',
      '**Economia do cliente**: quanto ele paga a menos do que comprando avulso. Bom para divulgar a promoção.',
    ],
    dica: 'Se o custo do produto estiver zerado no cadastro, a margem vai parecer 100%. Preencha o preço de custo do produto para a conta valer.',
  },
  {
    id: 'caixa', titulo: 'No Caixa e no estoque',
    itens: [
      'O combo aparece no Caixa na categoria escolhida, com a foto dele (sem foto, usa a do produto).',
      'Ele não tem estoque próprio: usa o do produto base. Sem produto suficiente para montar o kit, o combo fica indisponível.',
      'Cancelou a venda ou tirou o combo de uma conta: o produto volta para o estoque.',
      'O combo usa **um produto só**. Para mudar a quantidade ou o preço depois, toque no combo e edite.',
    ],
  },
]
