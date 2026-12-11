import basicSsl from '@vitejs/plugin-basic-ssl'
import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// In development /api is proxied through the Vite server, so the browser only
// talks to one origin. This keeps the Spring Boot session cookie (JSESSIONID)
// first-party, which matters in GitHub Codespaces where each forwarded port is
// a different site.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const target = env.VITE_BACKEND_URL || 'http://localhost:8080'

  const backend = { target, changeOrigin: false, xfwd: true }
  // ISS-04: browsers allow the camera only on HTTPS or localhost. Set VITE_DEV_HTTPS=true
  // to serve the dev server over HTTPS (self-signed) so a phone on the same network can scan.
  const https = env.VITE_DEV_HTTPS === 'true'

  return {
    plugins: https ? [react(), basicSsl()] : [react()],
    server: {
      port: 5173,
      host: true,
      proxy: {
        '/api': backend,
      },
    },
  }
})
