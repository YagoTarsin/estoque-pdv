import type { RouteRecordRaw } from 'vue-router'

export const rotasAcesso: RouteRecordRaw[] = [
  // Usuários fica dentro de Ajustes (não tem mais item próprio no menu lateral)
  {
    path: 'configuracoes/usuarios',
    name: 'usuarios',
    component: () => import('@/modules/acesso/UsuariosView.vue'),
    meta: { titulo: 'Usuários e permissões', permissao: 'USUARIOS_VER', moduloId: 'configuracoes' },
  },
  { path: 'usuarios', redirect: { name: 'usuarios' } },
]
