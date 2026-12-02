import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8079',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api(?=\/|$)/, ''),
      },
      // /ws 연결을 Spring 서버로 전달
      '/ws': {
        target: 'ws://127.0.0.1:8079',
        ws: true,
      },
    },
  },
})
