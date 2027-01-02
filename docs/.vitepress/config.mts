import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vitepress'

type LocaleCode = 'zh-cn' | 'en' | 'zh-tw' | 'ja' | 'ko' | 'de' | 'fr' | 'es' | 'pt-br' | 'ru'

type LocaleUi = {
  label: string
  lang: string
  description: string
  nav: {
    home: string
    configuration: string
    commands: string
    permissions: string
    placeholders: string
    velocity: string
  }
  sidebar: {
    start: string
    usage: string
    velocity: string
    home: string
    configuration: string
    commands: string
    permissions: string
    placeholders: string
    velocityConfig: string
  }
  outline: string
  prev: string
  next: string
  darkMode: string
  menu: string
  backToTop: string
  footerMessage: string
  footerCopyright: string
  search: {
    buttonText: string
    buttonAriaLabel: string
    noResultsText: string
    resetButtonTitle: string
    selectText: string
    navigateText: string
    closeText: string
  }
}

const configDir = path.dirname(fileURLToPath(import.meta.url))
const localeCodes: LocaleCode[] = ['zh-cn', 'en', 'zh-tw', 'ja', 'ko', 'de', 'fr', 'es', 'pt-br', 'ru']
const ui = Object.fromEntries(
  localeCodes.map((code) => [
    code,
    JSON.parse(fs.readFileSync(path.join(configDir, 'locales', `${code}.json`), 'utf8')) as LocaleUi,
  ]),
) as Record<LocaleCode, LocaleUi>

function localeThemeConfig(code: LocaleCode) {
  const t = ui[code]
  const home = code === 'zh-cn' ? '/' : `/${code}/`
  const page = (name: string) => (code === 'zh-cn' ? `/${name}-zh` : `/${code}/${name}`)

  return {
    nav: [
      { text: t.nav.home, link: home },
      { text: t.nav.configuration, link: page('Configuration') },
      { text: t.nav.commands, link: page('Commands') },
      { text: t.nav.permissions, link: page('Permissions') },
      { text: t.nav.placeholders, link: page('Placeholders') },
      { text: t.nav.velocity, link: page('Velocity') },
    ],
    sidebar: [
      {
        text: t.sidebar.start,
        items: [
          { text: t.sidebar.home, link: home },
          { text: t.sidebar.configuration, link: page('Configuration') },
        ],
      },
      {
        text: t.sidebar.usage,
        items: [
          { text: t.sidebar.commands, link: page('Commands') },
          { text: t.sidebar.permissions, link: page('Permissions') },
          { text: t.sidebar.placeholders, link: page('Placeholders') },
        ],
      },
      {
        text: t.sidebar.velocity,
        items: [{ text: t.sidebar.velocityConfig, link: page('Velocity') }],
      },
    ],
    outline: { level: [2, 3] as [number, number], label: t.outline },
    docFooter: { prev: t.prev, next: t.next },
    darkModeSwitchLabel: t.darkMode,
    sidebarMenuLabel: t.menu,
    returnToTopLabel: t.backToTop,
    footer: { message: t.footerMessage, copyright: t.footerCopyright },
    search: {
      provider: 'local' as const,
      options: {
        translations: {
          button: {
            buttonText: t.search.buttonText,
            buttonAriaLabel: t.search.buttonAriaLabel,
          },
          modal: {
            noResultsText: t.search.noResultsText,
            resetButtonTitle: t.search.resetButtonTitle,
            footer: {
              selectText: t.search.selectText,
              navigateText: t.search.navigateText,
              closeText: t.search.closeText,
            },
          },
        },
      },
    },
    i18nRouting: false,
  }
}

const locales = Object.fromEntries(
  localeCodes.map((code) => {
    const t = ui[code]
    const key = code === 'zh-cn' ? 'root' : code
    return [
      key,
      {
        label: t.label,
        lang: t.lang,
        ...(code === 'zh-cn' ? {} : { link: `/${code}/` }),
        description: t.description,
        themeConfig: localeThemeConfig(code),
      },
    ]
  }),
)

export default defineConfig({
  base: '/EClean-modern/',
  lang: 'zh-CN',
  title: 'EClean Modern',
  description: ui['zh-cn'].description,
  head: [
    ['link', { rel: 'icon', type: 'image/svg+xml', href: '/EClean-modern/favicon.svg' }],
    ['meta', { name: 'theme-color', content: '#F6F6F6', media: '(prefers-color-scheme: light)' }],
    ['meta', { name: 'theme-color', content: '#0F0F10', media: '(prefers-color-scheme: dark)' }],
  ],
  lastUpdated: true,
  srcExclude: [
    'superpowers/**',
    'node_modules/**',
    'Changelog.md',
    'Changelog-zh.md',
    'Commands.md',
    'Configuration.md',
    'Permissions.md',
    'Placeholders.md',
    'Velocity.md',
  ],
  locales,
  themeConfig: {
    logo: {
      light: '/logo-light.svg',
      dark: '/logo-dark.svg',
      alt: 'EClean Modern',
    },
    siteTitle: 'EClean Modern',
    socialLinks: [
      { icon: 'github', link: 'https://github.com/MeowCat-Team/EClean-modern' },
    ],
    ...localeThemeConfig('zh-cn'),
  },
})
