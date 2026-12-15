import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// Use the same-origin /api path in production; proxy it to Spring Boot in development.
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': {
        target: process.env.VITE_DEV_API_TARGET || 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
