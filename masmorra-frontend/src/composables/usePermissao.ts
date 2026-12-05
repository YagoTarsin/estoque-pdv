import { useAuthStore } from '@/stores/auth'

/** Permissões do usuário logado (claim `perms` do JWT). Códigos como VENDAS_CRIAR, CAIXA_FECHAR. */
export function usePermissao() {
  const auth = useAuthStore()
  return { pode: (codigo: string) => auth.permissoes.has(codigo) }
}
