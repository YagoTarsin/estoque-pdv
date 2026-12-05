export interface SessaoToken {
  usuarioId: string
  barId: string
  permissoes: string[]
  expiraEm: number
  nome?: string
  perfil?: string
  bar?: string
}

/** Lê as claims do access token. Só para a interface (menus/rotas); quem valida a assinatura é o backend. */
export function lerToken(token: string): SessaoToken {
  const payload = token.split('.')[1]
  if (!payload) throw new Error('Token inválido')
  const base64 = payload.replace(/-/g, '+').replace(/_/g, '/')
  const json = decodeURIComponent(
    atob(base64)
      .split('')
      .map((c) => '%' + c.charCodeAt(0).toString(16).padStart(2, '0'))
      .join(''),
  )
  const c = JSON.parse(json) as { sub: string; bid: string; perms?: string[]; exp: number; nome?: string; perfil?: string; bar_nome?: string }
  return { usuarioId: c.sub, barId: c.bid, permissoes: c.perms ?? [], expiraEm: c.exp * 1000, nome: c.nome, perfil: c.perfil, bar: c.bar_nome }
}
