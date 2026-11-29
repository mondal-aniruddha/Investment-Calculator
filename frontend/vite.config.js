import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'

/**
 * vite.config.js — Vite 8 / Rolldown configuration.
 *
 * Key changes from Vite 7:
 * - `rollupOptions.output.manualChunks` object form is removed in Vite 8.
 *   Code splitting is now configured via `build.rolldownOptions`.
 * - Browser targets are set explicitly for modern baseline.
 *
 * Backend proxy target is read from VITE_BACKEND_URL environment variable.
 * Falls back to http://localhost:8080 for local development.
 */
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const backendUrl = env.VITE_BACKEND_URL || 'http://localhost:8080'

  return {
    plugins: [react()],
    server: {
      port: 5173,
      proxy: {
        '/api': backendUrl,
        '/actuator': backendUrl,
      },
    },
    build: {
      outDir: 'dist',
      sourcemap: false,
      target: ['es2022', 'chrome105', 'firefox105', 'safari16'],
      rolldownOptions: {
        output: {
          // Split well-known large packages into separate cacheable chunks
          codeSplitting: {
            groups: [
              { name: 'vendor', test: /node_modules[\\/](react|react-dom|react-router)/ },
              { name: 'i18n', test: /node_modules[\\/](i18next|react-i18next)/ },
              { name: 'query', test: /node_modules[\\/]@tanstack[\\/]react-query/ },
            ],
          },
        },
      },
    },
    preview: {
      port: 4173,
      proxy: {
        '/api': backendUrl,
        '/actuator': backendUrl,
      },
    },
    test: {
      include: ['src/**/*.{test,spec}.{js,jsx}'],
      exclude: ['e2e/**', 'node_modules/**', 'dist/**'],
      // Explicit pool configuration for Vitest v5 on Node v26
      pool: 'vmForks',
    },
  }
})
