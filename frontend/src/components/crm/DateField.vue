<script setup lang="ts">
import { computed, ref, useAttrs } from 'vue'
import { CalendarDays } from 'lucide-vue-next'

defineOptions({ inheritAttrs: false })

const props = withDefaults(
  defineProps<{
    /** Parent allaqachon ikonka qo‘ygan bo‘lsa (masalan field-with-icon) */
    hideIcon?: boolean
  }>(),
  { hideIcon: false },
)

const model = defineModel<string | null>({ default: '' })
const emit = defineEmits<{ change: [event: Event] }>()
const attrs = useAttrs()
const inputEl = ref<HTMLInputElement | null>(null)

const rootClass = computed(() => attrs.class)
const classText = computed(() => {
  const c = attrs.class
  if (Array.isArray(c)) return c.join(' ')
  if (c && typeof c === 'object') return Object.keys(c).filter((k) => (c as Record<string, unknown>)[k]).join(' ')
  return String(c || '')
})
/** field-with-icon — chapda tashqi ikonka bor, ichki ikonka kerak emas */
const showIcon = computed(() => !props.hideIcon && !classText.value.includes('field-with-icon'))

const inputAttrs = computed(() => {
  const { class: _class, ...rest } = attrs
  return rest
})

const iso = computed(() => {
  const value = model.value
  if (!value) return ''
  const match = String(value).match(/^(\d{4})-(\d{2})-(\d{2})/)
  return match ? `${match[1]}-${match[2]}-${match[3]}` : ''
})

const shown = computed(() => {
  const match = iso.value.match(/^(\d{4})-(\d{2})-(\d{2})$/)
  return match ? `${match[3]}.${match[2]}.${match[1]}` : ''
})

function onInput(event: Event) {
  model.value = (event.target as HTMLInputElement).value
}

function onChange(event: Event) {
  emit('change', event)
}

function openPicker() {
  const input = inputEl.value
  if (!input || input.disabled || input.readOnly) return
  try {
    if (typeof input.showPicker === 'function') {
      input.showPicker()
      return
    }
  } catch {
    /* ba'zi brauzerlar showPicker ni bloklaydi */
  }
  input.focus()
  input.click()
}
</script>

<template>
  <span
    class="date-field"
    :class="[rootClass, { 'has-icon': showIcon }]"
    role="button"
    tabindex="0"
    @click="openPicker"
    @keydown.enter.prevent="openPicker"
    @keydown.space.prevent="openPicker"
  >
    <span class="date-field-text" :class="{ 'is-empty': !shown }">{{ shown || 'kk.oo.yyyy' }}</span>
    <CalendarDays v-if="showIcon" class="date-field-icon" aria-hidden="true" />
    <input
      ref="inputEl"
      v-bind="inputAttrs"
      class="date-field-native"
      type="date"
      tabindex="-1"
      :value="iso"
      @input="onInput"
      @change="onChange"
    />
  </span>
</template>

<style scoped>
.date-field {
  position: relative;
  display: inline-flex;
  align-items: center;
  gap: 0.35rem;
  box-sizing: border-box;
  min-width: 7.5rem;
  color: inherit;
  cursor: pointer;
}
.date-field.has-icon {
  min-width: 8.5rem;
}
.date-field-text {
  pointer-events: none;
  flex: 1 1 auto;
  white-space: nowrap;
  font: inherit;
  font-weight: 600;
  color: #1f2937;
  line-height: 1.25;
}
.date-field-text.is-empty {
  font-weight: 500;
  color: #9ca3af;
}
.date-field-icon {
  pointer-events: none;
  flex-shrink: 0;
  width: 1.25rem;
  height: 1.25rem;
  color: #465fff;
  stroke-width: 2.4;
  opacity: 1;
  filter: drop-shadow(0 0 0.35rem rgb(70 95 255 / 35%));
}
.date-field:has(.date-field-text.is-empty) .date-field-icon {
  color: #98a2b3;
  filter: none;
  opacity: 0.85;
}
:global(html.dark) .date-field-text {
  color: rgba(255, 255, 255, 0.92);
}
:global(html.dark) .date-field-text.is-empty {
  color: rgba(255, 255, 255, 0.35);
}
:global(html.dark) .date-field-icon {
  color: #9cb0ff;
  filter: drop-shadow(0 0 0.4rem rgb(156 176 255 / 45%));
}
:global(html.dark) .date-field:has(.date-field-text.is-empty) .date-field-icon {
  color: #667085;
  filter: none;
}
.date-field-native {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  padding: 0;
  border: 0;
  opacity: 0;
  pointer-events: none;
  background: transparent;
}
.date-field:focus-visible {
  outline: 2px solid #84caff;
  outline-offset: 1px;
  border-radius: 0.35rem;
}
</style>
