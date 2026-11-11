<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('nav.goods')" />
    <div class="mb-4 flex gap-2">
      <button type="button" class="tab" :class="{ active: tab === 'goods' }" @click="tab = 'goods'">{{ t('goods.tabGoods') }}</button>
      <button type="button" class="tab" :class="{ active: tab === 'groups' }" @click="tab = 'groups'">{{ t('goods.tabGroups') }}</button>
      <button type="button" class="tab" :class="{ active: tab === 'categories' }" @click="tab = 'categories'">{{ t('goods.tabCategories') }}</button>
      <button type="button" class="tab" :class="{ active: tab === 'units' }" @click="tab = 'units'">{{ t('goods.tabUnits') }}</button>
    </div>

    <div v-if="error" class="err mb-4">{{ error }}</div>

    <div v-show="tab === 'goods'" class="card">
      <div class="head">
        <h3 class="title">{{ t('goods.tabGoods') }}</h3>
        <div class="flex gap-2">
          <input v-model="search" type="search" :placeholder="t('common.search')" class="field sm:w-56" />
          <button type="button" class="btn" :disabled="writeBlocked" @click="openCreate">{{ t('goods.newGoods') }}</button>
        </div>
      </div>
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">#</th>
              <th class="th">{{ t('common.name') }}</th>
              <th class="th">{{ t('goods.category') }}</th>
              <th class="th">{{ t('goods.group') }}</th>
              <th class="th">{{ t('goods.unit') }}</th>
              <th class="th">{{ t('goods.type') }}</th>
              <th class="th">{{ t('goods.selling') }}</th>
              <th class="th">{{ t('goods.minQuantity') }}</th>
              <th class="th">{{ t('goods.maxDiscount') }}</th>
              <th class="th text-right">{{ t('common.actions') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading"><td colspan="10" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="filtered.length === 0"><td colspan="10" class="empty">{{ t('goods.noGoods') }}</td></tr>
            <tr v-for="g in filtered" :key="g.id" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td">{{ g.id }}</td>
              <td class="td font-medium text-gray-800 dark:text-white/90">{{ g.name }}</td>
              <td class="td">{{ g.categoryName || '—' }}</td>
              <td class="td">{{ g.goodsGroupName || '—' }}</td>
              <td class="td">{{ g.unitTypeName || '—' }}</td>
              <td class="td">{{ g.typeLabel || g.type || '—' }}</td>
              <td class="td whitespace-nowrap">{{ sellingLabel(g) }}</td>
              <td class="td whitespace-nowrap text-xs">
                <template v-if="isWindowGoods(g)">
                  <template v-if="g.minPieceQuantity != null || g.minQuantity != null">
                    <div v-if="displayMinPieces(g) != null">
                      {{ displayMinPieces(g) }} {{ t('goods.minPiecesUnit') }}
                    </div>
                    <div v-if="displayMinKvm(g) != null" class="text-gray-400">
                      ≈ {{ displayMinKvm(g) }} {{ t('stock.kvm') }}
                    </div>
                  </template>
                  <span v-else class="text-gray-400">—</span>
                </template>
                <template v-else>
                  <span v-if="g.minQuantity != null">{{ Number(g.minQuantity) }}</span>
                  <span v-else class="text-gray-400">—</span>
                </template>
              </td>
              <td class="td">
                <span v-if="g.maxDiscountPercent != null" class="inline-flex rounded-full bg-warning-50 px-2 py-0.5 text-xs font-medium text-warning-700 dark:bg-warning-500/10 dark:text-warning-400">
                  ≤ {{ Number(g.maxDiscountPercent) }}%
                </span>
                <span v-else class="text-gray-400">—</span>
              </td>
              <td class="td text-right"><RowActions @edit="openEdit(g)" @delete="onDelete(g)" /></td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-show="tab === 'groups'" class="card">
      <div class="head">
        <h3 class="title">{{ t('goods.tabGroups') }}</h3>
        <button type="button" class="btn" :disabled="writeBlocked" @click="openGroupCreate">{{ t('goods.newGroup') }}</button>
      </div>
      <table class="min-w-full">
        <thead>
          <tr class="border-b border-gray-100 dark:border-gray-800">
            <th class="th">#</th>
            <th class="th">{{ t('common.name') }}</th>
            <th class="th">{{ t('goods.status') }}</th>
            <th class="th">{{ t('goods.toggle') }}</th>
            <th class="th text-right">{{ t('common.actions') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="groups.length === 0"><td colspan="5" class="empty">{{ t('goods.noGroups') }}</td></tr>
          <tr v-for="gr in groups" :key="gr.id" class="border-b border-gray-100 dark:border-gray-800">
            <td class="td">{{ gr.id }}</td>
            <td class="td font-medium text-gray-800 dark:text-white/90">{{ gr.name }}</td>
            <td class="td">
              <span
                class="inline-flex rounded-full px-2.5 py-0.5 text-xs font-medium"
                :class="isActiveStatus(gr.status) ? 'bg-success-50 text-success-600' : 'bg-gray-100 text-gray-500'"
              >
                {{ isActiveStatus(gr.status) ? t('goods.statusActive') : t('goods.statusInactive') }}
              </span>
            </td>
            <td class="td">
              <button
                type="button"
                class="status-toggle"
                :class="isActiveStatus(gr.status) ? 'on' : 'off'"
                :aria-pressed="isActiveStatus(gr.status)"
                :title="isActiveStatus(gr.status) ? t('goods.turnOff') : t('goods.turnOn')"
                @click="onGroupStatus(gr)"
              >
                <span class="status-knob" />
              </button>
            </td>
            <td class="td text-right"><RowActions @edit="openGroupEdit(gr)" @delete="onGroupDelete(gr)" /></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-show="tab === 'categories'" class="card">
      <div class="head">
        <div>
          <h3 class="title">{{ t('goods.tabCategories') }}</h3>
          <p class="sub">{{ t('goods.categoryHint') }}</p>
        </div>
        <button type="button" class="btn" :disabled="writeBlocked" @click="openCategoryCreate">{{ t('goods.newCategory') }}</button>
      </div>
      <table class="min-w-full">
        <thead>
          <tr class="border-b border-gray-100 dark:border-gray-800">
            <th class="th">#</th>
            <th class="th">{{ t('common.name') }}</th>
            <th class="th">{{ t('goods.status') }}</th>
            <th class="th">{{ t('goods.toggle') }}</th>
            <th class="th text-right">{{ t('common.actions') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="categories.length === 0"><td colspan="5" class="empty">{{ t('goods.noCategories') }}</td></tr>
          <tr v-for="c in categories" :key="c.id" class="border-b border-gray-100 dark:border-gray-800">
            <td class="td">{{ c.id }}</td>
            <td class="td font-medium text-gray-800 dark:text-white/90">{{ c.name }}</td>
            <td class="td">
              <span
                class="inline-flex rounded-full px-2.5 py-0.5 text-xs font-medium"
                :class="isActiveStatus(c.status) ? 'bg-success-50 text-success-600' : 'bg-gray-100 text-gray-500'"
              >
                {{ isActiveStatus(c.status) ? t('goods.statusActive') : t('goods.statusInactive') }}
              </span>
            </td>
            <td class="td">
              <button
                type="button"
                class="status-toggle"
                :class="isActiveStatus(c.status) ? 'on' : 'off'"
                :aria-pressed="isActiveStatus(c.status)"
                :title="isActiveStatus(c.status) ? t('goods.turnOff') : t('goods.turnOn')"
                @click="onCategoryStatus(c)"
              >
                <span class="status-knob" />
              </button>
            </td>
            <td class="td text-right"><RowActions @edit="openCategoryEdit(c)" @delete="onCategoryDelete(c)" /></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-show="tab === 'units'" class="card">
      <div class="head">
        <h3 class="title">{{ t('goods.tabUnits') }}</h3>
        <button type="button" class="btn" :disabled="writeBlocked" @click="openUnitCreate">{{ t('goods.newUnit') }}</button>
      </div>
      <table class="min-w-full">
        <thead>
          <tr class="border-b border-gray-100 dark:border-gray-800">
            <th class="th">#</th>
            <th class="th">{{ t('common.name') }}</th>
            <th class="th">{{ t('goods.status') }}</th>
            <th class="th">{{ t('goods.toggle') }}</th>
            <th class="th text-right">{{ t('common.actions') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="units.length === 0"><td colspan="5" class="empty">{{ t('goods.noUnits') }}</td></tr>
          <tr v-for="u in units" :key="u.id" class="border-b border-gray-100 dark:border-gray-800">
            <td class="td">{{ u.id }}</td>
            <td class="td font-medium text-gray-800 dark:text-white/90">{{ u.name }}</td>
            <td class="td">
              <span
                class="inline-flex rounded-full px-2.5 py-0.5 text-xs font-medium"
                :class="isActiveStatus(u.status) ? 'bg-success-50 text-success-600' : 'bg-gray-100 text-gray-500'"
              >
                {{ isActiveStatus(u.status) ? t('goods.statusActive') : t('goods.statusInactive') }}
              </span>
            </td>
            <td class="td">
              <button
                type="button"
                class="status-toggle"
                :class="isActiveStatus(u.status) ? 'on' : 'off'"
                :aria-pressed="isActiveStatus(u.status)"
                :title="isActiveStatus(u.status) ? t('goods.turnOff') : t('goods.turnOn')"
                @click="onUnitStatus(u)"
              >
                <span class="status-knob" />
              </button>
            </td>
            <td class="td text-right"><RowActions @edit="openUnitEdit(u)" @delete="onUnitDelete(u)" /></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="modalOpen" class="overlay">
      <div class="modal">
        <h3 class="title mb-4">{{ editingId ? t('goods.editGoods') : t('goods.createGoods') }}</h3>
        <div v-if="formError" class="err mb-3">{{ formError }}</div>
        <form class="space-y-3" @submit.prevent="onSubmit">
          <div>
            <label class="lbl">{{ t('common.name') }} *</label>
            <input v-model="form.name" required class="field" />
          </div>
          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="lbl">{{ t('goods.group') }} *</label>
              <select v-model.number="form.goodsGroupId" required class="field">
                <option :value="0" disabled>{{ t('common.select') }}</option>
                <option v-for="gr in groups" :key="gr.id" :value="gr.id">{{ gr.name }}</option>
              </select>
            </div>
            <div>
              <label class="lbl">{{ t('goods.category') }}</label>
              <select v-model.number="form.categoryId" class="field">
                <option :value="0">{{ t('common.select') }}</option>
                <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
              </select>
            </div>
            <div>
              <label class="lbl">{{ t('goods.unit') }} *</label>
              <select v-model.number="form.unitTypeId" required class="field">
                <option :value="0" disabled>{{ t('common.select') }}</option>
                <option v-for="u in units" :key="u.id" :value="u.id">{{ u.name }}</option>
              </select>
            </div>
          </div>
          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="lbl">{{ t('goods.type') }} *</label>
              <select v-model="form.type" required class="field">
                <option value="PRODUCT">{{ t('goods.types.PRODUCT') }}</option>
                <option value="WINDOW">{{ t('goods.types.WINDOW') }}</option>
              </select>
            </div>
            <div>
              <label class="lbl">{{ t('goods.barcode') }}</label>
              <input v-model="form.barcode" class="field" />
            </div>
          </div>
          <div v-if="form.type !== 'WINDOW'">
            <label class="lbl">{{ t('goods.minQuantity') }}</label>
            <input
              v-model="form.minQuantity"
              type="number"
              min="0"
              step="any"
              class="field"
              :placeholder="t('goods.minQuantityPlaceholder')"
            />
            <p class="field-hint">{{ t('goods.minQuantityHint') }}</p>
          </div>
          <div v-if="form.type !== 'WINDOW'">
            <label class="lbl">{{ t('goods.lengthMm') }}</label>
            <input v-model="form.lengthMm" type="number" min="1" step="1" class="field" placeholder="6000" />
            <p class="field-hint">{{ t('goods.lengthMmHint') }}</p>
          </div>
          <div v-if="form.type === 'WINDOW'" class="grid grid-cols-2 gap-3">
            <div>
              <label class="lbl">{{ t('goods.widthCm') }} *</label>
              <input v-model.number="form.width" type="number" min="1" step="1" required class="field" placeholder="120" />
            </div>
            <div>
              <label class="lbl">{{ t('goods.heightCm') }} *</label>
              <input v-model.number="form.height" type="number" min="1" step="1" required class="field" placeholder="150" />
            </div>
            <div>
              <label class="lbl">{{ t('goods.thicknessMm') }} *</label>
              <input
                v-model.number="form.thickness"
                type="number"
                min="0.1"
                step="0.1"
                required
                class="field"
                placeholder="4"
                @input="syncWeightFromThickness"
              />
            </div>
            <div>
              <label class="lbl">{{ t('goods.weightPerSqm') }} *</label>
              <input
                v-model.number="form.weightPerSqm"
                type="number"
                min="0.01"
                step="0.01"
                required
                readonly
                class="field"
                :title="t('goods.weightPerSqmHint')"
              />
              <p class="field-hint">{{ t('goods.weightPerSqmHint') }}</p>
            </div>
            <div>
              <label class="lbl">{{ t('goods.minQuantityPieces') }}</label>
              <input
                v-model="form.minPieceQuantity"
                type="number"
                min="0"
                step="any"
                class="field"
                :placeholder="t('goods.minQuantityPlaceholder')"
              />
            </div>
            <div>
              <label class="lbl">{{ t('goods.minQuantityKvm') }}</label>
              <input
                type="number"
                class="field"
                :value="autoMinKvm ?? ''"
                readonly
                :placeholder="t('goods.minQuantityKvmAuto')"
                :title="t('goods.minQuantityWindowHint')"
              />
              <p class="field-hint">{{ t('goods.minQuantityWindowHint') }}</p>
            </div>
          </div>
          <div>
            <label class="lbl">{{ t('goods.photo') }}</label>
            <div v-if="previewUrl" class="photo-preview">
              <img :src="previewUrl" :alt="t('goods.photoAlt')" />
            </div>
            <input :key="fileInputKey" type="file" accept="image/*" class="field" @change="onFile" />
          </div>
          <div class="flex justify-end gap-2">
            <button type="button" class="ghost" @click="onCancelModal">{{ t('common.cancel') }}</button>
            <button type="submit" class="btn" :disabled="saving">{{ saving ? '...' : t('common.save') }}</button>
          </div>
        </form>
      </div>
    </div>

    <div v-if="nameModal" class="overlay">
      <div class="modal max-w-md">
        <h3 class="title mb-4">{{ nameKind === 'group' ? t('goods.group') : nameKind === 'category' ? t('goods.category') : t('goods.unit') }}</h3>
        <div v-if="formError" class="err mb-3">{{ formError }}</div>
        <form class="space-y-3" @submit.prevent="onNameSubmit">
          <div>
            <label class="lbl">{{ t('common.name') }} *</label>
            <input v-model="nameValue" required class="field" />
          </div>
          <div class="flex justify-end gap-2">
            <button type="button" class="ghost" @click="nameModal = false">{{ t('common.cancel') }}</button>
            <button type="submit" class="btn" :disabled="saving">{{ saving ? '...' : t('common.save') }}</button>
          </div>
        </form>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import RowActions from '@/components/crm/RowActions.vue'
import {
  changeGoodsCategoryStatus,
  changeGoodsGroupStatus,
  changeUnitTypeStatus,
  createGoods,
  createGoodsCategory,
  createGoodsGroup,
  createUnitType,
  deleteGoods,
  deleteGoodsCategory,
  deleteGoodsGroup,
  deleteUnitType,
  fetchGoods,
  fetchGoodsCategories,
  fetchGoodsGroups,
  fetchUnitTypes,
  updateGoods,
  updateGoodsCategory,
  updateGoodsGroup,
  updateUnitType,
  type Goods,
  type GoodsCategory,
  type GoodsGroup,
  type UnitType,
} from '@/api/goods'
import { formatApiError, getAccessToken } from '@/api/http'
import { useFilialScope } from '@/composables/useFilialScope'
import { money } from '@/utils/format'
import { BASE_CURRENCY, moneyIn } from '@/utils/currency'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const { writeBlocked } = useFilialScope()

const tab = ref<'goods' | 'groups' | 'categories' | 'units'>('goods')
const items = ref<Goods[]>([])
const groups = ref<GoodsGroup[]>([])
const categories = ref<GoodsCategory[]>([])
const units = ref<UnitType[]>([])
const loading = ref(false)
const saving = ref(false)
const error = ref<string | null>(null)
const formError = ref<string | null>(null)
const search = ref('')
const modalOpen = ref(false)
const editingId = ref<number | null>(null)
const photoFile = ref<File | null>(null)
const localPreview = ref('')
const fileInputKey = ref(0)
const previewUrl = computed(() => localPreview.value)
let photoToken = 0
const nameModal = ref(false)
const nameKind = ref<'group' | 'category' | 'unit'>('group')
const nameEditingId = ref<number | null>(null)
const nameValue = ref('')

const form = reactive({
  name: '',
  goodsGroupId: 0,
  categoryId: 0,
  unitTypeId: 0,
  type: 'PRODUCT',
  barcode: '',
  minQuantity: '' as string | number,
  minPieceQuantity: '' as string | number,
  lengthMm: '' as string | number,
  width: 0,
  height: 0,
  thickness: 0,
  weightPerSqm: 0,
})

function isWindowGoods(g: Goods) {
  return (g.type || '').toUpperCase() === 'WINDOW'
}

/** 1 kv.m vazni (kg) = qalinlik (mm) × 2.5 */
function syncWeightFromThickness() {
  const th = Number(form.thickness || 0)
  form.weightPerSqm = th > 0 ? Math.round(th * 2.5 * 100) / 100 : 0
}

function optionalNumber(v: string | number) {
  if (v === '' || v == null) return null
  const n = Number(v)
  return Number.isFinite(n) && n >= 0 ? n : null
}

/** dona → kv.m: pieces × eni × bo'yi / 10000 */
function piecesToKvm(pieces: number, widthCm: number, heightCm: number) {
  if (!(pieces >= 0) || !(widthCm > 0) || !(heightCm > 0)) return null
  return Math.round(((pieces * widthCm * heightCm) / 10000) * 10000) / 10000
}

/** kv.m → dona: kvm × 10000 / (eni × bo'yi) */
function kvmToPieces(kvm: number, widthCm: number, heightCm: number) {
  if (!(kvm >= 0) || !(widthCm > 0) || !(heightCm > 0)) return null
  return Math.round(((kvm * 10000) / (widthCm * heightCm)) * 10000) / 10000
}

const autoMinKvm = computed(() => {
  if (form.type !== 'WINDOW') return null
  const pieces = optionalNumber(form.minPieceQuantity)
  if (pieces == null) return null
  return piecesToKvm(pieces, Number(form.width || 0), Number(form.height || 0))
})

function displayMinPieces(g: Goods) {
  if (g.minPieceQuantity != null) return Number(g.minPieceQuantity)
  if (g.minQuantity == null) return null
  return kvmToPieces(Number(g.minQuantity), Number(g.width || 0), Number(g.height || 0))
}

function displayMinKvm(g: Goods) {
  if (g.minQuantity != null) return Number(g.minQuantity)
  if (g.minPieceQuantity == null) return null
  return piecesToKvm(Number(g.minPieceQuantity), Number(g.width || 0), Number(g.height || 0))
}

function sellingLabel(g: Goods) {
  return g.priceCurrency && g.priceCurrency !== BASE_CURRENCY
    ? moneyIn(g.priceSelling, g.priceCurrency, t('common.currency'))
    : money(g.priceSelling)
}

const filtered = computed(() => {
  const q = search.value.trim().toLowerCase()
  const list = !q
    ? items.value
    : items.value.filter((g) =>
        [g.name, g.goodsGroupName, g.categoryName, g.barcode, g.type]
          .filter(Boolean)
          .some((v) => String(v).toLowerCase().includes(q)),
      )
  return [...list].sort((a, b) => Number(a.id) - Number(b.id))
})

function byIdAsc<T extends { id: number }>(arr: T[]) {
  return [...arr].sort((a, b) => Number(a.id) - Number(b.id))
}

function revokeLocalPreview() {
  if (localPreview.value.startsWith('blob:')) URL.revokeObjectURL(localPreview.value)
  localPreview.value = ''
}

function resetPhoto() {
  photoToken += 1
  photoFile.value = null
  revokeLocalPreview()
  fileInputKey.value += 1
}

async function showStoredPhoto(path: string) {
  const tokenId = photoToken
  if (!path) return
  try {
    const token = getAccessToken()
    const res = await fetch(path, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    })
    if (!res.ok || tokenId !== photoToken) return
    const blob = await res.blob()
    if (tokenId !== photoToken) return
    revokeLocalPreview()
    localPreview.value = URL.createObjectURL(blob)
  } catch {
    /* preview stays empty */
  }
}

function onFile(e: Event) {
  photoToken += 1
  const file = (e.target as HTMLInputElement).files?.[0] || null
  photoFile.value = file
  revokeLocalPreview()
  if (file) localPreview.value = URL.createObjectURL(file)
}

async function load() {
  loading.value = true
  error.value = null
  try {
    const [goodsRes, groupRes, categoryRes, unitRes] = await Promise.all([
      fetchGoods(),
      fetchGoodsGroups(),
      fetchGoodsCategories(),
      fetchUnitTypes(),
    ])
    items.value = byIdAsc(
      (goodsRes.data || []).filter((g) => {
        const t = (g.type || '').toUpperCase()
        return t !== 'SERVICE' && t !== 'FINISHED_PRODUCT'
      }),
    )
    groups.value = byIdAsc(groupRes || [])
    categories.value = byIdAsc(categoryRes || [])
    units.value = byIdAsc(unitRes || [])
  } catch (e) {
    error.value = formatApiError(e, t('common.loadError'))
  } finally {
    loading.value = false
  }
}

function openCreate() {
  if (writeBlocked.value) return
  editingId.value = null
  Object.assign(form, {
    name: '',
    goodsGroupId: groups.value[0]?.id || 0,
    categoryId: 0,
    unitTypeId: units.value[0]?.id || 0,
    type: 'PRODUCT',
    barcode: '',
    minQuantity: '',
    minPieceQuantity: '',
    lengthMm: '',
    width: 0,
    height: 0,
    thickness: 0,
    weightPerSqm: 0,
  })
  resetPhoto()
  formError.value = null
  modalOpen.value = true
}

const returnTo = computed(() => {
  const value = route.query.return
  return typeof value === 'string' && value.startsWith('/') ? value : ''
})

function clearCreateQuery() {
  if (route.query.create == null) return
  const nextQuery = { ...route.query }
  delete nextQuery.create
  void router.replace({ path: route.path, query: nextQuery })
}

async function openCreateFromQuery() {
  if (route.query.create !== '1') return
  openCreate()
  clearCreateQuery()
}

function goBackToReturn(goodsId?: number) {
  if (!returnTo.value) return false
  try {
    const url = new URL(returnTo.value, window.location.origin)
    if (goodsId && goodsId > 0) url.searchParams.set('selectGoods', String(goodsId))
    void router.push(`${url.pathname}${url.search}${url.hash}`)
    return true
  } catch {
    return false
  }
}

function onCancelModal() {
  modalOpen.value = false
  if (!editingId.value) goBackToReturn()
}

function openEdit(g: Goods) {
  editingId.value = g.id
  let minPieces: string | number = ''
  if (isWindowGoods(g)) {
    if (g.minPieceQuantity != null) minPieces = Number(g.minPieceQuantity)
    else if (g.minQuantity != null) {
      minPieces = kvmToPieces(Number(g.minQuantity), Number(g.width || 0), Number(g.height || 0)) ?? ''
    }
  }
  Object.assign(form, {
    name: g.name || '',
    goodsGroupId: g.goodsGroupId || 0,
    categoryId: g.categoryId || 0,
    unitTypeId: g.unitTypeId || 0,
    type: g.type || 'PRODUCT',
    barcode: g.barcode || '',
    minQuantity: !isWindowGoods(g) && g.minQuantity != null ? Number(g.minQuantity) : '',
    minPieceQuantity: minPieces,
    lengthMm: g.lengthMm != null ? Number(g.lengthMm) : '',
    width: Number(g.width || 0),
    height: Number(g.height || 0),
    thickness: Number(g.thickness || 0),
    weightPerSqm: 0,
  })
  syncWeightFromThickness()
  resetPhoto()
  formError.value = null
  modalOpen.value = true
  void showStoredPhoto(g.photo || '')
}

function buildFormData() {
  const fd = new FormData()
  fd.append('name', form.name.trim())
  fd.append('goodsGroupId', String(form.goodsGroupId))
  fd.append('categoryId', String(form.categoryId || 0))
  fd.append('unitTypeId', String(form.unitTypeId))
  fd.append('type', form.type)
  if (form.barcode.trim()) fd.append('barcode', form.barcode.trim())
  if (form.type === 'WINDOW') {
    const minPieces = optionalNumber(form.minPieceQuantity)
    if (minPieces != null) {
      fd.append('minPieceQuantity', String(minPieces))
      const kvm = piecesToKvm(minPieces, Number(form.width || 0), Number(form.height || 0))
      if (kvm != null) fd.append('minQuantity', String(kvm))
    }
    fd.append('width', String(form.width))
    fd.append('height', String(form.height))
    fd.append('thickness', String(form.thickness))
    fd.append('weightPerSqm', String(form.weightPerSqm))
  } else {
    const minQty = optionalNumber(form.minQuantity)
    if (minQty != null) fd.append('minQuantity', String(minQty))
    const length = optionalNumber(form.lengthMm)
    if (length) fd.append('lengthMm', String(length))
  }
  if (photoFile.value) fd.append('photo', photoFile.value)
  return fd
}

async function onSubmit() {
  saving.value = true
  formError.value = null
  try {
    if (!form.name.trim() || !form.goodsGroupId || !form.unitTypeId || !form.type) {
      formError.value = t('goods.requiredFields')
      return
    }
    if (
      form.type === 'WINDOW' &&
      (Number(form.width) <= 0 ||
        Number(form.height) <= 0 ||
        Number(form.thickness) <= 0 ||
        Number(form.weightPerSqm) <= 0)
    ) {
      formError.value = t('goods.windowSizeRequired')
      return
    }
    const fd = buildFormData()
    if (editingId.value) {
      await updateGoods(editingId.value, fd)
      modalOpen.value = false
      await load()
    } else {
      const created = await createGoods(fd)
      modalOpen.value = false
      const createdId = Number(created.data?.id || 0)
      if (goBackToReturn(createdId)) return
      await load()
    }
  } catch (e) {
    formError.value = formatApiError(e, t('common.saveError'))
  } finally {
    saving.value = false
  }
}

async function onDelete(g: Goods) {
  if (!confirm(t('common.deleteConfirmNamed', { name: g.name }))) return
  try {
    await deleteGoods(g.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e, t('common.deleteError'))
  }
}

function openGroupCreate() {
  if (writeBlocked.value) return
  nameKind.value = 'group'
  nameEditingId.value = null
  nameValue.value = ''
  formError.value = null
  nameModal.value = true
}

function openGroupEdit(gr: GoodsGroup) {
  nameKind.value = 'group'
  nameEditingId.value = gr.id
  nameValue.value = gr.name
  formError.value = null
  nameModal.value = true
}

function openCategoryCreate() {
  if (writeBlocked.value) return
  nameKind.value = 'category'
  nameEditingId.value = null
  nameValue.value = ''
  formError.value = null
  nameModal.value = true
}

function openCategoryEdit(c: GoodsCategory) {
  nameKind.value = 'category'
  nameEditingId.value = c.id
  nameValue.value = c.name
  formError.value = null
  nameModal.value = true
}

async function onCategoryDelete(c: GoodsCategory) {
  if (!confirm(t('common.deleteConfirmNamed', { name: c.name }))) return
  try {
    await deleteGoodsCategory(c.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e, t('common.deleteError'))
  }
}

async function onCategoryStatus(c: GoodsCategory) {
  try {
    await changeGoodsCategoryStatus(c.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e, t('goods.statusError'))
  }
}

function openUnitCreate() {
  if (writeBlocked.value) return
  nameKind.value = 'unit'
  nameEditingId.value = null
  nameValue.value = ''
  formError.value = null
  nameModal.value = true
}

function openUnitEdit(u: UnitType) {
  nameKind.value = 'unit'
  nameEditingId.value = u.id
  nameValue.value = u.name
  formError.value = null
  nameModal.value = true
}

async function onNameSubmit() {
  saving.value = true
  formError.value = null
  try {
    const name = nameValue.value.trim()
    if (nameKind.value === 'group') {
      if (nameEditingId.value) await updateGoodsGroup(nameEditingId.value, name)
      else await createGoodsGroup(name)
    } else if (nameKind.value === 'category') {
      if (nameEditingId.value) await updateGoodsCategory(nameEditingId.value, name)
      else await createGoodsCategory(name)
    } else {
      if (nameEditingId.value) await updateUnitType(nameEditingId.value, name)
      else await createUnitType(name)
    }
    nameModal.value = false
    await load()
  } catch (e) {
    formError.value = formatApiError(e, t('common.saveError'))
  } finally {
    saving.value = false
  }
}

async function onGroupDelete(gr: GoodsGroup) {
  if (!confirm(t('common.deleteConfirmNamed', { name: gr.name }))) return
  try {
    await deleteGoodsGroup(gr.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e, t('common.deleteError'))
  }
}

async function onUnitDelete(u: UnitType) {
  if (!confirm(t('common.deleteConfirmNamed', { name: u.name }))) return
  try {
    await deleteUnitType(u.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e, t('common.deleteError'))
  }
}

function isActiveStatus(status?: string) {
  return !status || status === 'ACTIVE'
}

async function onGroupStatus(gr: GoodsGroup) {
  try {
    await changeGoodsGroupStatus(gr.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e, t('goods.statusError'))
  }
}

async function onUnitStatus(u: UnitType) {
  try {
    await changeUnitTypeStatus(u.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e, t('goods.statusError'))
  }
}

onMounted(async () => {
  await load()
  await openCreateFromQuery()
})
watch(
  () => route.query.create,
  (value) => {
    if (value === '1') void openCreateFromQuery()
  },
)
onBeforeUnmount(revokeLocalPreview)
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.title { font-size: 1.125rem; font-weight: 600; color: #1f2937; }
.sub { font-size: 0.875rem; color: #6b7280; }
.head { display: flex; flex-wrap: wrap; gap: 0.75rem; justify-content: space-between; align-items: center; padding: 1rem 1.25rem; border-bottom: 1px solid #f3f4f6; }
.th { padding: 0.75rem 1.25rem; text-align: left; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.td { padding: 0.75rem 1.25rem; font-size: 0.875rem; color: #4b5563; }
.empty { padding: 2.5rem 1.25rem; text-align: center; font-size: 0.875rem; color: #6b7280; }
.field { height: 2.5rem; width: 100%; border-radius: 0.5rem; border: 1px solid #d1d5db; background: transparent; padding: 0 0.75rem; font-size: 0.875rem; }
.btn { display: inline-flex; height: 2.5rem; align-items: center; justify-content: center; border-radius: 0.5rem; background: #465fff; padding: 0 1.5rem; font-size: 0.875rem; font-weight: 500; color: #fff; white-space: nowrap; min-width: 10.5rem; }
.ghost { height: 2.5rem; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 1rem; font-size: 0.875rem; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem 1rem; font-size: 0.875rem; color: #dc2626; }
.lbl { display: block; margin-bottom: 0.25rem; font-size: 0.875rem; color: #4b5563; }
.field-hint { margin-top: 0.25rem; font-size: 0.75rem; color: #6b7280; }
.field[readonly] { background: #f9fafb; color: #374151; }
.price-group { display: flex; gap: 0.25rem; }
.price-group .field { min-width: 0; }
.price-group .currency-select { width: 4.75rem; flex: none; padding: 0 0.4rem; }
.photo-preview {
  margin-bottom: 0.5rem;
  display: inline-flex;
  overflow: hidden;
  height: 7rem;
  width: 7rem;
  border-radius: 0.75rem;
  border: 1px solid #e5e7eb;
  background: #f9fafb;
}
.photo-preview img { height: 100%; width: 100%; object-fit: cover; }
.tab { height: 2.25rem; border-radius: 0.5rem; border: 1px solid #d1d5db; background: transparent; padding: 0 1rem; font-size: 0.875rem; color: #4b5563; }
.tab.active { background: #465fff; border-color: #465fff; color: #fff; }
.overlay { position: fixed; inset: 0; z-index: 99999; display: flex; align-items: center; justify-content: center; background: rgba(0,0,0,.4); padding: 1rem; }
.modal { width: 100%; max-width: 32rem; border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; padding: 1.25rem; }
.status-toggle {
  position: relative;
  display: inline-flex;
  align-items: center;
  width: 2.75rem;
  height: 1.5rem;
  border-radius: 9999px;
  padding: 0.125rem;
  transition: background 0.2s ease;
}
.status-toggle.on { background: #12b76a; }
.status-toggle.off { background: #d1d5db; }
.status-knob {
  width: 1.25rem;
  height: 1.25rem;
  border-radius: 9999px;
  background: #fff;
  box-shadow: 0 1px 2px rgba(0,0,0,.15);
  transition: transform 0.2s ease;
}
.status-toggle.off .status-knob { transform: translateX(0); }
.status-toggle.on .status-knob { transform: translateX(1.25rem); }
.dark .card, .dark .modal { background: #111827; border-color: #1f2937; }
.dark .title { color: rgba(255,255,255,.9); }
.dark .status-toggle.off { background: #4b5563; }
</style>
