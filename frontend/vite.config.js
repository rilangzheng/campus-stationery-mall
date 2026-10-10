// AI辅助：本地开发同源代理；生产代理由部署配置另行提供。
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
export default defineConfig({
  plugins: [vue()],
  server: { port:5173, strictPort:true, proxy:{ '/api':{target:process.env.BACKEND_URL || 'http://127.0.0.1:18080'}, '/media':{target:process.env.BACKEND_URL || 'http://127.0.0.1:18080'} } }
})
