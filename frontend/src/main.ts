import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import '@fortawesome/fontawesome-free/css/all.min.css'
import './styles/tailwind.css'
import 'element-plus/dist/index.css'
import App from './App.vue'
import router from './router'
import './styles/global.css'

const legacyHashPath = window.location.hash.match(/^#(\/(?:user|admin)(?:\/[^?]*)?)(\?.*)?$/)
if (legacyHashPath && !window.location.pathname.includes('/admin/index.html')) {
  window.history.replaceState(null, '', `${legacyHashPath[1]}${legacyHashPath[2] || ''}`)
}

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.use(ElementPlus)
app.mount('#app')
