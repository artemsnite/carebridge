// Generates tree-shakeable React components from the Hugeicons "Bulk" SVG export.
//
//   pnpm icons ~/Downloads/Bulk
//
// Every icon becomes src/components/icons/bulk/<name>.ts exporting <Name>Icon, built with
// createBulkIcon from src/lib/create-bulk-icon.tsx. The folder is fully regenerated on each run.
// Colors are rewritten to currentColor (the duotone layer keeps its opacity),
// white backdrop/knockout shapes are dropped so icons work on any background,
// and full-viewBox clipPaths are unwrapped (inlined ids would collide in the DOM).

import fs from 'node:fs'
import path from 'node:path'

const SOURCE = process.argv[2]
if (!SOURCE) {
  console.error('usage: pnpm icons <path-to-Bulk-folder>')
  process.exit(1)
}
const OUT = path.join(import.meta.dirname, '..', 'src', 'components', 'icons', 'bulk')
const FACTORY = 'createBulkIcon'
const FACTORY_MODULE = '@/lib/create-bulk-icon'

// Near-black tones in the set that are meant to be the icon color.
const INK = new Set(['#141B34', '#2A353D'])
// #A1A4AE is #141B34 at ~40% on white — the secondary layer baked into a color.
const INK_SECONDARY = '#A1A4AE'

const LEADING_NUMBERS = {
  '1st': 'First',
  '2nd': 'Second',
  '3rd': 'Third',
  '3d': 'ThreeD',
  '4k': 'FourK',
}

const ATTR_RENAME = {
  'fill-rule': 'fillRule',
  'clip-rule': 'clipRule',
  'stroke-width': 'strokeWidth',
  'stroke-linecap': 'strokeLinecap',
  'stroke-linejoin': 'strokeLinejoin',
  'fill-opacity': 'fillOpacity',
}

function parseSvg(source) {
  const root = { tag: '#root', attrs: {}, children: [] }
  const stack = [root]
  const tokenRe = /<(\/?)([a-zA-Z]+)((?:\s+[a-zA-Z:-]+="[^"]*")*)\s*(\/?)>/g
  for (const [, closing, tag, rawAttrs, selfClosing] of source.matchAll(tokenRe)) {
    if (closing) {
      const node = stack.pop()
      if (node.tag !== tag) throw new Error(`mismatched </${tag}>`)
      continue
    }
    const attrs = Object.fromEntries(
      [...rawAttrs.matchAll(/([a-zA-Z:-]+)="([^"]*)"/g)].map((m) => [m[1], m[2]]),
    )
    const node = { tag, attrs, children: [] }
    stack.at(-1).children.push(node)
    if (!selfClosing) stack.push(node)
  }
  if (stack.length !== 1) throw new Error('unclosed tags')
  const svg = root.children[0]
  if (svg?.tag !== 'svg') throw new Error('no <svg> root')
  return svg
}

function convertIcon(svg, file) {
  let viewBox = svg.attrs.viewBox
  const [, , vbW, vbH] = viewBox.split(/\s+/).map(Number)
  const clipRects = new Map()
  for (const defs of svg.children.filter((c) => c.tag === 'defs')) {
    for (const clip of defs.children) {
      const rect = clip.children[0]
      if (clip.tag !== 'clipPath' || clip.children.length !== 1 || rect.tag !== 'rect') {
        throw new Error(`${file}: unsupported <defs> content`)
      }
      clipRects.set(clip.attrs.id, rect)
    }
  }

  // Source root has fill="none"; track the inherited fill so shapes without
  // their own fill stay unfilled once the root switches to currentColor.
  const convertChildren = (children, inheritedFill) =>
    children.flatMap((child) => {
      if (child.tag === 'defs') return []
      const attrs = { ...child.attrs }

      if (child.tag === 'g' && attrs['clip-path']) {
        const id = attrs['clip-path'].match(/^url\(#(.+)\)$/)?.[1]
        const rect = clipRects.get(id)
        if (!rect || Number(rect.attrs.width) !== 24 || Number(rect.attrs.height) !== 24) {
          throw new Error(`${file}: clipPath is not a plain 24x24 rect`)
        }
        const [tx = 0, ty = 0] = (rect.attrs.transform?.match(/translate\(([^)]*)\)/)?.[1] ?? '')
          .split(/[\s,]+/)
          .filter(Boolean)
          .map(Number)
        if (vbW !== 24 || vbH !== 24 || tx !== 0 || ty !== 0) viewBox = `${tx} ${ty} 24 24`
        delete attrs['clip-path']
        if (Object.keys(attrs).length === 0) return convertChildren(child.children, inheritedFill)
      }

      if (attrs.fill === 'white') {
        if (child.children.length) throw new Error(`${file}: white <${child.tag}> with children`)
        return []
      }

      let ownFill = attrs.fill ?? inheritedFill
      if (INK.has(ownFill)) ownFill = 'currentColor'
      if (ownFill === INK_SECONDARY) {
        ownFill = 'currentColor'
        if (attrs.opacity) throw new Error(`${file}: secondary color with opacity`)
        attrs.opacity = '0.4'
      }
      if (ownFill !== 'none' && ownFill !== 'currentColor') {
        throw new Error(`${file}: unexpected fill ${ownFill}`)
      }
      delete attrs.fill
      // Groups never paint themselves; only shapes need an explicit "none".
      if (ownFill === 'none' && child.tag !== 'g') attrs.fill = 'none'
      if (child.tag === 'g' && child.attrs.fill) throw new Error(`${file}: <g> with its own fill`)

      if (attrs.stroke) {
        if (!INK.has(attrs.stroke)) throw new Error(`${file}: unexpected stroke ${attrs.stroke}`)
        attrs.stroke = 'currentColor'
      }

      const out = {}
      for (const [key, value] of Object.entries(attrs)) {
        const name = ATTR_RENAME[key] ?? key
        if (name.includes('-')) throw new Error(`${file}: unhandled attribute ${key}`)
        out[name] = /^(opacity|strokeWidth|fillOpacity|cx|cy|r|x|y|width|height|rx|ry)$/.test(name)
          ? Number(value)
          : value
      }
      // Children of a node that resolved to fill="none" inherit "none" again.
      const kids = convertChildren(child.children, ownFill === 'none' ? 'none' : 'currentColor')
      return [kids.length ? [child.tag, out, kids] : [child.tag, out]]
    })

  const node = convertChildren(svg.children, svg.attrs.fill ?? 'black')
  return { viewBox, node }
}

function kebab(fileName) {
  return fileName
    .toLowerCase()
    .replace(/&/g, '-and-')
    .replace(/\+/g, '-plus')
    .replace(/[\s_]+/g, '-')
    .replace(/-+/g, '-')
    .replace(/^-|-$/g, '')
}

function componentName(name) {
  const parts = name.split('-')
  if (/^\d/.test(parts[0])) {
    if (!LEADING_NUMBERS[parts[0]]) throw new Error(`${name}: add "${parts[0]}" to LEADING_NUMBERS`)
    parts[0] = LEADING_NUMBERS[parts[0]]
  }
  const pascal = parts.map((p) => p[0].toUpperCase() + p.slice(1)).join('')
  if (!/^[A-Z][A-Za-z0-9]*$/.test(pascal)) throw new Error(`${name}: invalid identifier ${pascal}`)
  return `${pascal}Icon`
}

// Generated files follow the project's Biome style: single quotes, no semicolons, 2 spaces.
const literal = (value) =>
  typeof value === 'string'
    ? `'${value.replace(/\\/g, '\\\\').replace(/'/g, "\\'")}'`
    : String(value)

const serialize = (node, indent = '') =>
  `[${node
    .map(([tag, attrs, kids]) => {
      const props = Object.entries(attrs)
        .map(([k, v]) => `${k}: ${literal(v)}`)
        .join(', ')
      return `\n${indent}  ['${tag}', { ${props} }${kids ? `, ${serialize(kids, `${indent}  `)}` : ''}],`
    })
    .join('')}\n${indent}]`

const files = fs
  .readdirSync(SOURCE, { recursive: true })
  .filter((f) => f.endsWith('.svg'))
  .sort()
  .map((rel) => ({ rel, category: path.dirname(rel), name: kebab(path.basename(rel, '.svg')) }))

// Different icons share a file name across categories (e.g. "angle" in
// Mathematics vs Smiley Emojis) — disambiguate all of them by category.
const counts = Map.groupBy(files, (f) => f.name)
for (const f of files) {
  if (counts.get(f.name).length > 1) f.name = `${f.name}-${kebab(f.category)}`
}
const seen = new Set()
for (const f of files) {
  if (seen.has(f.name)) throw new Error(`name collision: ${f.name}`)
  seen.add(f.name)
}

fs.rmSync(OUT, { recursive: true, force: true })
fs.mkdirSync(OUT, { recursive: true })

for (const f of files) {
  const { viewBox, node } = convertIcon(
    parseSvg(fs.readFileSync(path.join(SOURCE, f.rel), 'utf8')),
    f.rel,
  )
  const component = componentName(f.name)
  const viewBoxArg = viewBox === '0 0 24 24' ? '' : `, ${literal(viewBox)}`
  fs.writeFileSync(
    path.join(OUT, `${f.name}.ts`),
    `// Generated by scripts/generate-bulk-icons.mjs from "${f.rel}". Do not edit.\n` +
      `import { ${FACTORY} } from '${FACTORY_MODULE}'\n\n` +
      `export const ${component} = ${FACTORY}('${component}', ${serialize(node)}${viewBoxArg})\n`,
  )
}

console.log(`generated ${files.length} icons into ${path.relative(process.cwd(), OUT)}`)
