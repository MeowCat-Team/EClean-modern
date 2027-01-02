import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const docsDir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const locales = ['en', 'zh-tw', 'ja', 'ko', 'de', 'fr', 'es', 'pt-br', 'ru']
const pages = ['index', 'Configuration', 'Commands', 'Permissions', 'Placeholders', 'Velocity']
const sourceNames = {
  index: 'index.md',
  Configuration: 'Configuration-zh.md',
  Commands: 'Commands-zh.md',
  Permissions: 'Permissions-zh.md',
  Placeholders: 'Placeholders-zh.md',
  Velocity: 'Velocity-zh.md',
}

const errors = []
const warnings = []

function metrics(text) {
  const lines = text.split(/\r?\n/)
  return {
    headings: lines.filter((line) => /^#{1,6}\s/.test(line)).length,
    fences: lines.filter((line) => /^```/.test(line)).length,
    tableSeparators: lines.filter((line) => /^\|\s*:?-{3,}/.test(line)).length,
  }
}

function keys(value, prefix = '') {
  if (!value || typeof value !== 'object' || Array.isArray(value)) return []
  return Object.entries(value).flatMap(([key, child]) => {
    const name = prefix ? `${prefix}.${key}` : key
    return child && typeof child === 'object' && !Array.isArray(child) ? [name, ...keys(child, name)] : [name]
  })
}

const zhUi = JSON.parse(fs.readFileSync(path.join(docsDir, '.vitepress', 'locales', 'zh-cn.json'), 'utf8'))
const expectedUiKeys = keys(zhUi).sort()

for (const locale of locales) {
  const uiPath = path.join(docsDir, '.vitepress', 'locales', `${locale}.json`)
  if (!fs.existsSync(uiPath)) {
    errors.push(`missing UI file: ${locale}.json`)
  } else {
    const ui = JSON.parse(fs.readFileSync(uiPath, 'utf8'))
    const actualKeys = keys(ui).sort()
    const missing = expectedUiKeys.filter((key) => !actualKeys.includes(key))
    const extra = actualKeys.filter((key) => !expectedUiKeys.includes(key))
    if (missing.length || extra.length) {
      errors.push(`${locale}.json key mismatch; missing=[${missing.join(', ')}] extra=[${extra.join(', ')}]`)
    }
  }

  for (const page of pages) {
    const sourcePath = path.join(docsDir, sourceNames[page])
    const targetPath = path.join(docsDir, locale, `${page}.md`)
    if (!fs.existsSync(targetPath)) {
      errors.push(`missing page: ${locale}/${page}.md`)
      continue
    }
    const sourceText = fs.readFileSync(sourcePath, 'utf8')
    const targetText = fs.readFileSync(targetPath, 'utf8')
    const sourceMetrics = metrics(sourceText)
    const targetMetrics = metrics(targetText)
    if (targetMetrics.fences % 2 !== 0) {
      errors.push(`odd number of code fences: ${locale}/${page}.md`)
    }
    for (const field of Object.keys(sourceMetrics)) {
      if (sourceMetrics[field] !== targetMetrics[field]) {
        warnings.push(
          `${locale}/${page}.md ${field}: source=${sourceMetrics[field]} target=${targetMetrics[field]}`,
        )
      }
    }
    const linkPattern = /\]\(([^)]+\.md)(?:#[^)]*)?\)/g
    for (const match of targetText.matchAll(linkPattern)) {
      const link = match[1]
      if (/^https?:/i.test(link)) continue
      if (locale !== 'zh-cn' && /-zh\.md$/i.test(link)) {
        errors.push(`${locale}/${page}.md still links to a Chinese source page: ${link}`)
        continue
      }
      const target = path.resolve(path.dirname(targetPath), link)
      if (!fs.existsSync(target)) {
        errors.push(`${locale}/${page}.md has a dead local link: ${link}`)
      }
    }
  }
}

for (const warning of warnings) console.log(`WARN  ${warning}`)
for (const error of errors) console.error(`ERROR ${error}`)
console.log(`Checked ${locales.length} locales, ${pages.length} pages each. Errors: ${errors.length}, warnings: ${warnings.length}.`)
if (errors.length) process.exit(1)
