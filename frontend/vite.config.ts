import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // 개발 중에는 /api 요청을 백엔드(./gradlew run, 8080)로 넘긴다.
    // 브라우저 입장에서는 프론트와 같은 주소(localhost:5173)라서 세션 쿠키가 그대로 오간다.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
