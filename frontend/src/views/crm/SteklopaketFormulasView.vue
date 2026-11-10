<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('steklopaket.formulasTitle')" />
    <div class="card">
      <div class="head">
        <div>
          <h3 class="title">{{ t('steklopaket.formulasTitle') }}</h3>
          <p class="sub">{{ t('steklopaket.formulasHint') }}</p>
        </div>
        <button type="button" class="btn" @click="openNew">{{ t('steklopaket.add') }}</button>
      </div>
      <div v-if="error" class="err">{{ error }}</div>
      <div v-if="editing" class="editor">
        <label class="lbl">{{ t('steklopaket.name') }}
          <input v-model="form.name" class="field" :placeholder="previewName" />
        </label>
        <div v-for="(layer, index) in form.layers" :key="index" class="layer">
          <select v-model="layer.type" class="field" @change="resetLayer(layer)">
            <option value="GLASS">{{ t('steklopaket.layerGlass') }}</option>
            <option value="CHITA">{{ t('steklopaket.layerChita') }}</option>
          </select>
          <SearchableSelect
            v-if="layer.type === 'GLASS'"
            v-model="layer.categoryId"
            floating
            :options="glassCategoryOptions"
            :placeholder="t('saleOrderCreate.selectCategory')"
            :search-placeholder="t('saleOrderCreate.categorySearch')"
          />
          <select v-else v-model.number="layer.productId" class="field">
            <option :value="0">{{ t('common.select') }}</option>
            <option v-for="g in chitas" :key="g.id" :value="g.id">{{ g.name }}</option>
          </select>
          <button type="button" class="ghost" @click="form.layers.splice(index, 1)">×</button>
        </div>
        <div class="actions">
          <button type="button" class="ghost" @click="addLayer">{{ t('steklopaket.add') }}</button>
          <button type="button" class="btn" :disabled="saving" @click="save">{{ t('steklopaket.save') }}</button>
          <button type="button" class="ghost" @click="editing = false">{{ t('common.cancel') }}</button>
        </div>
      </div>
      <table class="min-w-full">
        <thead>
          <tr>
            <th class="th">{{ t('steklopaket.name') }}</th>
            <th class="th">{{ t('steklopaket.layers') }}</th>
            <th class="th">{{ t('common.statusLabel') }}</th>
            <th class="th"></th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="formulas.length === 0"><td class="td" colspan="4">{{ t('steklopaket.empty') }}</td></tr>
          <tr v-for="f in formulas" :key="f.id">
            <td class="td">{{ f.name }}</td>
            <td class="td">{{ f.layers.map(layerLabel).join(' + ') }}</td>
            <td class="td">{{ f.active ? (f.sellable ? t('steklopaket.sellable') : t('steklopaket.notSellable')) : t('steklopaket.inactive') }}</td>
            <td class="td text-right">
              <div class="row-actions">
                <button type="button" class="link" @click="edit(f)">{{ t('common.edit') }}</button>
                <button type="button" class="link" @click="toggle(f)">{{ f.active ? t('steklopaket.inactive') : t('steklopaket.active') }}</button>
                <button type="button" class="icon-btn trash-btn" :aria-label="t('common.delete')" :title="t('common.delete')" @click="remove(f)">
                  <svg class="row-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
                    <path d="M4 7l16 0" />
                    <path d="M10 11l0 6" />
                    <path d="M14 11l0 6" />
                    <path d="M5 7l1 12a2 2 0 0 0 2 2h8a2 2 0 0 0 2 -2l1 -12" />
                    <path d="M9 7v-3a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v3" />
                  </svg>
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </AdminLayout>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import Swal from 'sweetalert2'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import SearchableSelect from '@/components/crm/SearchableSelect.vue'
import { formatApiError } from '@/api/http'
import { fetchGoods, type Goods } from '@/api/goods'
import {
  deleteStekloFormula,
  fetchStekloCatalog,
  saveStekloFormula,
  setStekloFormulaActive,
  type StekloFormula,
  type StekloGoods,
  type StekloLayerType,
} from '@/api/steklopaket'

const { t } = useI18n()
const formulas = ref<StekloFormula[]>([])
const allGoods = ref<Goods[]>([])
const windows = ref<Goods[]>([])
const chitas = ref<StekloGoods[]>([])
const error = ref<string | null>(null)
const saving = ref(false)
const editing = ref(false)
const editingId = ref<number | null>(null)

interface FormulaLayerForm {
  type: StekloLayerType
  productId: number
  categoryId: number
}

const form = reactive({ name: '', layers: [] as FormulaLayerForm[] })

const glassCategoryOptions = computed(() => {
  const map = new Map<number, string>()
  for (const goods of windows.value) {
    if (!goods.categoryId || map.has(goods.categoryId)) continue
    map.set(goods.categoryId, goods.categoryName || `#${goods.categoryId}`)
  }
  return [...map.entries()]
    .sort((a, b) => a[1].localeCompare(b[1], 'uz'))
    .map(([value, label]) => ({ value, label }))
})

function layerLabel(layer: StekloFormula['layers'][number]) {
  const goods = allGoods.value.find((item) => item.id === layer.productId)
  return goods?.categoryName || layer.productName || ''
}

function glassForCategory(categoryId: number) {
  const list = windows.value.filter((goods) => goods.categoryId === categoryId)
  return list.find((goods) => Number(goods.thickness) > 0) || list[0]
}

const previewName = computed(() => form.layers.map((layer) => {
  if (layer.type === 'GLASS') {
    const goods = glassForCategory(layer.categoryId)
    if (!goods) return '?'
    if (Number(goods.thickness) > 0) return String(goods.thickness)
    return goods.categoryName || goods.name
  }
  const goods = chitas.value.find((item) => item.id === layer.productId)
  if (!goods) return '?'
  const match = goods.name.match(/(\d+(?:[.,]\d+)?)/g)
  return match ? match[match.length - 1] : goods.name
}).join('-'))

function resetLayer(layer: FormulaLayerForm) {
  layer.productId = 0
  layer.categoryId = 0
}

function blankLayer(type: StekloLayerType): FormulaLayerForm {
  return { type, productId: 0, categoryId: 0 }
}

function blank() {
  form.name = ''
  form.layers = [blankLayer('GLASS'), blankLayer('CHITA'), blankLayer('GLASS')]
}

function openNew() {
  editingId.value = null
  blank()
  editing.value = true
}

function edit(formula: StekloFormula) {
  editingId.value = formula.id
  form.name = formula.name
  form.layers = formula.layers.map((layer) => ({
    type: layer.type,
    productId: layer.type === 'CHITA' ? layer.productId : 0,
    categoryId: layer.type === 'GLASS'
      ? windows.value.find((goods) => goods.id === layer.productId)?.categoryId || 0
      : 0,
  }))
  editing.value = true
}

function addLayer() {
  const next = form.layers.length % 2 === 0 ? 'GLASS' : 'CHITA'
  form.layers.push(blankLayer(next))
}

async function load() {
  error.value = null
  try {
    const [res, goodsRes] = await Promise.all([fetchStekloCatalog(), fetchGoods()])
    formulas.value = res.data?.formulas || []
    allGoods.value = goodsRes.data || []
    windows.value = allGoods.value.filter((goods) => (goods.type || '').toUpperCase() === 'WINDOW' && (!goods.status || goods.status === 'ACTIVE'))
    chitas.value = res.data?.chitas || []
  } catch (e) {
    error.value = formatApiError(e)
  }
}

async function save() {
  const layers: { type: StekloLayerType; productId: number }[] = []
  for (const layer of form.layers) {
    if (layer.type === 'GLASS') {
      const goods = glassForCategory(layer.categoryId)
      if (!goods) {
        error.value = t('common.required')
        return
      }
      layers.push({ type: layer.type, productId: goods.id })
      continue
    }
    if (!(layer.productId > 0)) {
      error.value = t('common.required')
      return
    }
    layers.push({ type: layer.type, productId: layer.productId })
  }
  saving.value = true
  error.value = null
  try {
    await saveStekloFormula({ name: form.name.trim() || undefined, layers }, editingId.value || undefined)
    editing.value = false
    await load()
  } catch (e) {
    error.value = formatApiError(e)
  } finally {
    saving.value = false
  }
}

async function remove(formula: StekloFormula) {
  const result = await Swal.fire({
    title: t('steklopaket.deleteConfirm'),
    text: formula.name,
    icon: 'warning',
    showCancelButton: true,
    confirmButtonText: t('common.delete'),
    cancelButtonText: t('common.cancel'),
    confirmButtonColor: '#d92d20',
    cancelButtonColor: '#98a2b3',
    reverseButtons: true,
  })
  if (!result.isConfirmed) return
  error.value = null
  try {
    await deleteStekloFormula(formula.id)
    if (editingId.value === formula.id) editing.value = false
    await load()
    await Swal.fire({
      title: t('steklopaket.deleted'),
      icon: 'success',
      timer: 1500,
      showConfirmButton: false,
    })
  } catch (e) {
    error.value = formatApiError(e)
  }
}

async function toggle(formula: StekloFormula) {
  try {
    await setStekloFormulaActive(formula.id, !formula.active)
    await load()
  } catch (e) {
    error.value = formatApiError(e)
  }
}

onMounted(load)
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.head { display: flex; justify-content: space-between; gap: 1rem; padding: 1.25rem; border-bottom: 1px solid #f3f4f6; }
.title { font-size: 1.125rem; font-weight: 600; color: #1f2937; }
.sub { margin-top: 0.25rem; font-size: 0.875rem; color: #6b7280; }
.editor { padding: 1rem 1.25rem; border-bottom: 1px solid #f3f4f6; display: flex; flex-direction: column; gap: 0.6rem; }
.layer { display: grid; grid-template-columns: 8rem minmax(14rem, 1fr) auto; gap: 0.5rem; align-items: center; }
.layer :deep(.field-btn) { height: 2.5rem; }
.lbl { display: flex; flex-direction: column; gap: 0.3rem; font-size: 0.75rem; color: #6b7280; }
.field { height: 2.5rem; width: 100%; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.75rem; font-size: 0.875rem; background: #fff; }
.th, .td { padding: 0.75rem 1rem; text-align: left; font-size: 0.875rem; }
.th { color: #6b7280; font-size: 0.75rem; }
.btn { height: 2.5rem; border-radius: 0.5rem; background: #465fff; color: #fff; padding: 0 1rem; font-weight: 600; }
.ghost { height: 2.5rem; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.8rem; }
.link { color: #465fff; }
.row-actions { display: inline-flex; align-items: center; justify-content: flex-end; gap: 0.75rem; }
.icon-btn { display: inline-flex; align-items: center; justify-content: center; width: 1.7rem; height: 1.7rem; border-radius: 0.4rem; background: #fff; border: 1px solid currentColor; }
.row-icon { width: 0.9rem; height: 0.9rem; }
.trash-btn { color: #dc2626; }
.trash-btn:hover { background: #fef2f2; }
.actions { display: flex; gap: 0.5rem; }
.err { margin: 1rem 1.25rem; color: #dc2626; }
</style>
