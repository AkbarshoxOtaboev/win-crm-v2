<template>
  <div class="cbv">
    <p v-if="layout.unplaced.length" class="cbv-warn">{{ t('cutEditor.unplaced', { n: layout.unplaced.length }) }}</p>
    <div v-if="materialList.length" class="cbv-sheet-list" :class="{ open: showListFilters }">
      <div class="cbv-sheet-list-head">
        <h4 class="cbv-sheet-list-title">{{ t('cutEditor.materialListTitle', { n: filteredTotal }) }}</h4>
        <button
          type="button"
          class="cbv-icon-btn"
          :class="{ active: showListFilters || listFilter !== 'all' || !!listQuery.trim() }"
          :title="t('common.filter')"
          :aria-pressed="showListFilters"
          @click="showListFilters = !showListFilters"
        >
          <ListFilter class="h-4 w-4" />
        </button>
      </div>
      <template v-if="showListFilters">
        <div class="cbv-sheet-list-panel">
          <input
            v-model="listQuery"
            type="search"
            class="cbv-sheet-list-search"
            :placeholder="t('cutEditor.materialListSearch')"
          />
          <div class="cbv-sheet-list-filters" role="group" :aria-label="t('cutEditor.materialListFilter')">
            <button
              type="button"
              class="cbv-filter-btn"
              :class="{ active: listFilter === 'all' }"
              @click="listFilter = 'all'"
            >
              {{ t('cutEditor.materialFilterAll') }}
            </button>
            <button
              type="button"
              class="cbv-filter-btn"
              :class="{ active: listFilter === 'sheet' }"
              @click="listFilter = 'sheet'"
            >
              {{ t('cutEditor.materialFilterSheets', { n: sheetTotal }) }}
            </button>
            <button
              type="button"
              class="cbv-filter-btn"
              :class="{ active: listFilter === 'stock' }"
              @click="listFilter = 'stock'"
            >
              {{ t('cutEditor.materialFilterStock', { n: stockTotal }) }}
            </button>
          </div>
        </div>
        <div v-if="filteredMaterialList.length" class="cbv-sheet-list-cols">
          <div v-if="filteredSheets.length && listFilter !== 'stock'" class="cbv-sheet-list-col">
            <h5 class="cbv-sheet-list-col-title">{{ t('cutEditor.materialFilterSheets', { n: filteredSheetsTotal }) }}</h5>
            <ol class="cbv-sheet-list-ol">
              <li v-for="(row, i) in filteredSheets" :key="`sheet-${row.name}-${row.w}x${row.h}-${i}`">
                <span class="cbv-sheet-list-name">{{ row.name || t('cutEditor.sheetKind') }}</span>
                <span class="cbv-sheet-list-size">{{ fmt(row.w) }}×{{ fmt(row.h) }}</span>
                <span class="cbv-sheet-list-qty">— {{ t('cutEditor.sheetListQty', { n: row.qty }) }}</span>
              </li>
            </ol>
          </div>
          <div v-if="filteredStock.length && listFilter !== 'sheet'" class="cbv-sheet-list-col">
            <h5 class="cbv-sheet-list-col-title stock">{{ t('cutEditor.materialFilterStock', { n: filteredStockTotal }) }}</h5>
            <ol class="cbv-sheet-list-ol">
              <li v-for="(row, i) in filteredStock" :key="`stock-${row.name}-${row.w}x${row.h}-${i}`">
                <span class="cbv-sheet-list-name">{{ row.name || t('cutEditor.stockKind') }}</span>
                <span class="cbv-sheet-list-size">{{ fmt(row.w) }}×{{ fmt(row.h) }}</span>
                <span class="cbv-sheet-list-qty">— {{ t('cutEditor.sheetListQty', { n: row.qty }) }}</span>
              </li>
            </ol>
          </div>
        </div>
        <p v-else class="cbv-sheet-list-empty">{{ t('cutEditor.materialListEmpty') }}</p>
      </template>
    </div>
    <div class="cbv-grid">
      <section v-for="(board, bi) in layout.boards" :key="board.id" class="cbv-sheet">
        <div class="cbv-head">
          <span class="cbv-title">{{ t('cutEditor.sheetTitle', { n: bi + 1, total: layout.boards.length, w: fmt(board.w), h: fmt(board.h) }) }}</span>
          <span v-if="board.parts.length" class="cbv-pct" :class="tone(usage(board))">{{ pct(usage(board)) }}%</span>
          <span v-else class="cbv-pct bad">{{ t('cutEditor.emptySheet') }}</span>
        </div>
        <div class="cbv-sub">
          <span>{{ kindLabel(board) }}<template v-if="board.name"> · {{ board.name }}</template></span>
          <span class="cbv-chip useful">{{ t('cutEditor.usefulArea', { area: m2(freeArea(board, true)), pct: shareOf(freeArea(board, true), board.w * board.h) }) }}</span>
          <span class="cbv-chip scrap">{{ t('cutEditor.scrapArea', { area: m2(freeArea(board, false)), pct: shareOf(freeArea(board, false), board.w * board.h) }) }}</span>
        </div>
        <div class="cbv-frame">
          <svg
            class="cbv-svg"
            :style="boardSvgStyle(board)"
            :viewBox="`0 0 ${board.w} ${board.h}`"
            preserveAspectRatio="xMinYMin meet"
            @mouseleave="hover = null"
          >
            <rect class="cbv-bg" x="0" y="0" :width="board.w" :height="board.h" />
            <g
              v-for="(free, fi) in freeOf(board)"
              :key="`f-${fi}`"
              class="cbv-free"
              :class="free.useful ? 'useful' : 'scrap'"
              @mousemove="show($event, `${fmt(free.w)}×${fmt(free.h)} sm`, free.useful ? t('cutEditor.useful') : t('cutEditor.scrap'))"
            >
              <rect :x="free.x" :y="free.y" :width="free.w" :height="free.h" vector-effect="non-scaling-stroke" />
              <text
                v-if="fits(board, free)"
                :x="free.x + free.w / 2"
                :y="free.y + free.h / 2"
                :font-size="fontOf(board, free)"
                text-anchor="middle"
                dominant-baseline="middle"
              >{{ fmt(free.w) }}×{{ fmt(free.h) }}</text>
            </g>
            <g
              v-for="part in board.parts"
              :key="part.id"
              class="cbv-part"
              @mousemove="show($event, `${fmt(part.w)}×${fmt(part.h)} sm`, itemLabels[part.itemId] || '')"
            >
              <rect :x="part.x" :y="part.y" :width="part.w" :height="part.h" :fill="colorOf(part.itemId)" vector-effect="non-scaling-stroke" />
              <text
                v-if="fits(board, part)"
                :x="part.x + part.w / 2"
                :y="part.y + part.h / 2"
                :font-size="fontOf(board, part)"
                class="cbv-text"
                text-anchor="middle"
                dominant-baseline="middle"
              >{{ fmt(part.w) }}×{{ fmt(part.h) }}</text>
            </g>
          </svg>
          <span class="cbv-dim-h">{{ t('cutEditor.dimHeight', { n: fmt(board.h) }) }}</span>
        </div>
        <div class="cbv-dim-w">{{ t('cutEditor.dimWidth', { n: fmt(board.w) }) }}</div>
      </section>
    </div>
    <div v-if="hover" class="cbv-tip" :style="{ left: `${hover.x + 14}px`, top: `${hover.y + 14}px` }">
      <b>{{ hover.title }}</b>
      <span v-if="hover.sub">{{ hover.sub }}</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ListFilter } from 'lucide-vue-next'
import { freeRects, PART_PALETTE, usage, type EdBoard, type EdLayout, type FreeRect, type Rect } from './manualCut'

const props = defineProps<{
  layout: EdLayout
  itemOrder: number[]
  itemLabels: Record<number, string>
  minRemnantWidthCm: number
  minRemnantHeightCm: number
}>()

const { t } = useI18n()
const hover = ref<{ x: number; y: number; title: string; sub: string } | null>(null)
const listFilter = ref<'all' | 'sheet' | 'stock'>('all')
const listQuery = ref('')
const showListFilters = ref(false)

type MaterialRow = { group: 'sheet' | 'stock'; name: string; w: number; h: number; qty: number }

/** Butun listlar + ombor qoldiq o‘lchamlari — guruhlangan ro‘yxat. */
const materialList = computed(() => {
  const map = new Map<string, MaterialRow>()
  for (const board of props.layout.boards) {
    if (!board.parts.length) continue
    const group: 'sheet' | 'stock' = board.kind === 'sheet' ? 'sheet' : 'stock'
    const key = `${group}|${board.name || ''}|${board.w}x${board.h}`
    const prev = map.get(key)
    if (prev) prev.qty += 1
    else map.set(key, { group, name: board.name || '', w: board.w, h: board.h, qty: 1 })
  }
  return [...map.values()].sort((a, b) => {
    if (a.group !== b.group) return a.group === 'sheet' ? -1 : 1
    const byName = a.name.localeCompare(b.name, 'uz')
    if (byName) return byName
    return b.w * b.h - a.w * a.h
  })
})
const sheetTotal = computed(() => materialList.value.filter((r) => r.group === 'sheet').reduce((sum, r) => sum + r.qty, 0))
const stockTotal = computed(() => materialList.value.filter((r) => r.group === 'stock').reduce((sum, r) => sum + r.qty, 0))
const filteredMaterialList = computed(() => {
  const q = listQuery.value.trim().toLowerCase().replace(/\s+/g, '')
  return materialList.value.filter((row) => {
    if (listFilter.value === 'sheet' && row.group !== 'sheet') return false
    if (listFilter.value === 'stock' && row.group !== 'stock') return false
    if (!q) return true
    const hay = `${row.name}${row.w}x${row.h}${row.w}*${row.h}`.toLowerCase().replace(/\s+/g, '')
    return hay.includes(q)
  })
})
const filteredSheets = computed(() => filteredMaterialList.value.filter((r) => r.group === 'sheet'))
const filteredStock = computed(() => filteredMaterialList.value.filter((r) => r.group === 'stock'))
const filteredSheetsTotal = computed(() => filteredSheets.value.reduce((sum, row) => sum + row.qty, 0))
const filteredStockTotal = computed(() => filteredStock.value.reduce((sum, row) => sum + row.qty, 0))
const filteredTotal = computed(() => filteredMaterialList.value.reduce((sum, row) => sum + row.qty, 0))

/** Eng katta varaq eniga nisbatan: kichik qoldiqlar to‘liq katak kengligiga cho‘zilmasin. */
const maxBoardWidth = computed(() =>
  Math.max(1, ...props.layout.boards.map((b) => Number(b.w) || 0)),
)

function boardSvgStyle(board: EdBoard) {
  const w = Number(board.w) || 1
  const ratio = Math.min(1, w / maxBoardWidth.value)
  // Kichik qoldiq ~50–70%, to‘liq list 100% — o‘rtacha ko‘rinish
  const pct = Math.round(48 + ratio * 52)
  return { width: `${pct}%` }
}

const freeByBoard = computed(() => {
  const map = new Map<string, FreeRect[]>()
  for (const b of props.layout.boards) {
    map.set(b.id, freeRects(b, Number(props.minRemnantWidthCm) || 0, Number(props.minRemnantHeightCm) || 0))
  }
  return map
})

function freeOf(board: EdBoard) {
  return freeByBoard.value.get(board.id) || []
}
function freeArea(board: EdBoard, useful: boolean) {
  return freeOf(board).filter((f) => f.useful === useful).reduce((sum, f) => sum + f.w * f.h, 0)
}
function shareOf(cm2: number, area: number) {
  return pct(area > 0 ? (cm2 / area) * 100 : 0)
}

const numberFormat = new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 1 })
const areaFormat = new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 2 })
function fmt(v: number) {
  return numberFormat.format(Number(v) || 0)
}
function m2(cm2: number) {
  return areaFormat.format(cm2 / 10_000)
}
function pct(v: number) {
  return (Math.round((Number(v) || 0) * 10) / 10).toFixed(1)
}
function tone(v: number) {
  if (v >= 75) return 'good'
  if (v >= 50) return 'warn'
  return 'bad'
}
function kindLabel(board: EdBoard) {
  if (board.kind === 'stock') return t('cutEditor.stockKind')
  if (board.kind === 'remnant') return t('cutEditor.remnantKind')
  return t('cutEditor.sheetKind')
}
function colorOf(itemId: number) {
  const i = props.itemOrder.indexOf(itemId)
  return PART_PALETTE[(i < 0 ? 0 : i) % PART_PALETTE.length]
}
/** Yozuv varaq kengligining ~2.6% i: kichik ko'rinishda ham o'qiladi. */
function fontOf(board: EdBoard, r: Rect) {
  const label = `${fmt(r.w)}×${fmt(r.h)}`
  return Math.min(board.w * 0.026, r.w / (label.length * 0.62), r.h * 0.6)
}
function fits(board: EdBoard, r: Rect) {
  return fontOf(board, r) >= board.w * 0.014
}
function show(e: MouseEvent, title: string, sub: string) {
  hover.value = { x: e.clientX, y: e.clientY, title, sub }
}
</script>

<style scoped>
.cbv-warn { margin-bottom: 0.75rem; font-size: 0.875rem; color: #b54708; }
.cbv-sheet-list {
  margin-bottom: 1rem;
  border: 1px solid #e4e7ec;
  border-radius: 0.5rem;
  background: #f9fafb;
  padding: 0.55rem 0.85rem;
}
.cbv-sheet-list.open { padding-bottom: 0.75rem; }
.cbv-sheet-list-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
}
.cbv-sheet-list.open .cbv-sheet-list-head { margin-bottom: 0.5rem; }
.cbv-sheet-list-title {
  margin: 0;
  font-size: 0.875rem;
  font-weight: 600;
  color: #1d2939;
}
.cbv-icon-btn {
  display: inline-flex;
  height: 2rem;
  width: 2rem;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  border-radius: 0.5rem;
  border: 1px solid #d0d5dd;
  background: #fff;
  color: #667085;
}
.cbv-icon-btn.active {
  border-color: #465fff;
  background: #eff4ff;
  color: #465fff;
}
.cbv-sheet-list-panel {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.5rem;
  margin-bottom: 0.65rem;
}
.cbv-sheet-list-search {
  height: 2rem;
  width: 12rem;
  min-width: 9rem;
  flex: 0 1 12rem;
  border-radius: 0.45rem;
  border: 1px solid #d0d5dd;
  background: #fff;
  padding: 0 0.65rem;
  font-size: 0.8125rem;
  color: #344054;
  outline: none;
}
.cbv-sheet-list-search:focus {
  border-color: #465fff;
  box-shadow: 0 0 0 2px rgb(70 95 255 / 15%);
}
.cbv-sheet-list-filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 0.35rem;
  min-width: 0;
}
.cbv-filter-btn {
  height: 1.75rem;
  border-radius: 999px;
  border: 1px solid #d0d5dd;
  background: #fff;
  padding: 0 0.7rem;
  font-size: 0.75rem;
  font-weight: 500;
  color: #667085;
}
.cbv-filter-btn.active {
  border-color: #465fff;
  background: #eff4ff;
  color: #465fff;
}
.cbv-sheet-list-cols {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.75rem 1rem;
  align-items: start;
}
@media (max-width: 700px) {
  .cbv-sheet-list-cols { grid-template-columns: minmax(0, 1fr); }
}
.cbv-sheet-list-col {
  min-width: 0;
  border: 1px solid #e4e7ec;
  border-radius: 0.45rem;
  background: #fff;
  padding: 0.55rem 0.65rem;
}
.cbv-sheet-list-col-title {
  margin: 0 0 0.4rem;
  font-size: 0.75rem;
  font-weight: 600;
  color: #3538cd;
}
.cbv-sheet-list-col-title.stock { color: #067647; }
.cbv-sheet-list-ol {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 0.35rem;
  max-height: 12rem;
  overflow: auto;
}
.cbv-sheet-list-ol li {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 0.35rem;
  font-size: 0.8125rem;
  color: #344054;
}
.cbv-sheet-list-name { font-weight: 600; color: #101828; }
.cbv-sheet-list-size { color: #475467; font-variant-numeric: tabular-nums; }
.cbv-sheet-list-qty {
  color: #667085;
  font-weight: 500;
}
.cbv-sheet-list-empty {
  margin: 0;
  font-size: 0.8125rem;
  color: #98a2b3;
}
:global(html.dark) .cbv-sheet-list { border-color: #344054; background: #1f242f; }
:global(html.dark) .cbv-sheet-list-title,
:global(html.dark) .cbv-sheet-list-name { color: rgba(255, 255, 255, 0.9); }
:global(html.dark) .cbv-icon-btn {
  border-color: #344054;
  background: #111827;
  color: #98a2b3;
}
:global(html.dark) .cbv-icon-btn.active {
  border-color: #465fff;
  background: rgb(70 95 255 / 15%);
  color: #9cb0ff;
}
:global(html.dark) .cbv-sheet-list-search {
  border-color: #344054;
  background: #111827;
  color: rgba(255, 255, 255, 0.9);
}
:global(html.dark) .cbv-filter-btn {
  border-color: #344054;
  background: #111827;
  color: #98a2b3;
}
:global(html.dark) .cbv-filter-btn.active {
  border-color: #465fff;
  background: rgb(70 95 255 / 15%);
  color: #9cb0ff;
}
:global(html.dark) .cbv-sheet-list-col {
  border-color: #344054;
  background: #111827;
}
:global(html.dark) .cbv-sheet-list-col-title { color: #9cb0ff; }
:global(html.dark) .cbv-sheet-list-col-title.stock { color: #6ce9a6; }
:global(html.dark) .cbv-sheet-list-ol li { color: #d0d5dd; }
:global(html.dark) .cbv-sheet-list-size,
:global(html.dark) .cbv-sheet-list-qty { color: #98a2b3; }
.cbv-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1.25rem 1rem;
}
@media (max-width: 1100px) {
  .cbv-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 700px) {
  .cbv-grid { grid-template-columns: minmax(0, 1fr); }
}
.cbv-sheet { min-width: 0; }
.cbv-head { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; font-size: 0.8125rem; }
.cbv-title { font-weight: 600; color: #1d2939; }
.cbv-sub { display: flex; flex-wrap: wrap; align-items: center; gap: 0.35rem; margin: 0.25rem 0 0.4rem; font-size: 0.75rem; color: #667085; }
.cbv-pct { border-radius: 999px; padding: 0.1rem 0.5rem; font-size: 0.75rem; font-weight: 600; }
.cbv-pct.good { background: #ecfdf3; color: #067647; }
.cbv-pct.warn { background: #fffaeb; color: #b54708; }
.cbv-pct.bad { background: #fef3f2; color: #b42318; }
.cbv-chip { border-radius: 999px; padding: 0.05rem 0.45rem; font-weight: 500; }
.cbv-chip.useful { background: #ecfdf3; color: #067647; }
.cbv-chip.scrap { background: #fef3f2; color: #b42318; }
.cbv-frame { display: flex; align-items: center; gap: 0.25rem; }
.cbv-svg {
  display: block;
  width: 100%;
  max-width: 100%;
  height: auto;
  max-height: 16rem;
  min-width: 0;
  box-shadow: 0 1px 3px rgb(16 24 40 / 12%);
}
.cbv-bg { fill: #fff; }
.cbv-part rect { stroke: #475467; stroke-width: 1; }
.cbv-part:hover rect { stroke: #2563eb; stroke-width: 2; filter: brightness(0.94); }
.cbv-text { fill: #101828; font-weight: 600; pointer-events: none; }
.cbv-free rect { stroke-width: 1; stroke-dasharray: 4 3; }
.cbv-free.useful rect { fill: rgb(18 183 106 / 16%); stroke: #12b76a; }
.cbv-free.scrap rect { fill: rgb(240 68 56 / 12%); stroke: #f97066; }
.cbv-free text { font-weight: 600; pointer-events: none; }
.cbv-free.useful text { fill: #067647; }
.cbv-free.scrap text { fill: #b42318; }
.cbv-dim-h { writing-mode: vertical-rl; font-size: 0.7rem; color: #667085; }
.cbv-dim-w { text-align: center; font-size: 0.7rem; color: #667085; margin-top: 0.15rem; padding-right: 1rem; }
.cbv-tip {
  position: fixed;
  z-index: 1000;
  display: flex;
  flex-direction: column;
  gap: 0.1rem;
  pointer-events: none;
  border-radius: 0.45rem;
  background: #101828;
  color: #fff;
  padding: 0.35rem 0.6rem;
  font-size: 0.8125rem;
  box-shadow: 0 4px 12px rgb(16 24 40 / 25%);
}
.cbv-tip span { font-size: 0.75rem; color: #d0d5dd; }
:global(html.dark) .cbv-title { color: rgba(255, 255, 255, 0.9); }
:global(html.dark) .cbv-bg { fill: #1f242f; }
</style>
