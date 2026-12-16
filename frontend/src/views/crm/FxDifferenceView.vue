<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('nav.fxDifference')" />

    <section class="mb-5">
      <div class="filter-bar">
        <div class="min-w-0">
          <h3 class="text-base font-semibold text-gray-800 dark:text-white/90">{{ t('nav.fxDifference') }}</h3>
          <p class="mt-0.5 text-xs text-gray-500 dark:text-gray-400">
            {{ source === 'SUPPLIER' ? t('fxDifference.hintSupplier') : t('fxDifference.hint') }}
          </p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <div class="period-toggle" role="radiogroup" :aria-label="t('fxDifference.source')">
            <button
              type="button"
              class="period-btn"
              :class="{ active: source === 'CLIENT' }"
              role="radio"
              :aria-checked="source === 'CLIENT'"
              @click="setSource('CLIENT')"
            >
              {{ t('fxDifference.sourceClient') }}
            </button>
            <button
              type="button"
              class="period-btn"
              :class="{ active: source === 'SUPPLIER' }"
              role="radio"
              :aria-checked="source === 'SUPPLIER'"
              @click="setSource('SUPPLIER')"
            >
              {{ t('fxDifference.sourceSupplier') }}
            </button>
          </div>
          <DateField v-model="startDate" class="field" @change="load" />
          <DateField v-model="endDate" class="field" @change="load" />
        </div>
      </div>
    </section>

    <div v-if="error" class="err mb-4">{{ error }}</div>

    <div class="mb-4 grid grid-cols-1 gap-3 sm:grid-cols-3">
      <article class="stat">
        <p class="stat-label">{{ t('fxDifference.total') }}</p>
        <h4 class="stat-value" :class="toneOf(report?.totalDifference)">{{ signed(report?.totalDifference) }}</h4>
      </article>
      <article class="stat">
        <p class="stat-label">{{ t('fxDifference.gain') }}</p>
        <h4 class="stat-value gain">{{ signed(report?.totalGain) }}</h4>
      </article>
      <article class="stat">
        <p class="stat-label">{{ t('fxDifference.loss') }}</p>
        <h4 class="stat-value loss">{{ signed(report?.totalLoss) }}</h4>
      </article>
    </div>

    <p v-if="source === 'CLIENT' && report && report.unallocatedCount > 0" class="mb-4 text-sm text-amber-600 dark:text-amber-400">
      {{ t('fxDifference.unallocated', { n: report.unallocatedCount }) }}
    </p>

    <div class="card">
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">{{ t('fxDifference.payment') }}</th>
              <th class="th">{{ source === 'SUPPLIER' ? t('fxDifference.supplier') : t('common.client') }}</th>
              <th v-if="source === 'CLIENT'" class="th">{{ t('fxDifference.order') }}</th>
              <th class="th text-right">{{ t('fxDifference.applied') }}</th>
              <th class="th text-right">
                {{ source === 'SUPPLIER' ? t('fxDifference.marketRate') : t('fxDifference.orderRate') }}
              </th>
              <th class="th text-right">{{ t('fxDifference.paymentRate') }}</th>
              <th class="th text-right">{{ t('fxDifference.difference') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading"><td :colspan="colCount" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="rows.length === 0"><td :colspan="colCount" class="empty">{{ emptyText }}</td></tr>
            <tr v-for="r in rows" :key="`${source}-${r.paymentId}`" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td whitespace-nowrap">
                #{{ r.paymentId }} · {{ formatDate(r.paymentDate) }}
                <div v-if="r.paidCurrency !== r.debtCurrency" class="text-xs text-gray-500 dark:text-gray-400">
                  {{ t('fxDifference.paidIn', { amount: moneyIn(r.paidAmount, r.paidCurrency, som) }) }}
                </div>
              </td>
              <td class="td">
                <template v-if="source === 'SUPPLIER'">
                  <router-link
                    v-if="r.supplierId"
                    :to="`/suppliers/${r.supplierId}`"
                    class="text-brand-500 hover:underline"
                  >
                    {{ r.supplierName || '—' }}
                  </router-link>
                  <span v-else>{{ r.supplierName || '—' }}</span>
                </template>
                <template v-else>
                  <router-link v-if="r.clientId" :to="`/clients/${r.clientId}`" class="text-brand-500 hover:underline">
                    {{ r.clientFullName || '—' }}
                  </router-link>
                  <span v-else>—</span>
                </template>
              </td>
              <td v-if="source === 'CLIENT'" class="td whitespace-nowrap">
                <router-link :to="`/sales/${r.saleOrderId}`" class="text-brand-500 hover:underline">
                  {{ r.orderNumber || r.saleOrderId }}
                </router-link>
                <div class="text-xs text-gray-500 dark:text-gray-400">{{ formatDate(r.orderDate) }}</div>
              </td>
              <td class="td text-right whitespace-nowrap">{{ moneyIn(r.appliedAmount, r.debtCurrency, som) }}</td>
              <td class="td text-right whitespace-nowrap">
                {{ formatRate(r.orderRate) }}
                <div class="text-xs text-gray-500 dark:text-gray-400">{{ moneyIn(r.orderBase, 'UZS', som) }}</div>
              </td>
              <td class="td text-right whitespace-nowrap">
                {{ formatRate(r.paymentRate) }}
                <div class="text-xs text-gray-500 dark:text-gray-400">{{ moneyIn(r.paymentBase, 'UZS', som) }}</div>
              </td>
              <td class="td text-right whitespace-nowrap font-semibold" :class="toneOf(r.difference)">
                {{ signed(r.difference) }}
              </td>
            </tr>
          </tbody>
        </table>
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
import { fetchFxDifference, type FxDifference, type FxSource } from '@/api/dashboard'
import { formatApiError } from '@/api/http'
import { formatDate, today } from '@/utils/format'
import { formatRate, moneyIn } from '@/utils/currency'

const { t } = useI18n()
const som = computed(() => t('common.currency'))
const startDate = ref(monthStart())
const endDate = ref(today())
const source = ref<FxSource>('CLIENT')
const loading = ref(false)
const error = ref<string | null>(null)
const report = ref<FxDifference | null>(null)

const rows = computed(() => report.value?.rows || [])
const colCount = computed(() => (source.value === 'CLIENT' ? 7 : 6))
const emptyText = computed(() =>
  source.value === 'SUPPLIER' ? t('fxDifference.emptySupplier') : t('fxDifference.empty'),
)

function monthStart() {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-01`
}

function signed(v?: number | null) {
  const n = Number(v || 0)
  const text = moneyIn(Math.abs(n), 'UZS', som.value)
  if (n > 0) return `+${text}`
  if (n < 0) return `−${text}`
  return text
}

function toneOf(v?: number | null) {
  const n = Number(v || 0)
  return n > 0 ? 'gain' : n < 0 ? 'loss' : ''
}

function setSource(next: FxSource) {
  if (source.value === next) return
  source.value = next
  load()
}

async function load() {
  loading.value = true
  error.value = null
  try {
    const res = await fetchFxDifference(startDate.value, endDate.value, source.value)
    report.value = res.data || null
  } catch (e) {
    error.value = formatApiError(e, t('fxDifference.loadError'))
    report.value = null
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.filter-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 0.75rem 1rem;
  border-radius: 1rem;
  border: 1px solid #e5e7eb;
  background: #fff;
  padding: 1rem 1.25rem;
}
.period-toggle {
  display: inline-flex;
  border-radius: 0.5rem;
  border: 1px solid #d1d5db;
  background: #f9fafb;
  padding: 0.15rem;
  gap: 0.15rem;
}
.period-btn {
  height: 2.25rem;
  border-radius: 0.4rem;
  padding: 0 0.85rem;
  font-size: 0.8rem;
  font-weight: 500;
  color: #4b5563;
  background: transparent;
}
.period-btn.active {
  background: #fff;
  color: #111827;
  box-shadow: 0 1px 2px rgb(16 24 40 / 8%);
}
.field {
  height: 2.5rem;
  border-radius: 0.5rem;
  border: 1px solid #d1d5db;
  background: transparent;
  padding: 0 0.75rem;
  font-size: 0.875rem;
}
.err {
  border-radius: 0.5rem;
  border: 1px solid #fecaca;
  background: #fef2f2;
  padding: 0.75rem 1rem;
  font-size: 0.875rem;
  color: #dc2626;
}
.card {
  border-radius: 1rem;
  border: 1px solid #e5e7eb;
  background: #fff;
}
.th {
  padding: 0.75rem 1.25rem;
  text-align: left;
  font-size: 0.75rem;
  font-weight: 500;
  color: #6b7280;
}
.th.text-right { text-align: right; }
.td {
  padding: 0.75rem 1.25rem;
  font-size: 0.875rem;
  color: #4b5563;
}
.empty {
  padding: 2.5rem 1.25rem;
  text-align: center;
  font-size: 0.875rem;
  color: #6b7280;
}
.stat {
  border-radius: 1rem;
  border: 1px solid #e5e7eb;
  background: #fff;
  padding: 1.15rem 1.25rem;
}
.stat-label { font-size: 0.875rem; color: #4b5563; }
.stat-value {
  margin-top: 0.25rem;
  font-size: 1.25rem;
  font-weight: 700;
  color: #1f2937;
}
.gain { color: #059669; }
.loss { color: #dc2626; }
.dark .filter-bar,
.dark .card,
.dark .stat {
  border-color: #1f2937;
  background: rgba(255, 255, 255, 0.03);
}
.dark .period-toggle {
  border-color: #374151;
  background: #111827;
}
.dark .period-btn { color: #9ca3af; }
.dark .period-btn.active {
  background: #1f2937;
  color: rgba(255, 255, 255, 0.92);
}
.dark .stat-label { color: #9ca3af; }
.dark .stat-value { color: rgba(255, 255, 255, 0.92); }
.dark .gain { color: #34d399; }
.dark .loss { color: #f87171; }
</style>
