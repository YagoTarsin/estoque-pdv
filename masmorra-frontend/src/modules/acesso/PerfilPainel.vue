<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { camposDoErro, mensagemDeErro } from '@/api/http'
import ModalBase from '@/components/comum/ModalBase.vue'
import { usePermissao } from '@/composables/usePermissao'
import { useDialogoStore } from '@/stores/dialogo'
import { acessoApi, agruparPorModulo, type Perfil, type Permissao } from '@/services/acesso/acesso'

const props = defineProps<{ perfil: Perfil | null; catalogo: Permissao[] }>()
const emit = defineEmits<{ fechar: []; salvo: [texto: string] }>()

const { pode } = usePermissao()
const novo = computed(() => props.perfil === null)
const grupos = computed(() => agruparPorModulo(props.catalogo))

const form = reactive({
  nome: props.perfil?.nome ?? '',
  descricao: props.perfil?.descricao ?? '',
  permissoes: new Set<string>(props.perfil?.permissoes ?? []),
})
const erros = ref<Record<string, string>>({})
const erroGeral = ref('')
const salvando = ref(false)

function alternar(codigo: string) {
  if (form.permissoes.has(codigo)) form.permissoes.delete(codigo)
  else form.permissoes.add(codigo)
  // sem VER o módulo não aparece no menu: marcar qualquer ação marca o VER junto
  const modulo = codigo.split('_')[0]
  if (form.permissoes.has(codigo) && !codigo.endsWith('_VER')) form.permissoes.add(`${modulo}_VER`)
  if (!form.permissoes.has(codigo) && codigo.endsWith('_VER')) {
    for (const p of [...form.permissoes]) if (p.startsWith(`${modulo}_`)) form.permissoes.delete(p)
  }
}

/** Liga/desliga todas as permissões de um módulo de uma vez. */
function alternarModulo(itens: Permissao[]) {
  const todas = itens.every((p) => form.permissoes.has(p.codigo))
  for (const p of itens) {
    if (todas) form.permissoes.delete(p.codigo)
    else form.permissoes.add(p.codigo)
  }
}
const total = computed(() => form.permissoes.size)

async function salvar() {
  salvando.value = true
  erros.value = {}
  erroGeral.value = ''
  const corpo = { nome: form.nome, descricao: form.descricao, permissoes: [...form.permissoes] }
  try {
    if (novo.value) await acessoApi.criarPerfil(corpo)
    else await acessoApi.atualizarPerfil(props.perfil!.id, { ...corpo, version: props.perfil!.version })
    emit('salvo', novo.value ? 'Perfil criado' : 'Perfil atualizado')
  } catch (e) {
    erros.value = camposDoErro(e)
    if (!Object.keys(erros.value).length) erroGeral.value = mensagemDeErro(e)
  } finally {
    salvando.value = false
  }
}

const dialogo = useDialogoStore()

async function excluir() {
  if (!(await dialogo.confirmar('Excluir perfil', `Excluir o perfil "${props.perfil?.nome}"?`))) return
  salvando.value = true
  try {
    await acessoApi.excluirPerfil(props.perfil!.id)
    emit('salvo', 'Perfil excluído')
  } catch (e) {
    erroGeral.value = mensagemDeErro(e)
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase :titulo="novo ? 'Novo perfil' : 'Editar perfil'" :subtitulo="`${total} de ${catalogo.length} permissões ligadas`" largura="760px" @fechar="emit('fechar')">
    <form id="form-perfil" class="form-aj" novalidate @submit.prevent="salvar">
      <div class="duas-aj">
        <label class="campo">
          <span class="campo-rotulo">Nome</span>
          <input v-model="form.nome" class="entrada grande" maxlength="60" autocomplete="off" placeholder="Ex.: Garçom" :aria-invalid="!!erros.nome" />
          <span class="campo-erro">{{ erros.nome }}</span>
        </label>
        <label class="campo">
          <span class="campo-rotulo">Descrição <i>(opcional)</i></span>
          <input v-model="form.descricao" class="entrada grande" maxlength="300" autocomplete="off" placeholder="Ex.: Vendas e contas" />
        </label>
      </div>

      <div class="modulos">
        <section v-for="g in grupos" :key="g.modulo" class="modulo">
          <label class="modulo-cab">
            <span>
              <strong>{{ g.nome }}</strong>
              <small>{{ g.itens.filter((p) => form.permissoes.has(p.codigo)).length }} de {{ g.itens.length }}</small>
            </span>
            <input type="checkbox" :checked="g.itens.every((p) => form.permissoes.has(p.codigo))" :aria-label="`Todas de ${g.nome}`" @change="alternarModulo(g.itens)" />
            <span class="trilho-chave" aria-hidden="true"><i /></span>
          </label>
          <label v-for="p in g.itens" :key="p.codigo" class="permissao">
            <span>{{ p.descricao }}</span>
            <input type="checkbox" :checked="form.permissoes.has(p.codigo)" @change="alternar(p.codigo)" />
            <span class="marca" aria-hidden="true">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7" /></svg>
            </span>
          </label>
        </section>
      </div>
      <p class="explica">Ligar qualquer ação de um módulo liga também o "ver" dele (sem ver, o módulo nem aparece no menu).</p>
      <p v-if="erroGeral || erros.permissoes" class="erro-geral" role="alert">{{ erroGeral || erros.permissoes }}</p>
      <button v-if="!novo && pode('USUARIOS_EXCLUIR')" type="button" class="link-perigo" :disabled="salvando" @click="excluir">Excluir perfil</button>
    </form>

    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="submit" form="form-perfil" class="bt bt-primario acao" :disabled="salvando">{{ novo ? 'Criar perfil' : 'Salvar' }}</button>
    </template>
  </ModalBase>
</template>

<style scoped src="../configuracoes/ajustes.css"></style>
<style scoped>
.modulos {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
  align-items: start;
}
.modulo {
  display: grid;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
  overflow: hidden;
}
.modulo-cab {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px 14px;
  background: var(--cor-painel-2);
  cursor: pointer;
}
.modulo-cab > span:first-child {
  flex: 1;
  display: grid;
  gap: 1px;
}
.modulo-cab strong {
  font-size: 14px;
}
.modulo-cab small {
  font-size: 12px;
  color: var(--cor-texto-apagado);
}
.modulo-cab input,
.permissao input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}
.permissao {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border-top: 1px solid var(--cor-linha);
  font-size: 13px;
  cursor: pointer;
}
.permissao > span:first-child {
  flex: 1;
}
.marca {
  flex: none;
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border: 1.5px solid var(--cor-linha);
  border-radius: 7px;
  color: transparent;
  transition: background var(--transicao), border-color var(--transicao);
}
input:checked + .marca {
  border-color: var(--cor-texto);
  background: var(--cor-texto);
  color: var(--cor-fundo);
}
input:focus-visible + .marca {
  outline: 2px solid var(--cor-texto);
  outline-offset: 2px;
}
.erro-geral {
  margin: 0;
  color: var(--cor-perigo);
}
@media (max-width: 700px) {
  .modulos {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
