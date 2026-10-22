import { createApp } from 'vue'
import App from './App.vue'
import router from './router/index.js'
import './style.css'
import './auth.css'
import './cart.css'
import './order.css'
import './ui.css'
createApp(App).use(router).mount('#app')
