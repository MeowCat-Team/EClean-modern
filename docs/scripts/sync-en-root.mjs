import { readFile, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const docsDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const pages = ['Configuration', 'Commands', 'Permissions', 'Placeholders', 'Velocity']

for (const name of pages) {
  const source = path.join(docsDir, 'en', `${name}.md`)
  const target = path.join(docsDir, `${name}.md`)
  const text = await readFile(source, 'utf8')
  await writeFile(target, text.replaceAll('](index.md)', '](en/index.md)'))
}

console.log(`Synced ${pages.length} English docs to docs root.`)
