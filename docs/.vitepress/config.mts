import { defineConfig } from 'vitepress'

export default defineConfig({
  base: '/EClean-modern/',
  lang: 'zh-CN',
  title: 'EClean Modern',
  description: 'EClean Modern 中文文档：定时清理、保护规则、清理预览、共享垃圾桶、统计与 Velocity 集中配置。',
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
  themeConfig: {
    logo: {
      light: '/logo-light.svg',
      dark: '/logo-dark.svg',
      alt: 'EClean Modern',
    },
    siteTitle: 'EClean Modern',
    nav: [
      { text: '首页', link: '/' },
      { text: '配置说明', link: '/Configuration-zh' },
      { text: '命令与菜单', link: '/Commands-zh' },
      { text: '权限', link: '/Permissions-zh' },
      { text: '占位符', link: '/Placeholders-zh' },
      { text: 'Velocity', link: '/Velocity-zh' },
    ],
    sidebar: [
      {
        text: '开始',
        items: [
          { text: '首页', link: '/' },
          { text: '配置说明', link: '/Configuration-zh' },
        ],
      },
      {
        text: '使用',
        items: [
          { text: '命令与菜单', link: '/Commands-zh' },
          { text: '权限', link: '/Permissions-zh' },
          { text: '占位符', link: '/Placeholders-zh' },
        ],
      },
      {
        text: 'Velocity 代理',
        items: [{ text: 'Velocity 集中配置', link: '/Velocity-zh' }],
      },
    ],
    socialLinks: [
      { icon: 'github', link: 'https://github.com/MeowCat-Team/EClean-modern' },
    ],
    search: {
      provider: 'local',
      options: {
        translations: {
          button: {
            buttonText: '搜索文档',
            buttonAriaLabel: '搜索文档',
          },
          modal: {
            noResultsText: '没有找到相关内容',
            resetButtonTitle: '清除查询条件',
            footer: {
              selectText: '选择',
              navigateText: '切换',
              closeText: '关闭',
            },
          },
        },
      },
    },
    outline: {
      level: [2, 3],
      label: '本页目录',
    },
    docFooter: {
      prev: '上一页',
      next: '下一页',
    },
    darkModeSwitchLabel: '外观',
    sidebarMenuLabel: '菜单',
    returnToTopLabel: '回到顶部',
    footer: {
      message: 'EClean Modern 中文文档',
      copyright: '基于 EClean 开发',
    },
  },
})
