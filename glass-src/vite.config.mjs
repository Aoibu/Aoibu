import { fileURLToPath } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Builds one script + one stylesheet into ../assets/lg/ for the static site.
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: { alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) } },
  define: { 'process.env.NODE_ENV': '"production"' },
  build: {
    outDir: '../assets/lg',
    emptyOutDir: true,
    target: 'es2020',
    cssCodeSplit: false,
    minify: true,
    lib: {
      entry: 'src/main.tsx',
      formats: ['iife'],
      name: 'AoibuLG',
      fileName: () => 'liquid-glass.js',
      cssFileName: 'liquid-glass',
    },
  },
})
