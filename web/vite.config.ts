import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// In development, /v1 is proxied to the Rust API (docker compose exposes it on API_PORT, default 8088 here).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    host: true,
    proxy: { "/v1": process.env.API_URL || "http://localhost:8088" },
  },
});
