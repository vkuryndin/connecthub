import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';
import { readFileSync } from 'node:fs';
const version = readFileSync(new URL('../VERSION', import.meta.url), 'utf8').trim();
const target = process.env.CONNECTHUB_DEV_API || 'http://127.0.0.1:8080';
export default defineConfig({
    plugins: [react()],
    // Preserve separate hashed assets, even for tiny avatars and the SVG mark.
    build: { assetsInlineLimit: 0, manifest: true, target: 'es2020' },
    define: { __APP_VERSION__: JSON.stringify(version) },
    server: { proxy: Object.fromEntries(['/api', '/actuator', '/swagger-ui', '/v3/api-docs'].map(path => [path, { target, changeOrigin: true }])) },
    test: { include: ['tests/**/*.test.ts'], environment: 'node' },
});
