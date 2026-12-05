import { http } from '@/api/http'

export interface Usuario {
  id: string
  nome: string
  login: string
  perfilId: string
  perfilNome: string
  perfilFixo: boolean
  situacao: 'ATIVO' | 'INATIVO'
  ultimoLoginEm: string | null
  version: number
}

export interface UsuarioForm {
  nome: string
  login: string
  senha?: string
  perfilId: string
  situacao?: 'ATIVO' | 'INATIVO'
  version?: number
}

export interface Permissao {
  codigo: string
  modulo: string
  acao: string
  descricao: string
}

export interface Perfil {
  id: string
  nome: string
  descricao: string | null
  permissoesFixas: boolean
  permissoes: string[]
  usuarios: number
  version: number
}

export interface PerfilForm {
  nome: string
  descricao?: string | null
  permissoes: string[]
  version?: number
}

export const acessoApi = {
  usuarios: () => http.get<Usuario[]>('/usuarios').then((r) => r.data),
  criarUsuario: (f: UsuarioForm) => http.post<Usuario>('/usuarios', f).then((r) => r.data),
  atualizarUsuario: (id: string, f: UsuarioForm) => http.put<Usuario>(`/usuarios/${id}`, f).then((r) => r.data),
  excluirUsuario: (id: string) => http.delete(`/usuarios/${id}`),
  permissoes: () => http.get<Permissao[]>('/permissoes').then((r) => r.data),
  perfis: () => http.get<Perfil[]>('/perfis').then((r) => r.data),
  criarPerfil: (f: PerfilForm) => http.post<Perfil>('/perfis', f).then((r) => r.data),
  atualizarPerfil: (id: string, f: PerfilForm) => http.put<Perfil>(`/perfis/${id}`, f).then((r) => r.data),
  excluirPerfil: (id: string) => http.delete(`/perfis/${id}`),
}

/** Nome de exibição dos módulos do catálogo de permissões. */
export const NOMES_MODULO: Record<string, string> = {
  VENDAS: 'Vendas',
  CONTAS: 'Contas',
  ESTOQUE: 'Estoque',
  CAIXA: 'Caixa',
  FINANCEIRO: 'Financeiro',
  CONFIG: 'Configurações',
  USUARIOS: 'Usuários',
}

export function agruparPorModulo(catalogo: Permissao[]): { modulo: string; nome: string; itens: Permissao[] }[] {
  const grupos = new Map<string, Permissao[]>()
  for (const p of catalogo) grupos.set(p.modulo, [...(grupos.get(p.modulo) ?? []), p])
  return [...grupos.entries()].map(([modulo, itens]) => ({ modulo, nome: NOMES_MODULO[modulo] ?? modulo, itens }))
}
