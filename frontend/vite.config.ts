/// <reference types="vitest/config" />
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
  plugins: [react()],
  server: {
    // The backend runs on 8080; the browser only talks to the dev server.
    proxy: { '/api': 'http://localhost:8080' },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    // Style tests read the real stylesheet; other CSS stays off in tests.
    css: { include: [/index\.css/] },
  },
});
