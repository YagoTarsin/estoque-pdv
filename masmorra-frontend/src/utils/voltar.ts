/**
 * Botão "voltar" do celular fecha a janela de cima (pedido, pagamento, gaveta...) em vez de sair da tela
 * e perder o pedido. Cada janela aberta empilha uma entrada no histórico; o voltar desempilha a de cima.
 * Quando a janela fecha por outro caminho (botão, confirmar), a entrada dela é retirada do histórico.
 */
interface Entrada {
  fechar: () => void
}

const pilha: Entrada[] = []
let ouvindo = false
let ignorar = 0
let aRetirar = 0
let agendado = false

function aoVoltar() {
  if (ignorar > 0) {
    ignorar--
    return
  }
  pilha.pop()?.fechar()
}

/**
 * Registra uma janela aberta. Devolve a função a chamar quando ela fechar (ex.: no onBeforeUnmount).
 * Com `{ navegando: true }` a entrada fica no histórico: use quando a janela fecha porque o operador foi
 * para outra tela (com router.replace), senão o passo para trás desfaria a navegação.
 */
export function prenderVoltar(fechar: () => void): (opcoes?: { navegando?: boolean }) => void {
  if (typeof window === 'undefined') return () => {}
  if (!ouvindo) {
    window.addEventListener('popstate', aoVoltar)
    ouvindo = true
  }
  const entrada: Entrada = { fechar }
  pilha.push(entrada)
  // mantém o estado do vue-router (mesma posição), só acrescenta um passo no histórico
  history.pushState(history.state, '')
  return (opcoes) => {
    const i = pilha.indexOf(entrada)
    if (i === -1) return // já saiu pelo voltar
    pilha.splice(i, 1)
    if (opcoes?.navegando) return
    aRetirar++
    if (agendado) return
    agendado = true
    // várias janelas fechando juntas (ex.: venda confirmada) viram um único passo para trás
    setTimeout(() => {
      agendado = false
      const n = aRetirar
      aRetirar = 0
      if (n > 0) {
        ignorar++
        history.go(-n)
      }
    }, 0)
  }
}
