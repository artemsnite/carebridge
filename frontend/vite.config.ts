import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import { tanstackRouter } from '@tanstack/router-plugin/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

export default defineConfig({
  plugins: [
    // генерирует src/routeTree.gen.ts из файлов в src/routes
    tanstackRouter({
      target: 'react',
      autoCodeSplitting: true,
      // загрузчики тоже в чанках маршрутов: иначе каждый экран добавляет свой loader и его
      // запросы в точку входа, а её грузит и экран подопечного (PERF-03, ADR-019)
      codeSplittingOptions: {
        defaultBehavior: [
          ['loader'],
          ['component'],
          ['pendingComponent'],
          ['errorComponent'],
          ['notFoundComponent'],
        ],
      },
    }),
    react(),
    tailwindcss(),
  ],
  build: {
    // dist/.vite/manifest.json — по нему scripts/check-elder-bundle.mjs считает вес экрана (PERF-03)
    manifest: true,
  },
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: {
    port: 5173,
    // в разработке API берём с локального бэкенда; в продакшене то же делает nginx
    proxy: {
      '/api': {
        target: process.env.VITE_API_PROXY ?? 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: true,
    include: ['src/**/*.{test,spec}.{ts,tsx}'],
  },
})
