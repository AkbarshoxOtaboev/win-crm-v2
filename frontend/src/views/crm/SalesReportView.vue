<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('nav.salesReport')" />

    <div class="mb-4 flex flex-wrap items-center gap-2">
      <DateField v-model="startDate" class="field" @change="load" />
      <DateField v-model="endDate" class="field" @change="load" />
      <ReportCurrencyToggle :model-value="display" class="ms-auto" @update:model-value="changeCurrency" />
    </div>

    <div v-if="error" class="err mb-4">{{ error }}</div>
    <p v-if="rateMissing" class="mb-4 text-sm text-amber-600">{{ t('reportCurrency.rateMissing') }}</p>

    <div class="mb-4 grid grid-cols-1 gap-4 md:grid-cols-4">
      <article class="stat">
        <p class="stat-label">{{ t('salesReport.orders') }}</p>
        <h4 class="stat-value">{{ activeOrders.length }}</h4>
      </article>
      <article class="stat">
        <p class="stat-label">{{ t('salesReport.totalSales') }}</p>
        <h4 class="stat-value">{{ fmt(totals.sales) }}</h4>
      </article>
      <article class="stat">
        <p class="stat-label">{{ t('salesReport.paid') }}</p>
        <h4 class="stat-value paid">{{ fmt(totals.paid) }}</h4>
      </article>
      <article class="stat">
        <p class="stat-label">{{ t('salesReport.debt') }}</p>
        <h4 class="stat-value debt">{{ fmt(totals.debt) }}</h4>
      </article>
    </div>

    <div class="card mb-4">
      <div class="border-b border-gray-100 px-5 py-4 dark:border-gray-800">
        <h3 class="text-lg font-semibold text-gray-800 dark:text-white/90">{{ t('salesReport.orders') }}</h3>
      </div>
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">{{ t('sales.orderNo') }}</th>
              <th class="th">{{ t('common.date') }}</th>
              <th class="th">{{ t('common.client') }}</th>
              <th class="th">{{ t('salesReport.seller') }}</th>
              <th class="th">{{ t('common.total') }}</th>
              <th class="th">{{ t('salesReport.paid') }}</th>
              <th class="th">{{ t('salesReport.debt') }}</th>
              <th class="th">{{ t('common.status') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading"><td colspan="8" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="orders.length === 0"><td colspan="8" class="empty">{{ t('salesReport.noOrders') }}</td></tr>
            <tr v-for="o in orders" :key="o.id" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td">
                <router-link :to="`/sales/${o.id}`" class="text-brand-500 hover:underline">{{ o.orderNumber || o.id }}</router-link>
              </td>
              <td class="td">{{ formatDate(o.orderDate) }}</td>
              <td class="td">{{ o.clientFullName || '—' }}</td>
              <td class="td">{{ o.userFullName || '—' }}</td>
              <td class="td">{{ moneyIn(o.totalSum, o.currency, t('common.currency')) }}</td>
              <td class="td">{{ moneyIn(o.paidSum, o.currency, t('common.currency')) }}</td>
              <td class="td">{{ moneyIn(o.debtSum, o.currency, t('common.currency')) }}</td>
              <td class="td"><SaleStatusBadge :status="o.orderStatus" /></td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div class="grid grid-cols-1 gap-4 xl:grid-cols-2">
      <div class="card">
        <div class="border-b border-gray-100 px-5 py-4 dark:border-gray-800">
          <h3 class="text-lg font-semibold text-gray-800 dark:text-white/90">{{ t('salesReport.bySeller') }}</h3>
        </div>
        <div class="overflow-x-auto">
          <table class="min-w-full">
            <thead>
              <tr class="border-b border-gray-100 dark:border-gray-800">
                <th class="th">{{ t('salesReport.seller') }}</th>
                <th class="th">{{ t('common.count') }}</th>
                <th class="th">{{ t('common.total') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="bySeller.length === 0"><td colspan="3" class="empty">{{ t('salesReport.empty') }}</td></tr>
              <tr v-for="row in bySeller" :key="row.name" class="border-b border-gray-100 dark:border-gray-800">
                <td class="td">{{ row.name }}</td>
                <td class="td">{{ row.count }}</td>
                <td class="td">{{ fmt(row.sum) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
      <div class="card">
        <div class="border-b border-gray-100 px-5 py-4 dark:border-gray-800">
          <h3 class="text-lg font-semibold text-gray-800 dark:text-white/90">{{ t('salesReport.byClient') }}</h3>
        </div>
        <div class="overflow-x-auto">
          <table class="min-w-full">
            <thead>
              <tr class="border-b border-gray-100 dark:border-gray-800">
                <th class="th">{{ t('common.client') }}</th>
                <th class="th">{{ t('common.count') }}</th>
                <th class="th">{{ t('common.total') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-if="byClient.length === 0"><td colspan="3" class="empty">{{ t('salesReport.empty') }}</td></tr>
              <tr v-for="row in byClient" :key="row.name" class="border-b border-gray-100 dark:border-gray-800">
                <td class="td">{{ row.name }}</td>
                <td class="td">{{ row.count }}</td>
                <td class="td">{{ fmt(row.sum) }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup lang="ts">
import DateField from '@/components/crm/DateField.vue'
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import SaleStatusBadge from '@/components/crm/SaleStatusBadge.vue'
import ReportCurrencyToggle from '@/components/crm/ReportCurrencyToggle.vue'
import { fetchSaleOrdersByDateRange, type SaleOrder } from '@/api/sales'
import { formatApiError } from '@/api/http'
import { formatDate, today } from '@/utils/format'
import { moneyIn, type CurrencyCode } from '@/utils/currency'
import { useReportCurrency } from '@/composables/useReportCurrency'

interface GroupRow {
  name: string
  count: number
  sum: number
}

const { t } = useI18n()
const { display, setDisplay, loadRates, conv, fmt, rateMissing } = useReportCurrency()
const startDate = ref(monthStart())
const endDate = ref(today())
const loading = ref(false)
const error = ref<string | null>(null)
const orders = ref<SaleOrder[]>([])

const activeOrders = computed(() => orders.value.filter((o) => o.orderStatus !== 'CANCELLED'))

const totals = computed(() => ({
  sales: activeOrders.value.reduce((s, o) => s + inDisplay(o, o.totalSum), 0),
  paid: activeOrders.value.reduce((s, o) => s + inDisplay(o, o.paidSum), 0),
  debt: activeOrders.value.reduce((s, o) => s + inDisplay(o, o.debtSum), 0),
}))

function inDisplay(o: SaleOrder, v?: number | null) {
  return conv(v, o.currency, o.exchangeRate, o.orderDate)
}

async function changeCurrency(c: CurrencyCode) {
  setDisplay(c)
  await load()
}

const bySeller = computed(() => groupBy(activeOrders.value, (o) => o.userFullName || '—'))
const byClient = computed(() => groupBy(activeOrders.value, (o) => o.clientFullName || '—'))

function monthStart() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`
}

function groupBy(list: SaleOrder[], keyFn: (o: SaleOrder) => string): GroupRow[] {
  const map = new Map<string, GroupRow>()
  for (const o of list) {
    const name = keyFn(o)
    const cur = map.get(name) || { name, count: 0, sum: 0 }
    cur.count += 1
    cur.sum += inDisplay(o, o.totalSum)
    map.set(name, cur)
  }
  return [...map.values()].sort((a, b) => b.sum - a.sum)
}

async function load() {
  loading.value = true
  error.value = null
  try {
    const [res] = await Promise.all([
      fetchSaleOrdersByDateRange(`${startDate.value}T00:00:00`, `${endDate.value}T23:59:59`),
      loadRates(startDate.value, endDate.value),
    ])
    orders.value = [...(res.data || [])].sort((a, b) => String(b.orderDate || '').localeCompare(String(a.orderDate || '')))
  } catch (e) {
    error.value = formatApiError(e, t('salesReport.loadError'))
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.field { height: 2.5rem; border-radius: 0.5rem; border: 1px solid #d1d5db; background: transparent; padding: 0 0.75rem; font-size: 0.875rem; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem 1rem; font-size: 0.875rem; color: #dc2626; }
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.th { padding: 0.75rem 1.25rem; text-align: left; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.td { padding: 0.75rem 1.25rem; font-size: 0.875rem; color: #4b5563; }
.empty { padding: 2.5rem 1.25rem; text-align: center; font-size: 0.875rem; color: #6b7280; }
.stat { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; padding: 1.25rem; }
.stat-label { font-size: 0.875rem; color: #4b5563; }
.stat-value { margin-top: 0.25rem; font-size: 1.25rem; font-weight: 700; color: #1f2937; }
.stat-value.paid { color: #059669; }
.stat-value.debt { color: #dc2626; }
.dark .stat-label { color: #9ca3af; }
.dark .stat-value { color: rgba(255, 255, 255, 0.92); }
.dark .stat-value.paid { color: #34d399; }
.dark .stat-value.debt { color: #f87171; }
</style>
