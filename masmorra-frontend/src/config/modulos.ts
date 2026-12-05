/**
 * ÚNICA fonte do menu lateral e das rotas do painel. A ordem do array é a ordem na tela.
 * Os códigos de permissão são os do catálogo da migração V1 (acesso.permissao): não invente outros.
 */
export interface Modulo {
  id: string
  nome: string
  rota: string
  permissao: string
  /** módulo já construído (os demais caem na tela "em construção") */
  pronto: boolean
}

export const modulos: Modulo[] = [
  { id: 'vendas', nome: 'Vendas', rota: '/painel/vendas', permissao: 'VENDAS_VER', pronto: true },
  { id: 'estoque', nome: 'Estoque', rota: '/painel/estoque', permissao: 'ESTOQUE_VER', pronto: true },
  { id: 'contas', nome: 'Contas', rota: '/painel/contas', permissao: 'CONTAS_VER', pronto: true },
  { id: 'financeiro', nome: 'Financeiro', rota: '/painel/financeiro', permissao: 'FINANCEIRO_VER', pronto: true },
  { id: 'configuracoes', nome: 'Configurações', rota: '/painel/configuracoes', permissao: 'CONFIG_VER', pronto: true },
]

export function modulosVisiveis(pode: (permissao: string) => boolean): Modulo[] {
  return modulos.filter((m) => pode(m.permissao))
}

export function moduloAtivo(modulo: Modulo, caminhoAtual: string): boolean {
  return caminhoAtual === modulo.rota || caminhoAtual.startsWith(modulo.rota + '/')
}
