import DefaultTheme from 'vitepress/theme'
import DocsHome from './DocsHome.vue'
import QuickPreview from './QuickPreview.vue'
import './custom.css'

export default {
  extends: DefaultTheme,
  enhanceApp({ app }: Parameters<NonNullable<typeof DefaultTheme.enhanceApp>>[0]) {
    app.component('docs-home', DocsHome)
    app.component('QuickPreview', QuickPreview)
  },
}
