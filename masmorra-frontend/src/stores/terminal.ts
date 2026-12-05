import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { TEMA_PADRAO, TEMAS } from '@/config/temas'

const CHAVE = 'masmorra.terminal'

interface ConfigTerminal {
  codigo: string
  tema: string
  nome: string
}

export const NOME_PADRAO = 'Masmorra'
export const NOME_MAX = 24

/** Mesma limpeza do tema.py: espaços repetidos viram um, máximo 24 letras, vazio = "Masmorra". */
export function limparNome(nome: string | null | undefined): string {
  return (nome ?? '').replace(/\s+/g, ' ').trim().slice(0, NOME_MAX).trim() || NOME_PADRAO
}

function ler(): ConfigTerminal {
  try {
    const salvo = JSON.parse(localStorage.getItem(CHAVE) ?? '{}') as Partial<ConfigTerminal> & { v?: number }
    // quem estava no tema antigo padrão (Brasa) passa uma vez para o visual novo (Grafite); escolha feita depois é respeitada
    const tema = salvo.v === 2 ? salvo.tema : salvo.tema === 'brasa' || !salvo.tema ? TEMA_PADRAO : salvo.tema
    return { codigo: salvo.codigo || '01', tema: TEMAS.some((t) => t.id === tema) ? tema! : TEMA_PADRAO, nome: limparNome(salvo.nome) }
  } catch {
    return { codigo: '01', tema: TEMA_PADRAO, nome: NOME_PADRAO }
  }
}

/**
 * Configuração deste computador/navegador (antes era o aparencia.json ao lado do .exe): o código do terminal
 * ("01", "02"...) e o tema. Vai no cabeçalho X-Terminal de toda requisição (auditoria das vendas).
 */
export const useTerminalStore = defineStore('terminal', () => {
  const inicial = ler()
  const codigo = ref(inicial.codigo)
  const tema = ref(inicial.tema)
  /** Nome do sistema (Configurações → Aparência), por computador como no app antigo: "Sistema Masmorra - 01". */
  const nome = ref(inicial.nome)

  function aplicarTema() {
    document.documentElement.dataset.tema = tema.value
  }

  watch([codigo, tema, nome], () => {
    localStorage.setItem(CHAVE, JSON.stringify({ v: 2, codigo: codigo.value, tema: tema.value, nome: nome.value }))
    aplicarTema()
    document.title = document.title.replace(/Sistema .* - \S+$/, `Sistema ${nome.value} - ${codigo.value}`)
  })

  return { codigo, tema, nome, aplicarTema }
})
