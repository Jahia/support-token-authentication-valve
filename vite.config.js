import {defineConfig} from 'vite';
import jahiaFederationPlugin from '@jahia/vite-federation-plugin';
import sbom from 'rollup-plugin-sbom';

export default defineConfig({
    build: {
        outDir: 'src/main/resources/javascript/apps'
    },
    css: {
        modules: {
            // Keep the plain class names of the webpack build (css-loader localIdentName '[local]')
            generateScopedName: '[local]'
        }
    },
    plugins: [
        jahiaFederationPlugin({
            exposes: {
                './init': './src/javascript/init.js'
            }
        }),
        sbom({specVersion: '1.4', outDir: 'bom'})
    ]
});
