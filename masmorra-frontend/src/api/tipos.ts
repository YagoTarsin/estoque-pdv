/** Espelho de ErroResposta do backend */
export interface ErroResposta {
  status: number
  mensagem: string
  campos?: Record<string, string>
  /** identifica falhas que o painel trata de forma própria (VERSAO_CONFLITANTE, BLOQUEIO_TEMPORARIO...) */
  codigo?: string
  dados?: Record<string, string>
  timestamp: string
}

export interface Tokens {
  accessToken: string
  refreshToken: string
}
