import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  build: {
    rolldownOptions: {
      output: {
        // 라이브러리(React, React Router, TanStack Query 등)를 앱 코드와 다른 파일로 나눈다.
        // 라이브러리는 자주 바뀌지 않아서, 앱만 다시 배포해도 방문자는 브라우저에 저장해 둔 라이브러리 파일을 그대로 쓴다.
        codeSplitting: {
          groups: [{ name: 'vendor', test: /node_modules/ }],
        },
      },
    },
  },
  server: {
    // 개발 중에는 /api 요청을 백엔드(./gradlew run, 8080)로 넘긴다.
    // 브라우저 입장에서는 프론트와 같은 주소(localhost:5173)라서 세션 쿠키가 그대로 오간다.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
