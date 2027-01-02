<script setup lang="ts">
import { useData, withBase } from 'vitepress'
import { computed } from 'vue'

type Intro = { name: string; tagline: string; index: string }
type Resource = { title: string; details: string; link: string }

const { frontmatter, site } = useData()
const intro = computed(() => frontmatter.value.intro as Intro)
const resources = computed(() => frontmatter.value.resources as Resource[])

function resourceUrl(link: string) {
  if (!link.startsWith('/')) return link
  return withBase(site.value.cleanUrls || link.endsWith('/') ? link : `${link}.html`)
}
</script>

<template>
  <main class="docs-hub">
    <header class="masthead">
      <h1>{{ intro.name }}</h1>
      <p>{{ intro.tagline }}</p>
    </header>

    <div class="hub-grid">
      <nav class="resources" aria-labelledby="docs-index">
        <h2 id="docs-index">{{ intro.index }}</h2>
        <ul>
          <li v-for="resource in resources" :key="resource.link">
            <a :href="resourceUrl(resource.link)">
              <span class="resource-title">{{ resource.title }}</span>
              <svg v-if="resource.link.startsWith('/')" viewBox="0 0 16 16" aria-hidden="true"><path d="m6 4 4 4-4 4" /></svg>
              <svg v-else viewBox="0 0 16 16" aria-hidden="true"><path d="m4 12 8-8M5 4h7v7" /></svg>
              <span class="resource-detail">{{ resource.details }}</span>
            </a>
          </li>
        </ul>
      </nav>

      <article id="quick-start" class="guide" tabindex="-1">
        <Content class="vp-doc" />
      </article>
    </div>
  </main>
</template>

<style scoped>
.docs-hub {
  width: min(100% - 2 * var(--docs-page-gutter), var(--docs-hub-width));
  margin-inline: auto;
  padding: clamp(2rem, 4vw, 3.5rem) 0 4rem;
}

.masthead {
  padding-bottom: clamp(1.5rem, 3vw, 2.5rem);
  border-bottom: 1px solid var(--vp-c-divider);
}

.masthead h1 {
  font-size: clamp(2.125rem, 4.6vw, 3.375rem);
  font-weight: 680;
  letter-spacing: -0.048em;
  line-height: 1.09;
  text-wrap: balance;
}

.masthead p {
  max-width: 40rem;
  margin-top: 0.75rem;
  color: var(--vp-c-text-2);
  font-size: clamp(1rem, 1.5vw, 1.1875rem);
  line-height: 1.6;
  text-wrap: pretty;
}

.hub-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 2rem;
  align-items: start;
  padding-top: 1.5rem;
}

.guide { min-width: 0; scroll-margin-top: calc(var(--vp-nav-height) + 1.5rem); }
.guide :deep(.vp-doc h2:first-child) { margin-top: 0; }

.resources {
  min-width: 0;
  padding: 1rem;
  border-radius: 0.875rem;
  background: var(--vp-c-bg-alt);
}

.resources h2 {
  padding-inline: 0.5rem;
  margin-bottom: 0.25rem;
  font-size: 1rem;
  line-height: 1.4;
  font-weight: 650;
}

.resources ul {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0 0.5rem;
}

.resources a {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 0.25rem 0.5rem;
  min-height: 2.75rem;
  height: 100%;
  padding: 0.5rem;
  border-radius: 0.5rem;
}

.resources a:is(:hover, :focus-visible) { background: var(--vp-c-bg-soft); }
.resources a:active { background: var(--vp-c-default-3); }
.resources a:is(:hover, :focus-visible, :active) .resource-title { color: var(--vp-c-brand-1); }
.resource-title { font-weight: 600; font-size: 0.9375rem; line-height: 1.4; overflow-wrap: anywhere; }

.resources svg {
  width: 1rem;
  height: 1rem;
  color: var(--vp-c-text-3);
  fill: none;
  stroke: currentColor;
  stroke-width: 1.5;
  stroke-linecap: round;
  stroke-linejoin: round;
}

.resource-detail {
  display: none;
  grid-column: 1 / -1;
  color: var(--vp-c-text-2);
  font-size: 0.875rem;
  line-height: 1.55;
}

@media (min-width: 57rem) {
  .hub-grid {
    grid-template-columns: minmax(0, 1fr) clamp(17rem, 25vw, 22rem);
    column-gap: clamp(2rem, 4.5vw, 5rem);
    padding-top: 2rem;
  }

  .guide { grid-area: 1 / 1; }
  .resources { grid-area: 1 / 2; padding: 1.25rem; }
  .resources h2 { margin-bottom: 0.75rem; font-size: 1.125rem; }
  .resources ul { grid-template-columns: minmax(0, 1fr); }
  .resources a { height: auto; padding: 0.75rem 0.5rem; }
  .resource-title { font-size: 1rem; }
  .resource-detail { display: block; }
}

@media (prefers-contrast: more) {
  .resources { outline: 1px solid var(--vp-c-border); }
}
</style>
