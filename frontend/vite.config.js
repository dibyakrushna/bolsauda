import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";
export default defineConfig(({ mode }) => {
    const env = loadEnv(mode, "..", "");
    const devPort = Number(env.FRONTEND_DEV_PORT) || 5173;
    const backendPort = Number(env.BACKEND_PORT) || 8080;
    const proxyTarget = (env.BACKEND_BASE_URL || "").trim() || `http://localhost:${backendPort}`;
    return {
        envDir: "..",
        plugins: [react()],
        server: {
            port: devPort,
            proxy: {
                "/api": proxyTarget,
            },
        },
    };
});
