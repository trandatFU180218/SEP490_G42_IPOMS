/**
 * `npm test`: runs src/**\/*.test.ts with node:test. Vite (already a dependency) loads the files so the `@/` alias and
 * TypeScript work the same as in the app; no test framework to install. Optional args filter the files by substring.
 * TZ is forced to UTC so the factory-time tests cannot pass only because the machine is in Vietnam.
 */
import { readdirSync } from 'node:fs'
import { join, relative, sep } from 'node:path'
import { fileURLToPath } from 'node:url'
import { createServer } from 'vite'

process.env.TZ = 'UTC'
const root = fileURLToPath(new URL('..', import.meta.url))
const filters = process.argv.slice(2)

function findTests(dir) {
  return readdirSync(dir, { withFileTypes: true }).flatMap(entry => {
    const path = join(dir, entry.name)
    if (entry.isDirectory()) return entry.name === 'node_modules' ? [] : findTests(path)
    return entry.name.endsWith('.test.ts') ? [path] : []
  })
}

const files = findTests(join(root, 'src'))
  .map(path => '/' + relative(root, path).split(sep).join('/'))
  .filter(path => !filters.length || filters.some(filter => path.includes(filter)))
if (!files.length) {
  console.error('No test files found.')
  process.exit(1)
}

const server = await createServer({
  root, configFile: join(root, 'vite.config.ts'), mode: 'test', logLevel: 'error', appType: 'custom',
  server: { middlewareMode: true, hmr: false }, cacheDir: join(root, 'node_modules', '.vite-test'),
})
try {
  // Loading a file registers its tests; node:test runs them once the event loop is free.
  for (const file of files) await server.ssrLoadModule(file)
} finally {
  await server.close()
}
