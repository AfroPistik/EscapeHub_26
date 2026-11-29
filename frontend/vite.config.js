import process from 'node:process'
import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return {
    plugins: [react()],
    server: {
      proxy: {
        '/api': {
          target: env.API_TARGET || 'http://localhost:4010', // mock από προεπιλογή
          changeOrigin: true,
          configure: proxy => {
            // το backend βλέπει το request ως same-origin (χωρίς CORS έλεγχο)
            proxy.on('proxyReq', proxyReq => proxyReq.removeHeader('origin'))
          },
        },
      },
    },
    test: { environment: 'jsdom', globals: true, setupFiles: './src/setupTests.js' },
  }
})