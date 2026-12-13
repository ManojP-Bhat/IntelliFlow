import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// During development (and "npm run preview"), every request that starts with /api is forwarded to the Spring Boot backend.
const proxy = { '/api': { target: 'http://localhost:8080', changeOrigin: true } };

export default defineConfig({
  plugins: [react()],
  server: { port: 5173, proxy },
  preview: { port: 4173, proxy },
});
