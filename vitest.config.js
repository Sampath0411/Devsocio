import { defineConfig } from 'vitest/config'

// Pure helper tests under src/lib/__tests__. Node environment by default;
// sanitize.test.js opts into jsdom via its own @vitest-environment docblock.
export default defineConfig({
  test: {
    environment: 'node',
    include: ['src/lib/__tests__/**/*.test.js'],
  },
})
