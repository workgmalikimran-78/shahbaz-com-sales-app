import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";
export default defineConfig({
    plugins: [react()],
    server: {
        port: 5173,
    },
    // sockjs-client (Phase 8's WebSocket notifications) references the Node-only `global` -
    // Vite's dev/build output otherwise leaves it undefined in the browser, crashing the whole
    // app before React even renders (confirmed live: a blank page with "global is not defined").
    // The top-level `define` alone does NOT reach dependency pre-bundling (optimizeDeps runs its
    // own esbuild pass) - confirmed live too: sockjs-client's pre-bundled chunk still had the
    // literal `global` identifier until this was added explicitly.
    define: {
        global: "globalThis",
    },
    optimizeDeps: {
        esbuildOptions: {
            define: {
                global: "globalThis",
            },
        },
    },
});
