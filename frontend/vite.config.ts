import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// The dev server forwards API calls to the Spring Boot backend.
export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
