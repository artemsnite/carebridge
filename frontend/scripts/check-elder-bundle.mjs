// PERF-03: JS экрана подопечного — не больше 150 КБ gzip.
// Считаем всё, что браузер загрузит, открыв /elder/<круг>: точку входа, корневой маршрут,
// загрузчик и компонент экрана со всеми статическими импортами. Запускать после `pnpm build`.
import { readFileSync } from 'node:fs'
import { join } from 'node:path'
import { gzipSync } from 'node:zlib'

const LIMIT_KB = 150
const ELDER = 'src/routes/elder/$circleId/index.tsx'
const dist = new URL('../dist/', import.meta.url).pathname
const manifest = JSON.parse(readFileSync(join(dist, '.vite/manifest.json'), 'utf8'))

const roots = Object.keys(manifest).filter(
  (key) =>
    manifest[key].isEntry ||
    key.startsWith('src/routes/__root.tsx') ||
    key === `${ELDER}?tsr-split=component` ||
    key === `${ELDER}?tsr-split=loader`,
)
if (!roots.some((key) => key.includes('elder'))) {
  console.error('В manifest нет чанка экрана подопечного — проверьте путь маршрута')
  process.exit(1)
}

const files = new Set()
const visit = (key) => {
  const chunk = manifest[key]
  if (!chunk || files.has(chunk.file)) return
  files.add(chunk.file)
  for (const next of chunk.imports ?? []) visit(next)
}
roots.forEach(visit)

let total = 0
for (const file of [...files].filter((name) => name.endsWith('.js'))) {
  total += gzipSync(readFileSync(join(dist, file)), { level: 9 }).length
}
const kb = total / 1024
console.log(
  `Экран подопечного: ${kb.toFixed(1)} КБ JS gzip из ${files.size} файлов (лимит ${LIMIT_KB} КБ)`,
)
if (kb > LIMIT_KB) {
  console.error('Больше лимита PERF-03: уберите тяжёлое из точки входа или из экрана подопечного')
  process.exit(1)
}
