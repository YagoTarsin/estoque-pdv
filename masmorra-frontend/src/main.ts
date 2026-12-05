import { createPinia } from 'pinia'
import { createApp } from 'vue'
import { vDinheiro } from './directives/dinheiro'
import App from './App.vue'
import router from './router'
import { useTerminalStore } from './stores/terminal'
import './assets/styles/temas.css'
import './assets/styles/tokens.css'
import './assets/styles/base.css'

const app = createApp(App).use(createPinia()).use(router)
app.directive('dinheiro', vDinheiro)
useTerminalStore().aplicarTema()
app.mount('#app')
