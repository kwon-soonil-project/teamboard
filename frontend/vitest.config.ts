import { fileURLToPath } from 'node:url'
import { mergeConfig, defineConfig, configDefaults } from 'vitest/config'
import viteConfig from './vite.config.ts'

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      environment: 'jsdom',
      exclude: [...configDefaults.exclude, 'e2e/**'],
      root: fileURLToPath(new URL('./', import.meta.url)),
      // Element Plus 자동 import 가 CSS 를 함께 불러오므로 테스트에서도 Vite 로 변환합니다.
      server: { deps: { inline: ['element-plus'] } },
    },
  }),
)
