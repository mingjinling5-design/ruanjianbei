import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  build: {
    chunkSizeWarningLimit: 900,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (!id.includes('node_modules')) {
            return undefined
          }
          if (id.includes('element-plus') || id.includes('@element-plus')) {
            return 'vendor-element-plus'
          }
          if (id.includes('echarts') || id.includes('zrender')) {
            return 'vendor-echarts'
          }
          if (id.includes('vue-router') || id.includes('pinia') || id.includes('@vue')) {
            return 'vendor-vue'
          }
          return 'vendor-misc'
        }
      },
      onwarn(warning, warn) {
        if (warning.code === 'INVALID_ANNOTATION' && String(warning.message).includes('#__PURE__')) {
          return
        }
        warn(warning)
      }
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        bypass(req) {
          if (req.url?.startsWith('/api-interface.js')) {
            return req.url
          }
        }
      }
    }
  }
})
