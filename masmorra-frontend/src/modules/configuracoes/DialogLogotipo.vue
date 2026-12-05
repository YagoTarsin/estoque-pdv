<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { mensagemDeErro } from '@/api/http'
import ImagemDrop from '@/components/comum/ImagemDrop.vue'
import ModalBase from '@/components/comum/ModalBase.vue'
import { marcaApi } from '@/services/config/marca'
import { comprimirImagem, estoqueApi } from '@/services/estoque/estoque'
import { useAvisoStore } from '@/stores/aviso'
import { useDialogoStore } from '@/stores/dialogo'
import { useMarcaStore } from '@/stores/marca'
import logoPadrao from '@/assets/img/logo.png'

/** Logotipo do bar: aparece no login e no menu. Arraste, cole (Ctrl+V) ou escolha a imagem; dá para voltar ao padrão. */
const emit = defineEmits<{ fechar: [] }>()
const marca = useMarcaStore()
const dialogo = useDialogoStore()
const aviso = useAvisoStore()
const arquivo = ref<File | null>(null)
const previa = ref<string | null>(null)
const salvando = ref(false)

const personalizado = computed(() => !!marca.marca?.logoKey)

onMounted(() => void marca.carregar())

function escolhido(f: File) {
  arquivo.value = f
  previa.value = URL.createObjectURL(f)
}

async function salvar() {
  if (!arquivo.value) return emit('fechar')
  salvando.value = true
  try {
    // o logotipo vai como está (mantém o PNG transparente); só imagem muito grande é reduzida
    const enviar = arquivo.value.size > 4 * 1024 * 1024 ? await comprimirImagem(arquivo.value, 800) : arquivo.value
    const chave = await estoqueApi.enviarFoto(enviar)
    await marcaApi.trocarLogo(chave)
    await marca.carregar()
    aviso.sucesso('Logotipo atualizado')
    emit('fechar')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}

async function voltarAoPadrao() {
  if (!(await dialogo.confirmar('Logotipo padrão', 'Voltar a usar o logotipo padrão do sistema?'))) return
  salvando.value = true
  try {
    await marcaApi.trocarLogo(null)
    await marca.carregar()
    aviso.sucesso('Logotipo padrão de volta')
    emit('fechar')
  } catch (e) {
    aviso.erro(mensagemDeErro(e))
  } finally {
    salvando.value = false
  }
}
</script>

<template>
  <ModalBase titulo="Logotipo" subtitulo="Aparece no login e no menu" largura="620px" @fechar="emit('fechar')">
    <div class="logotipo">
      <section class="atual">
        <span class="rotulo">Agora</span>
        <div class="quadro"><img :src="previa ?? marca.logo" alt="Logotipo" /></div>
        <small>{{ previa ? 'Nova imagem (ainda não salva)' : personalizado ? 'Logotipo do bar' : 'Logotipo padrão' }}</small>
      </section>
      <section class="nova">
        <span class="rotulo">Nova imagem</span>
        <ImagemDrop :chave="null" altura="240px" @escolhido="escolhido" />
        <small>PNG com fundo transparente fica melhor. Arraste, cole (Ctrl+V) ou clique para escolher.</small>
      </section>
    </div>
    <button v-if="personalizado && !previa" type="button" class="padrao" :disabled="salvando" @click="voltarAoPadrao">
      <img :src="logoPadrao" alt="" /> Voltar ao logotipo padrão
    </button>
    <template #rodape>
      <button type="button" class="bt acao" @click="emit('fechar')">Cancelar</button>
      <button type="button" class="bt bt-primario acao" :disabled="salvando || !arquivo" @click="salvar">Salvar logotipo</button>
    </template>
  </ModalBase>
</template>

<style scoped>
.logotipo {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  gap: 18px;
}
.atual,
.nova {
  display: grid;
  align-content: start;
  gap: 8px;
}
.rotulo {
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0.04em;
  text-transform: uppercase;
  color: var(--cor-texto-apagado);
}
.quadro {
  display: grid;
  place-items: center;
  height: 240px;
  overflow: hidden;
  padding: 18px;
  border: 1px solid var(--cor-linha);
  border-radius: var(--raio-l);
  background: var(--cor-carrinho);
}
.quadro img {
  width: 100%;
  height: 100%;
  min-height: 0;
  object-fit: contain;
}
small {
  font-size: 12px;
  line-height: 1.4;
  color: var(--cor-texto-apagado);
}
.padrao {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 16px;
  padding: 8px 12px;
  border: 1px solid var(--cor-linha);
  border-radius: 12px;
  background: none;
  color: var(--cor-texto);
  font-family: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}
.padrao img {
  width: 28px;
  height: 28px;
  object-fit: contain;
}
.acao {
  min-width: 150px;
  height: 46px;
  border-radius: 14px;
  font-weight: 600;
}
@media (max-width: 700px) {
  .logotipo {
    grid-template-columns: minmax(0, 1fr);
  }
  .quadro {
    height: 160px;
  }
  .acao {
    min-width: 0;
  }
}
</style>
