<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('stockHistory.breadcrumb')" />

    <div class="card mb-4 p-5">
      <div class="mb-4">
        <h3 class="text-lg font-semibold text-gray-800 dark:text-white/90">{{ t('stockHistory.breadcrumb') }}</h3>
        <p class="mt-1 text-sm text-gray-500">{{ t('stockHistory.subtitle') }}</p>
      </div>

      <div class="flex flex-wrap items-center gap-2">
        <label class="date-range">
          <CalendarDays class="h-4 w-4 shrink-0 text-gray-400" />
          <DateField v-model="startDate" class="date-input" />
          <span class="text-gray-400">—</span>
          <DateField v-model="endDate" class="date-input" />
        </label>
        <DateRangePresets v-model:start="startDate" v-model:end="endDate" />
        <button type="button" class="icon-btn ms-auto" :title="t('common.refresh')" :disabled="loading" @click="load">
          <RefreshCw class="h-4 w-4" :class="{ 'animate-spin': loading }" />
        </button>
      </div>

      <div class="mt-3 flex flex-wrap gap-2">
        <select v-model.number="warehouseFilter" class="field w-48" @change="load">
          <option :value="0">{{ t('stockHistory.allWarehouses') }}</option>
          <option v-for="w in warehouses" :key="w.id" :value="w.id">{{ w.name }}</option>
        </select>
        <select v-model.number="goodsFilter" class="field min-w-48 flex-1">
          <option :value="0">{{ t('stockHistory.allGoods') }}</option>
          <option v-for="g in goodsOptions" :key="g.id" :value="g.id">{{ g.name }}</option>
        </select>
        <select v-model="typeFilter" class="field w-52">
          <option value="">{{ t('stockHistory.allTypes') }}</option>
          <option value="IN">{{ t('stockHistory.typeIn') }}</option>
          <option value="OUT">{{ t('stockHistory.typeOut') }}</option>
        </select>
      </div>
    </div>

    <div v-if="error" class="err mb-4">{{ error }}</div>

    <div class="card overflow-x-auto">
      <table class="min-w-full">
        <thead>
          <tr class="border-b border-gray-100 dark:border-gray-800">
            <th class="th">#</th>
            <th class="th">{{ t('common.date') }}</th>
            <th class="th">{{ t('common.type') }}</th>
            <th class="th">{{ t('common.product') }}</th>
            <th class="th">{{ t('common.warehouse') }}</th>
            <th class="th text-end">{{ t('common.count') }}</th>
            <th class="th">{{ t('stockHistory.warehouseOrder') }}</th>
            <th class="th">{{ t('stockHistory.saleOrder') }}</th>
            <th class="th">{{ t('stockHistory.user') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading">
            <td colspan="9" class="empty">{{ t('common.loading') }}</td>
          </tr>
          <tr v-else-if="filtered.length === 0">
            <td colspan="9" class="empty">{{ t('stockHistory.empty') }}</td>
          </tr>
          <tr v-for="h in filtered" :key="h.id" class="border-b border-gray-100 dark:border-gray-800">
            <td class="td text-gray-400">{{ h.id }}</td>
            <td class="td whitespace-nowrap">{{ formatDate(h.createdAt) }}</td>
            <td class="td">
              <span class="type-pill" :class="statusOf(h) === 'IN' ? 'in' : 'out'">
                {{ statusOf(h) === 'IN' ? t('stockHistory.typeInShort') : t('stockHistory.typeOutShort') }}
              </span>
            </td>
            <td class="td">{{ h.goodsName || h.goodsId }}</td>
            <td class="td">{{ h.warehouseName || h.warehouseId }}</td>
            <td class="td whitespace-nowrap text-end font-medium" :class="statusOf(h) === 'IN' ? 'text-success-600' : 'text-error-600'">
              {{ statusOf(h) === 'IN' ? '+' : '−' }}{{ formatQty(h.count) }}
            </td>
            <td class="td">
              <router-link
                v-if="h.warehouseOrderId"
                :to="`/warehouse-orders/${h.warehouseOrderId}/edit`"
                class="link"
              >
                #{{ h.warehouseOrderId }}
              </router-link>
              <span v-else class="text-gray-300">—</span>
            </td>
            <td class="td">
              <router-link v-if="h.saleOrderId" :to="`/sales/${h.saleOrderId}`" class="link">
                #{{ h.saleOrderId }}
              </router-link>
              <span v-else class="text-gray-300">—</span>
            </td>
            <td class="td">{{ h.createdUsername || '—' }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </AdminLayout>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { CalendarDays, RefreshCw } from 'lucide-vue-next'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import DateField from '@/components/crm/DateField.vue'
import DateRangePresets from '@/components/crm/DateRangePresets.vue'
import {
  fetchStockHistories,
  fetchStockHistoriesByGoods,
  fetchStockHistoriesByWarehouse,
  type StockHistory,
} from '@/api/stocks'
import { fetchWarehouses, type Warehouse } from '@/api/warehouses'
import { fetchGoods, type Goods } from '@/api/goods'
import { formatApiError } from '@/api/http'
import { formatDate } from '@/utils/format'

const { t, locale } = useI18n()

const histories = ref<StockHistory[]>([])
const warehouses = ref<Warehouse[]>([])
const goodsOptions = ref<Goods[]>([])
const warehouseFilter = ref(0)
const goodsFilter = ref(0)
const typeFilter = ref<'IN' | 'OUT' | ''>('')
const loading = ref(false)
const error = ref<string | null>(null)

const startDate = ref(monthStart())
const endDate = ref(today())

function today() {
  const d = new Date()
  return iso(d)
}

function monthStart() {
  const d = new Date()
  d.setDate(1)
  return iso(d)
}

function iso(d: Date) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

function statusOf(h: StockHistory): 'IN' | 'OUT' {
  const raw = String(h.stockStatus || h.movementType || h.type || '').toUpperCase()
  return raw === 'IN' ? 'IN' : 'OUT'
}

function formatQty(v?: number | null) {
  return Number(v || 0).toLocaleString(locale.value, { maximumFractionDigits: 4 })
}

function dayKey(isoDateTime?: string | null) {
  if (!isoDateTime) return ''
  return String(isoDateTime).slice(0, 10)
}

const filtered = computed(() => {
  const from = startDate.value
  const to = endDate.value
  return histories.value.filter((h) => {
    const day = dayKey(h.createdAt)
    if (from && day && day < from) return false
    if (to && day && day > to) return false
    if (goodsFilter.value && h.goodsId !== goodsFilter.value) return false
    if (typeFilter.value && statusOf(h) !== typeFilter.value) return false
    return true
  })
})

async function load() {
  loading.value = true
  error.value = null
  try {
    const [whRes, goodsRes] = await Promise.all([fetchWarehouses(), fetchGoods()])
    warehouses.value = whRes.data || []
    goodsOptions.value = goodsRes.data || []

    let histRes
    if (warehouseFilter.value) {
      histRes = await fetchStockHistoriesByWarehouse(warehouseFilter.value)
    } else if (goodsFilter.value) {
      histRes = await fetchStockHistoriesByGoods(goodsFilter.value)
    } else {
      histRes = await fetchStockHistories()
    }
    histories.value = histRes.data || []
  } catch (e) {
    error.value = formatApiError(e)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.card {
  border-radius: 1rem;
  border: 1px solid #e5e7eb;
  background: #fff;
}
.dark .card {
  border-color: #1f2937;
  background: rgb(255 255 255 / 0.03);
}
.date-range {
  display: inline-flex;
  align-items: center;
  gap: 0.5rem;
  height: 2.5rem;
  border-radius: 0.5rem;
  border: 1px solid #d1d5db;
  background: #fff;
  padding: 0 0.75rem;
}
.dark .date-range {
  border-color: #374151;
  background: #111827;
}
.date-input {
  border: 0;
  background: transparent;
  font-size: 0.875rem;
  color: #374151;
  outline: none;
}
.dark .date-input {
  color: #e5e7eb;
}
.icon-btn {
  display: inline-flex;
  height: 2.5rem;
  width: 2.5rem;
  align-items: center;
  justify-content: center;
  border-radius: 0.5rem;
  border: 1px solid #d1d5db;
  background: #fff;
  color: #4b5563;
}
.dark .icon-btn {
  border-color: #374151;
  background: transparent;
  color: #d1d5db;
}
.field {
  height: 2.5rem;
  border-radius: 0.5rem;
  border: 1px solid #d1d5db;
  background: transparent;
  padding: 0 0.75rem;
  font-size: 0.875rem;
  color: #374151;
}
.dark .field {
  border-color: #374151;
  color: #e5e7eb;
}
.th {
  padding: 0.75rem 1rem;
  text-align: left;
  font-size: 0.75rem;
  font-weight: 500;
  color: #6b7280;
  white-space: nowrap;
}
.th.text-end,
.td.text-end {
  text-align: end;
}
.td {
  padding: 0.75rem 1rem;
  font-size: 0.875rem;
  color: #4b5563;
}
.dark .td {
  color: #d1d5db;
}
.empty {
  padding: 2.5rem 1.25rem;
  text-align: center;
  font-size: 0.875rem;
  color: #6b7280;
}
.err {
  border-radius: 0.5rem;
  border: 1px solid #fecaca;
  background: #fef2f2;
  padding: 0.75rem 1rem;
  font-size: 0.875rem;
  color: #dc2626;
}
.type-pill {
  display: inline-flex;
  border-radius: 9999px;
  padding: 0.15rem 0.65rem;
  font-size: 0.75rem;
  font-weight: 600;
  white-space: nowrap;
}
.type-pill.in {
  background: #ecfdf3;
  color: #027a48;
}
.type-pill.out {
  background: #fef3f2;
  color: #b42318;
}
.dark .type-pill.in {
  background: rgb(18 183 106 / 0.15);
  color: #6ce9a6;
}
.dark .type-pill.out {
  background: rgb(240 68 56 / 0.15);
  color: #fda29b;
}
.link {
  font-weight: 600;
  color: #465fff;
}
.link:hover {
  text-decoration: underline;
}
</style>
