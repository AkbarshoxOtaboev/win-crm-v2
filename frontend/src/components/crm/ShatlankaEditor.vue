<template>
  <div class="sh-overlay" @keydown="onKey">
    <div ref="dialogRef" class="sh-dialog" tabindex="-1">
      <div class="sh-head">
        <div>
          <h3 class="sh-title">{{ t('shatlanka.title') }}</h3>
          <p class="sh-sub">{{ item.formulaName }} · {{ widthMm }} × {{ heightMm }} mm · {{ pieces }} {{ t('shatlanka.pcs') }}</p>
        </div>
        <label class="sh-lbl">
          {{ t('shatlanka.profile') }}
          <select v-model.number="drawing.profileId" class="sh-field" :disabled="readonly">
            <option v-for="p in profiles" :key="p.id" :value="p.id">{{ p.name }}</option>
          </select>
        </label>
        <button type="button" class="sh-x" :aria-label="t('common.close')" @click="emit('close')">×</button>
      </div>

      <div class="sh-tabs">
        <button
          v-for="(variant, idx) in drawing.variants"
          :key="idx"
          type="button"
          class="sh-tab"
          :class="{ active: idx === active }"
          @click="selectVariant(idx)"
        >{{ letter(idx) }} · {{ variant.count }}</button>
        <template v-if="!readonly">
          <button type="button" class="sh-ghost" @click="addVariant(false)">+ {{ t('shatlanka.variant') }}</button>
          <button type="button" class="sh-ghost" @click="addVariant(true)">{{ t('shatlanka.copy') }}</button>
          <button v-if="drawing.variants.length > 1" type="button" class="sh-ghost danger" @click="removeVariant">{{ t('shatlanka.removeVariant') }}</button>
        </template>
        <span class="sh-total" :class="{ bad: countSum !== pieces }">{{ t('shatlanka.countSum', { sum: countSum, need: pieces }) }}</span>
      </div>

      <div class="sh-body">
        <aside class="sh-side">
          <div class="sh-row">
            <label class="sh-lbl">{{ t('shatlanka.count') }}
              <input v-model.number="current.count" type="number" min="1" class="sh-field" :disabled="readonly" />
            </label>
            <label class="sh-lbl">{{ t('shatlanka.ends') }}
              <select v-model="current.ends" class="sh-field" :disabled="readonly">
                <option value="CONNECTOR">{{ t('shatlanka.endsConnector') }}</option>
                <option value="SCREW">{{ t('shatlanka.endsScrew') }}</option>
              </select>
            </label>
          </div>
          <template v-if="!readonly">
            <p class="sh-cap">{{ t('shatlanka.templates') }}</p>
            <div class="sh-templates">
              <button v-for="tpl in templates" :key="tpl.key" type="button" class="sh-tpl" :title="t(`shatlanka.tpl.${tpl.key}`)" @click="applyTemplate(tpl.lines)">
                <svg viewBox="0 0 30 20" class="sh-tpl-svg">
                  <rect x="0.5" y="0.5" width="29" height="19" />
                  <line v-for="(l, i) in tpl.lines" :key="i" v-bind="miniLine(l)" />
                </svg>
              </button>
            </div>
            <div class="sh-row">
              <label class="sh-lbl">{{ t('shatlanka.verticals') }}<input v-model.number="gridV" type="number" min="0" max="20" class="sh-field" /></label>
              <label class="sh-lbl">{{ t('shatlanka.horizontals') }}<input v-model.number="gridH" type="number" min="0" max="20" class="sh-field" /></label>
            </div>
            <button type="button" class="sh-ghost wide" @click="applyGrid">{{ t('shatlanka.draw') }}</button>
            <div class="sh-row">
              <button type="button" class="sh-ghost" @click="addLine(true)">+ {{ t('shatlanka.vertical') }}</button>
              <button type="button" class="sh-ghost" @click="addLine(false)">+ {{ t('shatlanka.horizontal') }}</button>
            </div>
            <button type="button" class="sh-ghost wide" :disabled="!current.lines.length" @click="distribute">{{ t('shatlanka.distribute') }}</button>
            <button type="button" class="sh-ghost wide danger" :disabled="!current.lines.length" @click="current.lines = []; selected = -1">{{ t('shatlanka.clear') }}</button>
          </template>

          <div v-if="selectedLine" class="sh-sel">
            <p class="sh-cap">{{ selectedLine.vertical ? t('shatlanka.vertical') : t('shatlanka.horizontal') }}</p>
            <label class="sh-lbl">{{ selectedLine.vertical ? t('shatlanka.fromLeft') : t('shatlanka.fromTop') }}
              <input :value="mm(selectedLine.at, selectedLine.vertical)" type="number" class="sh-field" :disabled="readonly" @change="setMm('at', $event)" />
            </label>
            <div class="sh-row">
              <label class="sh-lbl">{{ t('shatlanka.start') }}
                <input :value="mm(selectedLine.from, !selectedLine.vertical)" type="number" class="sh-field" :disabled="readonly" @change="setMm('from', $event)" />
              </label>
              <label class="sh-lbl">{{ t('shatlanka.end') }}
                <input :value="mm(selectedLine.to, !selectedLine.vertical)" type="number" class="sh-field" :disabled="readonly" @change="setMm('to', $event)" />
              </label>
            </div>
            <button v-if="!readonly" type="button" class="sh-ghost wide danger" @click="removeSelected">{{ t('shatlanka.removeLine') }}</button>
          </div>
        </aside>

        <div class="sh-canvas">
          <svg
            ref="svgRef"
            :viewBox="`0 0 ${view.w} ${view.h}`"
            :width="view.w"
            :height="view.h"
            class="sh-svg"
            @pointermove="onDrag"
            @pointerup="dragging = -1"
            @pointerleave="dragging = -1"
            @dblclick="onDouble"
          >
            <rect x="1" y="1" :width="view.w - 2" :height="view.h - 2" class="sh-glass" />
            <g v-for="(line, idx) in current.lines" :key="idx">
              <line v-bind="bigLine(line)" class="sh-hit" @pointerdown.stop="startDrag(idx, $event)" />
              <line v-bind="bigLine(line)" class="sh-line" :class="{ sel: idx === selected }" />
            </g>
          </svg>
          <p class="sh-hint">{{ readonly ? '' : t('shatlanka.hint') }}</p>
        </div>
      </div>

      <div class="sh-foot">
        <p v-if="error" class="sh-err">{{ error }}</p>
        <table v-if="calc" class="sh-calc">
          <thead>
            <tr>
              <th />
              <th>{{ t('shatlanka.auto') }}</th>
              <th>{{ t('shatlanka.actual') }}</th>
              <th>{{ t('shatlanka.price') }}</th>
              <th>{{ t('shatlanka.sum') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="line in calc.lines" :key="line.key">
              <td>{{ line.name }}</td>
              <td>{{ qty(line.auto) }} {{ line.unit }}</td>
              <td>
                <input
                  v-if="line.key !== 'PROFILE' && !readonly"
                  :value="line.qty"
                  type="number"
                  min="0"
                  class="sh-field sm"
                  :class="{ changed: isChanged(line.key) }"
                  @change="setPart(line.key, $event)"
                />
                <template v-else>{{ qty(line.qty) }} {{ line.unit }}</template>
              </td>
              <td>{{ money(line.price) }}</td>
              <td><b>{{ money(line.sum) }}</b></td>
            </tr>
            <tr class="sh-sum">
              <td colspan="4">{{ t('shatlanka.total') }}</td>
              <td><b>{{ money(calc.total) }}</b></td>
            </tr>
          </tbody>
        </table>
        <div class="sh-actions">
          <button v-if="hasSaved && !readonly" type="button" class="sh-ghost danger" :disabled="saving" @click="remove">{{ t('shatlanka.remove') }}</button>
          <span class="sh-spacer" />
          <button type="button" class="sh-ghost" @click="emit('close')">{{ t('common.cancel') }}</button>
          <button v-if="!readonly" type="button" class="sh-btn" :disabled="saving || countSum !== pieces || !drawing.profileId" @click="save">{{ t('common.save') }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatApiError } from '@/api/http'
import type { SaleOrderItem } from '@/api/saleOrderItems'
import {
  quoteShatlanka,
  removeShatlanka,
  saveShatlanka,
  type ShatlankaCalc,
  type ShatlankaDrawing,
  type ShatlankaLine,
  type ShatlankaPartKey,
  type StekloGoods,
} from '@/api/steklopaket'

const props = defineProps<{ item: SaleOrderItem; profiles: StekloGoods[]; readonly?: boolean }>()
const emit = defineEmits<{ close: []; saved: [] }>()
const { t } = useI18n()

const v = (at: number): ShatlankaLine => ({ vertical: true, at, from: 0, to: 1 })
const h = (at: number): ShatlankaLine => ({ vertical: false, at, from: 0, to: 1 })
const templates = [
  { key: 'v1', lines: [v(1 / 2)] },
  { key: 'v2', lines: [v(1 / 3), v(2 / 3)] },
  { key: 'cross', lines: [v(1 / 2), h(1 / 2)] },
  { key: 'h1', lines: [h(1 / 2)] },
  { key: 'grid', lines: [v(1 / 3), v(2 / 3), h(1 / 2)] },
]

const inset = 2 * Number(props.item.sealantDepthMm || 0)
const widthMm = Math.round(Number(props.item.width || 0) * 10) - inset
const heightMm = Math.round(Number(props.item.height || 0) * 10) - inset
const pieces = Math.round(Number(props.item.count || 0))
const hasSaved = !!props.item.shatlanka

function initial(): ShatlankaDrawing {
  if (props.item.shatlanka) {
    try {
      const saved = JSON.parse(props.item.shatlanka) as ShatlankaDrawing
      return { profileId: saved.profileId, variants: saved.variants, parts: saved.parts || {} }
    } catch {
      /* buzilgan chizma — yangidan boshlanadi */
    }
  }
  return {
    profileId: props.profiles[0]?.id || 0,
    variants: [{ count: pieces, ends: 'CONNECTOR', lines: [] }],
    parts: {},
  }
}

const drawing = reactive<ShatlankaDrawing>(initial())
const active = ref(0)
const selected = ref(-1)
const dragging = ref(-1)
const gridV = ref(2)
const gridH = ref(1)
const svgRef = ref<SVGSVGElement | null>(null)
const dialogRef = ref<HTMLElement | null>(null)
onMounted(() => dialogRef.value?.focus())
const calc = ref<ShatlankaCalc | null>(null)
const error = ref<string | null>(null)
const saving = ref(false)

const current = computed(() => drawing.variants[active.value]!)
const selectedLine = computed(() => current.value.lines[selected.value] || null)
const countSum = computed(() => drawing.variants.reduce((sum, variant) => sum + (Number(variant.count) || 0), 0))

const view = computed(() => {
  const maxW = 520
  const maxH = 340
  const scale = Math.min(maxW / Math.max(widthMm, 1), maxH / Math.max(heightMm, 1))
  return { w: Math.max(Math.round(widthMm * scale), 60), h: Math.max(Math.round(heightMm * scale), 60) }
})

function letter(idx: number) {
  return String.fromCharCode(65 + idx)
}

function selectVariant(idx: number) {
  active.value = idx
  selected.value = -1
}

function addVariant(copy: boolean) {
  const lines = copy ? current.value.lines.map((line) => ({ ...line })) : []
  drawing.variants.push({ count: 1, ends: current.value.ends, lines })
  selectVariant(drawing.variants.length - 1)
}

function removeVariant() {
  drawing.variants.splice(active.value, 1)
  selectVariant(Math.max(0, active.value - 1))
}

function applyTemplate(lines: ShatlankaLine[]) {
  current.value.lines = lines.map((line) => ({ ...line }))
  selected.value = -1
}

function applyGrid() {
  const lines: ShatlankaLine[] = []
  const nv = Math.max(0, Math.min(20, Number(gridV.value) || 0))
  const nh = Math.max(0, Math.min(20, Number(gridH.value) || 0))
  for (let i = 1; i <= nv; i += 1) lines.push(v(i / (nv + 1)))
  for (let i = 1; i <= nh; i += 1) lines.push(h(i / (nh + 1)))
  applyTemplate(lines)
}

function addLine(vertical: boolean) {
  current.value.lines.push(vertical ? v(0.5) : h(0.5))
  selected.value = current.value.lines.length - 1
}

/** Tanlangan chiziq yo‘nalishidagi (tanlanmagan bo‘lsa — ikkala yo‘nalishdagi) chiziqlarni teng taqsimlaydi. */
function distribute() {
  const dirs = selectedLine.value ? [selectedLine.value.vertical] : [true, false]
  for (const vertical of dirs) {
    const group = current.value.lines.filter((line) => line.vertical === vertical).sort((a, b) => a.at - b.at)
    group.forEach((line, i) => { line.at = (i + 1) / (group.length + 1) })
  }
}

function removeSelected() {
  if (props.readonly || selected.value < 0) return
  current.value.lines.splice(selected.value, 1)
  selected.value = -1
}

function mm(fraction: number, horizontalAxis: boolean) {
  return Math.round(fraction * (horizontalAxis ? widthMm : heightMm))
}

function setMm(field: 'at' | 'from' | 'to', e: Event) {
  const line = selectedLine.value
  if (!line) return
  const axisIsWidth = field === 'at' ? line.vertical : !line.vertical
  const span = axisIsWidth ? widthMm : heightMm
  const value = Math.max(0, Math.min(span, Number((e.target as HTMLInputElement).value) || 0)) / span
  line[field] = field === 'at' ? Math.min(Math.max(value, 0.001), 0.999) : value
}

function miniLine(line: ShatlankaLine) {
  return line.vertical
    ? { x1: line.at * 30, x2: line.at * 30, y1: line.from * 20, y2: line.to * 20 }
    : { x1: line.from * 30, x2: line.to * 30, y1: line.at * 20, y2: line.at * 20 }
}

function bigLine(line: ShatlankaLine) {
  const { w, h: hh } = view.value
  return line.vertical
    ? { x1: line.at * w, x2: line.at * w, y1: line.from * hh, y2: line.to * hh }
    : { x1: line.from * w, x2: line.to * w, y1: line.at * hh, y2: line.at * hh }
}

function startDrag(idx: number, e: PointerEvent) {
  selected.value = idx
  if (props.readonly) return
  dragging.value = idx
  ;(e.target as Element).setPointerCapture?.(e.pointerId)
}

function pointerFraction(e: MouseEvent) {
  const box = svgRef.value!.getBoundingClientRect()
  return { x: (e.clientX - box.left) / box.width, y: (e.clientY - box.top) / box.height }
}

function onDrag(e: PointerEvent) {
  const line = current.value.lines[dragging.value]
  if (!line) return
  const p = pointerFraction(e)
  const raw = line.vertical ? p.x : p.y
  const span = line.vertical ? widthMm : heightMm
  line.at = Math.min(Math.max(Math.round(raw * span) / span, 0.01), 0.99)
}

function onDouble(e: MouseEvent) {
  if (props.readonly) return
  const p = pointerFraction(e)
  const nearVertical = Math.min(p.x, 1 - p.x) * widthMm > Math.min(p.y, 1 - p.y) * heightMm
  current.value.lines.push(nearVertical ? v(p.x) : h(p.y))
  selected.value = current.value.lines.length - 1
}

function onKey(e: KeyboardEvent) {
  if (e.key === 'Escape') {
    emit('close')
    return
  }
  const tag = (e.target as HTMLElement | null)?.tagName
  if (e.key === 'Delete' && tag !== 'INPUT' && tag !== 'SELECT') removeSelected()
}

function isChanged(key: ShatlankaPartKey | 'PROFILE') {
  return key !== 'PROFILE' && drawing.parts[key] != null
}

function setPart(key: ShatlankaPartKey | 'PROFILE', e: Event) {
  if (key === 'PROFILE') return
  const raw = (e.target as HTMLInputElement).value
  if (raw === '') delete drawing.parts[key]
  else drawing.parts[key] = Math.max(0, Number(raw) || 0)
}

function qty(v: number) {
  return new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 2 }).format(Number(v) || 0)
}

function money(v: number) {
  return new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 0 }).format(Number(v) || 0)
}

function payload(): ShatlankaDrawing {
  return JSON.parse(JSON.stringify(drawing))
}

let timer: ReturnType<typeof setTimeout> | null = null
watch(drawing, () => {
  if (timer) clearTimeout(timer)
  timer = setTimeout(refresh, 300)
}, { deep: true, immediate: true })

async function refresh() {
  if (countSum.value !== pieces || !drawing.profileId) {
    calc.value = null
    error.value = !drawing.profileId ? t('shatlanka.noProfile') : null
    return
  }
  try {
    calc.value = (await quoteShatlanka(props.item.id, payload())).data
    error.value = null
  } catch (e) {
    calc.value = null
    error.value = formatApiError(e)
  }
}

async function save() {
  saving.value = true
  error.value = null
  try {
    await saveShatlanka(props.item.id, payload())
    emit('saved')
  } catch (e) {
    error.value = formatApiError(e)
  } finally {
    saving.value = false
  }
}

async function remove() {
  saving.value = true
  try {
    await removeShatlanka(props.item.id)
    emit('saved')
  } catch (e) {
    error.value = formatApiError(e)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.sh-overlay { position: fixed; inset: 0; z-index: 100000; display: flex; align-items: center; justify-content: center; padding: 1rem; background: rgba(16, 24, 40, 0.45); }
.sh-dialog { display: flex; flex-direction: column; gap: 0.75rem; width: min(64rem, 100%); max-height: calc(100vh - 2rem); overflow: auto; border-radius: 1rem; background: #fff; padding: 1.25rem; outline: none; }
.sh-head { display: flex; flex-wrap: wrap; align-items: flex-end; gap: 1rem; }
.sh-head > div:first-child { flex: 1; min-width: 12rem; }
.sh-title { font-size: 1.05rem; font-weight: 600; color: #1f2937; }
.sh-sub { font-size: 0.8125rem; color: #667085; }
.sh-x { align-self: flex-start; font-size: 1.5rem; line-height: 1; color: #667085; }
.sh-tabs { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; }
.sh-tab { height: 2rem; border-radius: 0.375rem; border: 1px solid #d0d5dd; padding: 0 0.7rem; font-size: 0.8125rem; color: #344054; }
.sh-tab.active { border-color: #465fff; background: #eef2ff; color: #465fff; font-weight: 600; }
.sh-total { margin-left: auto; font-size: 0.8125rem; color: #067647; }
.sh-total.bad { color: #b42318; font-weight: 600; }
.sh-body { display: flex; flex-wrap: wrap; gap: 1rem; }
.sh-side { display: flex; flex-direction: column; gap: 0.5rem; width: 15rem; }
.sh-row { display: flex; gap: 0.4rem; }
.sh-row > * { flex: 1; }
.sh-lbl { display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.7rem; color: #667085; }
.sh-field { height: 2rem; min-width: 0; border-radius: 0.375rem; border: 1px solid #d0d5dd; padding: 0 0.5rem; font-size: 0.8125rem; color: #1f2937; }
.sh-field.sm { width: 5rem; }
.sh-field.changed { border-color: #f79009; background: #fffaeb; }
.sh-cap { margin-top: 0.25rem; font-size: 0.7rem; font-weight: 600; text-transform: uppercase; letter-spacing: 0.03em; color: #98a2b3; }
.sh-templates { display: flex; flex-wrap: wrap; gap: 0.35rem; }
.sh-tpl { border-radius: 0.375rem; border: 1px solid #d0d5dd; padding: 0.3rem; }
.sh-tpl:hover { border-color: #465fff; }
.sh-tpl-svg { display: block; width: 2.4rem; height: 1.6rem; }
.sh-tpl-svg rect { fill: #f0f9ff; stroke: #98a2b3; }
.sh-tpl-svg line { stroke: #344054; stroke-width: 1.5; }
.sh-ghost { height: 2rem; border-radius: 0.375rem; border: 1px solid #d0d5dd; padding: 0 0.6rem; font-size: 0.8125rem; color: #344054; white-space: nowrap; }
.sh-ghost.wide { width: 100%; }
.sh-ghost.danger { color: #b42318; }
.sh-ghost:disabled { opacity: 0.5; }
.sh-sel { margin-top: 0.25rem; padding-top: 0.5rem; border-top: 1px dashed #eaecf0; display: flex; flex-direction: column; gap: 0.4rem; }
.sh-canvas { flex: 1; min-width: 16rem; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 0.4rem; }
.sh-svg { max-width: 100%; height: auto; touch-action: none; user-select: none; }
.sh-glass { fill: #f0f9ff; stroke: #667085; stroke-width: 2; }
.sh-line { stroke: #344054; stroke-width: 3; pointer-events: none; }
.sh-line.sel { stroke: #465fff; stroke-width: 4; }
.sh-hit { stroke: transparent; stroke-width: 14; cursor: grab; }
.sh-hint { font-size: 0.75rem; color: #98a2b3; text-align: center; }
.sh-foot { display: flex; flex-direction: column; gap: 0.6rem; }
.sh-err { font-size: 0.8125rem; color: #b42318; }
.sh-calc { width: 100%; font-size: 0.8125rem; border-collapse: collapse; }
.sh-calc th { padding: 0.3rem 0.5rem; text-align: left; font-size: 0.7rem; font-weight: 500; color: #98a2b3; }
.sh-calc td { padding: 0.3rem 0.5rem; border-top: 1px solid #f2f4f7; color: #344054; font-variant-numeric: tabular-nums; }
.sh-sum td { font-weight: 600; }
.sh-actions { display: flex; gap: 0.5rem; align-items: center; }
.sh-spacer { flex: 1; }
.sh-btn { height: 2.25rem; border-radius: 0.5rem; background: #465fff; padding: 0 1.1rem; color: #fff; font-weight: 500; }
.sh-btn:disabled { opacity: 0.6; }
:global(html.dark) .sh-dialog { background: #111827; }
:global(html.dark) .sh-title { color: rgba(255, 255, 255, 0.9); }
:global(html.dark) .sh-field, :global(html.dark) .sh-ghost, :global(html.dark) .sh-tab { background: #1f2937; border-color: #374151; color: #e5e7eb; }
:global(html.dark) .sh-calc td { border-color: #1f2937; color: #d0d5dd; }
:global(html.dark) .sh-glass { fill: #0c4a6e33; }
:global(html.dark) .sh-line { stroke: #e5e7eb; }
</style>
