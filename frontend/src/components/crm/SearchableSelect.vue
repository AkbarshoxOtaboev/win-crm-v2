<template>
  <div ref="root" class="relative w-full min-w-0">
    <button
      ref="buttonEl"
      type="button"
      class="field-btn"
      :class="{ open: open, disabled }"
      :disabled="disabled"
      @click="toggle"
    >
      <span
        class="truncate"
        :class="selectedLabel ? 'text-gray-800 dark:text-white/90' : 'text-gray-400 dark:text-gray-500'"
      >
        {{ selectedLabel || placeholder || t('shared.selectPlaceholder') }}
      </span>
      <span class="field-trailing">
        <svg class="h-4 w-4 shrink-0 text-gray-400" viewBox="0 0 20 20" fill="currentColor">
          <path
            fill-rule="evenodd"
            d="M5.23 7.21a.75.75 0 011.06.02L10 11.17l3.71-3.94a.75.75 0 111.08 1.04l-4.25 4.5a.75.75 0 01-1.08 0l-4.25-4.5a.75.75 0 01.02-1.06z"
            clip-rule="evenodd"
          />
        </svg>
        <span v-if="$slots.action" class="field-action" @click.stop>
          <slot name="action" />
        </span>
      </span>
    </button>

    <Teleport to="body" :disabled="!floating">
    <div v-if="open" ref="menu" class="dropdown" :class="{ floating }" :style="floating ? menuStyle : undefined">
      <input
        ref="searchInput"
        v-model="query"
        type="text"
        class="search"
        autocomplete="off"
        :placeholder="searchPlaceholder || t('shared.searchPlaceholder')"
        @mousedown.stop
        @click.stop
        @keydown.esc.prevent="close"
        @keydown.enter.prevent="pickFirst"
      />
      <ul class="options">
        <li v-if="filtered.length === 0" class="empty">{{ t('common.notFound') }}</li>
        <li
          v-for="opt in visible"
          :key="opt.value"
          class="option"
          :class="{ active: Number(opt.value) === Number(modelValue) }"
          @mousedown.prevent="select(opt.value)"
        >
          {{ opt.label }}
        </li>
        <li v-if="hiddenCount > 0" class="more">{{ t('shared.moreResults', { count: hiddenCount }) }}</li>
      </ul>
    </div>
    </Teleport>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'

export interface SearchableOption {
  value: number
  label: string
  /** Extra text for search (e.g. phone, FIO) — not shown in the button */
  searchText?: string
}

const props = withDefaults(
  defineProps<{
    modelValue: number
    options: SearchableOption[]
    placeholder?: string
    searchPlaceholder?: string
    disabled?: boolean
    /** Max options shown while the search is empty; 0 = show all. */
    limit?: number
    /** Ro‘yxatni body ga chiqaradi: jadval ichida kesilib qolmaydi. */
    floating?: boolean
  }>(),
  {
    placeholder: '',
    searchPlaceholder: '',
    disabled: false,
    limit: 0,
    floating: false,
  },
)

const emit = defineEmits<{
  'update:modelValue': [value: number]
}>()

const { t } = useI18n()

const open = ref(false)
const query = ref('')
const root = ref<HTMLElement | null>(null)
const buttonEl = ref<HTMLElement | null>(null)
const menu = ref<HTMLElement | null>(null)
const searchInput = ref<HTMLInputElement | null>(null)
const menuStyle = ref<Record<string, string>>({})

const selectedLabel = computed(() => {
  const found = props.options.find((o) => Number(o.value) === Number(props.modelValue))
  return found?.label || ''
})

function normSearch(s: string) {
  return s
    .toLowerCase()
    .replace(/[`'’ʻʼ]/g, '')
    .replace(/\s+/g, ' ')
    .trim()
}

function compactSearch(s: string) {
  return s.toLowerCase().replace(/[`'’ʻʼ]/g, '').replace(/[\s._\-]+/g, '')
}

const filtered = computed(() => {
  const q = normSearch(query.value)
  if (!q) return props.options
  const qCompact = compactSearch(q)
  const qDigits = q.replace(/\D/g, '')
  const qHasLetters = /[a-zа-яё]/i.test(q)
  return props.options.filter((o) => {
    const raw = `${o.label} ${o.searchText || ''}`
    const hay = normSearch(raw)
    if (hay.includes(q)) return true
    if (qCompact && compactSearch(raw).includes(qCompact)) return true
    if (!qHasLetters && qDigits.length >= 1) {
      const digits = raw.replace(/\D/g, '')
      if (digits.includes(qDigits)) return true
    }
    return q.split(' ').filter(Boolean).every((token) => hay.includes(token))
  })
})

const visible = computed(() =>
  props.limit > 0 && !query.value.trim() ? filtered.value.slice(0, props.limit) : filtered.value,
)
const hiddenCount = computed(() => filtered.value.length - visible.value.length)

function placeMenu() {
  const btn = buttonEl.value
  if (!props.floating || !btn) return
  const r = btn.getBoundingClientRect()
  const below = window.innerHeight - r.bottom
  const upward = below < 240 && r.top > below
  menuStyle.value = {
    top: upward ? 'auto' : `${r.bottom + 4}px`,
    bottom: upward ? `${window.innerHeight - r.top + 4}px` : 'auto',
    left: `${r.left}px`,
    width: `${Math.max(r.width, 220)}px`,
  }
}

function toggle() {
  if (props.disabled) return
  open.value = !open.value
  if (open.value) {
    query.value = ''
    placeMenu()
    nextTick(() => searchInput.value?.focus())
  }
}

function close() {
  open.value = false
  query.value = ''
}

function select(value: number) {
  emit('update:modelValue', value)
  close()
}

function pickFirst() {
  const first = filtered.value[0]
  if (first) select(first.value)
}

function onDocClick(e: MouseEvent) {
  const target = e.target as Node
  if (root.value?.contains(target) || menu.value?.contains(target)) return
  close()
}

function onMove() {
  if (open.value) placeMenu()
}

watch(open, (v) => {
  if (v) {
    document.addEventListener('mousedown', onDocClick)
    window.addEventListener('scroll', onMove, true)
    window.addEventListener('resize', onMove)
  } else {
    document.removeEventListener('mousedown', onDocClick)
    window.removeEventListener('scroll', onMove, true)
    window.removeEventListener('resize', onMove)
  }
})

onBeforeUnmount(() => {
  document.removeEventListener('mousedown', onDocClick)
  window.removeEventListener('scroll', onMove, true)
  window.removeEventListener('resize', onMove)
})
onMounted(() => {})
</script>

<style scoped>
.field-btn {
  display: flex;
  height: 2.75rem;
  width: 100%;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  border-radius: 0.5rem;
  border: 1px solid #d1d5db;
  background: #fff;
  padding: 0 0.75rem;
  font-size: 0.875rem;
  text-align: left;
}
.field-btn.open {
  border-color: #465fff;
  box-shadow: 0 0 0 2px rgba(70, 95, 255, 0.15);
}
.field-trailing {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  gap: 0.25rem;
}
.field-action {
  display: inline-flex;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
}
.field-btn.disabled,
.field-btn:disabled {
  background: #f9fafb;
  color: #6b7280;
  cursor: not-allowed;
}
.dropdown.floating {
  position: fixed;
  z-index: 100050;
  margin-top: 0;
}
.dropdown {
  position: absolute;
  z-index: 50;
  margin-top: 0.25rem;
  width: 100%;
  overflow: hidden;
  border-radius: 0.5rem;
  border: 1px solid #e5e7eb;
  background: #fff;
  box-shadow: 0 10px 25px rgba(0, 0, 0, 0.08);
}
.search {
  height: 2.5rem;
  width: 100%;
  border: 0;
  border-bottom: 1px solid #f3f4f6;
  padding: 0 0.75rem;
  font-size: 0.875rem;
  outline: none;
}
.options {
  max-height: 14rem;
  overflow-y: auto;
  padding: 0.25rem;
}
.option {
  cursor: pointer;
  border-radius: 0.375rem;
  padding: 0.5rem 0.65rem;
  font-size: 0.875rem;
  color: #374151;
}
.option:hover,
.option.active {
  background: #eff4ff;
  color: #465fff;
}
.empty {
  padding: 0.75rem;
  text-align: center;
  font-size: 0.8125rem;
  color: #9ca3af;
}
.more {
  border-top: 1px solid #f3f4f6;
  margin-top: 0.25rem;
  padding: 0.5rem 0.65rem 0.35rem;
  font-size: 0.75rem;
  color: #9ca3af;
}
.dark .more {
  border-top-color: #1f2937;
  color: #6b7280;
}
.dark .field-btn {
  border-color: #344054;
  background: #111827;
}
.dark .field-btn.disabled,
.dark .field-btn:disabled {
  background: #1f2937;
  color: #9ca3af;
}
.dark .dropdown {
  border-color: #344054;
  background: #111827;
  box-shadow: 0 10px 25px rgba(0, 0, 0, 0.45);
}
.dark .search {
  border-bottom-color: #1f2937;
  background: #111827;
  color: rgba(255, 255, 255, 0.9);
}
.dark .search::placeholder {
  color: rgba(255, 255, 255, 0.35);
}
.dark .option {
  color: #d1d5db;
}
.dark .option:hover,
.dark .option.active {
  background: rgb(70 95 255 / 15%);
  color: #9cb0ff;
}
</style>
