import process from 'node:process'
import { execSync } from 'node:child_process'
import { readFileSync } from 'node:fs'
import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

// Το commit hash από το git. Αν δεν υπάρχει git (π.χ. μέσα σε Docker), δες τη μεταβλητή COMMIT_HASH.
function gitHash() {
  try {
    return execSync('git rev-parse --short HEAD', { stdio: ['ignore', 'pipe', 'ignore'] }).toString().trim()
  } catch {
    return 'unknown'
  }
}

const pkg = JSON.parse(readFileSync(new URL('./package.json', import.meta.url), 'utf8'))

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return {
    plugins: [react()],
    define: {
      __APP_VERSION__: JSON.stringify(env.APP_VERSION || pkg.version),
      __COMMIT_HASH__: JSON.stringify(env.COMMIT_HASH || gitHash()),
    },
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