import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// Dev proxy → tracker-service (8084). The SPA calls same-origin `/graphql` and `/api/...`,
// Vite forwards them to the backend, so there is no CORS to configure (see docs/DECISIONS.md).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/graphql': 'http://localhost:8084',
      '/api': 'http://localhost:8084',
      '/digest': 'http://localhost:8084',
    },
  },
});
