<script setup lang="ts">
import { useData } from 'vitepress'
import { computed, onBeforeUnmount, ref } from 'vue'

type Preview = {
  preview: string
  previewDetails: string
  copy: string
  copied: string
  copyError: string
}

const { frontmatter } = useData()
const t = computed(() => frontmatter.value.intro as Preview)
const command = '/eclean clean --preview'
const status = ref<'idle' | 'copied' | 'error'>('idle')
let timer: ReturnType<typeof setTimeout> | undefined

async function copy() {
  clearTimeout(timer)
  try {
    await navigator.clipboard.writeText(command)
    status.value = 'copied'
    timer = setTimeout(() => { status.value = 'idle' }, 2200)
  } catch {
    status.value = 'error'
  }
}

onBeforeUnmount(() => clearTimeout(timer))
</script>

<template>
  <figure class="quick-preview">
    <figcaption>
      <strong>{{ t.preview }}</strong>
      <span>{{ t.previewDetails }}</span>
    </figcaption>
    <div class="command">
      <code>{{ command }}</code>
      <button type="button" :aria-label="t.copy" :title="t.copy" @click="copy">
        <svg v-if="status === 'copied'" viewBox="0 0 24 24" aria-hidden="true"><path d="m5 12 4 4L19 6" /></svg>
        <svg v-else viewBox="0 0 24 24" aria-hidden="true"><rect x="8" y="8" width="12" height="12" rx="2" /><path d="M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h2" /></svg>
      </button>
    </div>
    <div role="status" :class="status === 'error' ? 'copy-error' : 'visually-hidden'">
      {{ status === 'error' ? t.copyError : status === 'copied' ? t.copied : '' }}
    </div>
  </figure>
</template>

<style scoped>
.quick-preview {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem 1rem;
  margin: 1rem 0 1.5rem;
  padding: 0.75rem 1rem;
  border-radius: 0.75rem;
  background: var(--vp-c-bg-soft);
  line-height: 1.5;
}

figcaption { flex: 1 1 13rem; font-size: 0.875rem; }
figcaption span { display: block; color: var(--vp-c-text-2); }

.command { display: flex; align-items: center; justify-content: space-between; gap: 0.25rem; max-width: 100%; }
.command code { padding: 0; background: transparent; font-size: 0.875rem; overflow-wrap: anywhere; }

.command button {
  display: grid;
  flex: 0 0 2.75rem;
  min-height: 2.75rem;
  place-items: center;
  border-radius: 0.5rem;
  color: var(--vp-c-text-2);
}

.command button:hover { background: var(--vp-c-bg-alt); color: var(--vp-c-text-1); }
.command button:active { background: var(--vp-c-default-2); }

svg { width: 1rem; height: 1rem; fill: none; stroke: currentColor; stroke-width: 1.5; stroke-linecap: round; stroke-linejoin: round; }
.copy-error { flex-basis: 100%; color: var(--vp-c-text-2); font-size: 0.875rem; }

@media (max-width: 35rem) {
  .command { width: 100%; }
}
</style>
