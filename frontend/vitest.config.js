import { fileURLToPath } from 'node:url'
import { mergeConfig, defineConfig, configDefaults } from 'vitest/config'
import viteConfig from './vite.config.js'

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      environment: 'jsdom',
      exclude: [...configDefaults.exclude, 'e2e/**'],
      root: fileURLToPath(new URL('./', import.meta.url)),
      // 모든 테스트의 mount에 Vuetify를 등록하고, jsdom에 없는 브라우저 기능을 채운다
      setupFiles: ['./vitest.setup.js'],
      // Vuetify는 CSS를 import하는 ESM이라 Vitest가 직접 변환해야 한다
      server: {
        deps: {
          inline: ['vuetify'],
        },
      },
    },
  }),
)
