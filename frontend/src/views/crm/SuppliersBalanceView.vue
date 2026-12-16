<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('suppliersBalance.title')" />

    <div class="mb-4 flex flex-wrap items-center gap-2">
      <button type="button" class="tab" :class="{ active: tab === 'balances' }" @click="tab = 'balances'">
        {{ t('suppliersBalance.tabBalances') }}
      </button>
      <button
        v-if="auth.can('SUPPLIER_PAYMENT_VIEW')"
        type="button"
        class="tab"
        :class="{ active: tab === 'payments' }"
        @click="tab = 'payments'"
      >
        {{ t('suppliersBalance.tabPayments') }}
      </button>
      <button
        v-if="auth.can('SUPPLIER_PAYMENT_CREATE')"
        type="button"
        class="btn ms-auto"
        :disabled="writeBlocked"
        @click="openPayment()"
      >
        <Banknote class="h-4 w-4" />
        {{ t('suppliersBalance.newPayment') }}
      </button>
    </div>

    <div v-show="tab === 'balances'" class="card">
      <div class="head">
        <div>
          <h3 class="title">{{ t('suppliersBalance.title') }}</h3>
          <p class="sub">{{ t('suppliersBalance.subtitle') }}</p>
        </div>
        <div class="flex items-center gap-2">
          <div class="period-toggle" role="radiogroup" :aria-label="t('suppliersBalance.currency')">
            <button
              v-for="mode in CURRENCY_MODES"
              :key="mode"
              type="button"
              class="period-btn"
              :class="{ active: (mode === 'all' ? '' : mode) === currencyFilter }"
              role="radio"
              :aria-checked="(mode === 'all' ? '' : mode) === currencyFilter"
              @click="currencyFilter = mode === 'all' ? '' : mode"
            >
              {{ t(`suppliersBalance.currencyMode.${mode}`) }}
            </button>
          </div>
          <button type="button" class="icon-btn" :title="t('common.filter')" @click="showFilters = !showFilters">
            <ListFilter class="h-4 w-4" />
          </button>
          <button type="button" class="icon-btn" :title="t('common.refresh')" :disabled="loading" @click="load">
            <RefreshCw class="h-4 w-4" :class="{ 'animate-spin': loading }" />
          </button>
        </div>
      </div>

      <div v-if="showFilters" class="filters">
        <div class="flex flex-wrap items-end gap-3">
          <label class="lbl min-w-[16rem] flex-1">
            {{ t('suppliersBalance.search') }}
            <input
              v-model="search"
              type="search"
              class="field"
              :placeholder="t('suppliersBalance.searchPlaceholder')"
            />
          </label>
          <label class="check">
            <input v-model="onlyDebtors" type="checkbox" class="h-4 w-4 rounded border-gray-300" />
            {{ t('suppliersBalance.onlyDebtors') }}
          </label>
        </div>
      </div>

      <div class="stats">
        <div class="stat stat-blue">
          <div class="stat-label">{{ t('suppliersBalance.purchaseSum') }}</div>
          <div v-for="c in totalsCurrencies" :key="c" class="stat-value">{{ fmt(totals[c]?.purchase, c) }}</div>
        </div>
        <div class="stat stat-green">
          <div class="stat-label">{{ t('suppliersBalance.paid') }}</div>
          <div v-for="c in totalsCurrencies" :key="c" class="stat-value paid">{{ fmt(totals[c]?.paid, c) }}</div>
        </div>
        <div class="stat stat-red">
          <div class="stat-label">{{ t('suppliersBalance.debt') }}</div>
          <div v-for="c in totalsCurrencies" :key="c" class="stat-value debt">{{ fmt(totals[c]?.debt, c) }}</div>
        </div>
      </div>

      <div v-if="error" class="err mx-5 mb-4">{{ error }}</div>

      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">ID</th>
              <th class="th">{{ t('common.supplier') }}</th>
              <th class="th">{{ t('suppliersBalance.purchaseSum') }}</th>
              <th class="th th-paid">{{ t('suppliersBalance.paid') }}</th>
              <th class="th th-debt">{{ t('suppliersBalance.debt') }}</th>
              <th class="th">{{ t('suppliersBalance.lastUpdated') }}</th>
              <th class="th text-end">{{ t('common.actions') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading"><td colspan="7" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="filtered.length === 0"><td colspan="7" class="empty">{{ t('suppliersBalance.empty') }}</td></tr>
            <tr v-for="b in filtered" :key="b.id || `${b.supplierId}-${b.currency}`" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td">{{ b.supplierId || b.id }}</td>
              <td class="td">
                <router-link class="link" :to="`/suppliers/${b.supplierId}`">
                  {{ b.supplierName || b.supplierId }}
                </router-link>
                <span v-if="!currencyFilter" class="cur-badge">{{ t(`suppliersBalance.currencyMode.${curOf(b)}`) }}</span>
              </td>
              <td class="td">{{ fmt(b.totalPurchase, curOf(b)) }}</td>
              <td class="td amount-paid">{{ fmt(b.totalPaid, curOf(b)) }}</td>
              <td class="td amount-debt">{{ fmt(debtOf(b), curOf(b)) }}</td>
              <td class="td">{{ formatDate(b.lastUpdated || b.updatedAt) }}</td>
              <td class="td text-end">
                <div class="inline-flex items-center gap-3">
                  <button
                    v-if="auth.can('SUPPLIER_PAYMENT_CREATE') && b.supplierId"
                    type="button"
                    class="pay-btn"
                    :disabled="writeBlocked"
                    @click="openPayment(b.supplierId, debtOf(b), curOf(b))"
                  >
                    {{ t('suppliersBalance.pay') }}
                  </button>
                  <button
                    v-if="auth.can('SUPPLIER_PAYMENT_VIEW') && b.supplierId"
                    type="button"
                    class="link"
                    @click="showHistory(b.supplierId)"
                  >
                    {{ t('suppliersBalance.history') }}
                  </button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-if="tab === 'payments'" class="card">
      <div class="head">
        <div>
          <h3 class="title">{{ t('suppliersBalance.paymentsTitle') }}</h3>
          <p class="sub">{{ t('suppliersBalance.paymentsSubtitle') }}</p>
        </div>
        <button type="button" class="icon-btn" :title="t('common.refresh')" :disabled="paymentsLoading" @click="loadPayments">
          <RefreshCw class="h-4 w-4" :class="{ 'animate-spin': paymentsLoading }" />
        </button>
      </div>

      <div class="filters">
        <div class="flex flex-wrap items-end gap-3">
          <label class="lbl min-w-[14rem] flex-1">
            {{ t('common.supplier') }}
            <select v-model.number="paymentFilter.supplierId" class="field" @change="loadPayments">
              <option :value="0">{{ t('suppliersBalance.allSuppliers') }}</option>
              <option v-for="s in suppliers" :key="s.id" :value="s.id">{{ s.name }}</option>
            </select>
          </label>
          <label class="lbl">
            {{ t('suppliersBalance.fromDate') }}
            <DateField v-model="paymentFilter.from" class="field" @change="loadPayments" />
          </label>
          <label class="lbl">
            {{ t('suppliersBalance.toDate') }}
            <DateField v-model="paymentFilter.to" class="field" @change="loadPayments" />
          </label>
          <label class="lbl min-w-[14rem] flex-1">
            {{ t('suppliersBalance.search') }}
            <input v-model="paymentSearch" type="search" class="field" :placeholder="t('suppliersBalance.paymentSearchPlaceholder')" />
          </label>
          <label class="lbl">
            {{ t('common.perPage') }}
            <select v-model.number="paymentLimit" class="field limit-field">
              <option v-for="n in PAYMENT_LIMITS" :key="n" :value="n">{{ t('common.perPageN', { n }) }}</option>
              <option :value="0">{{ t('common.all') }}</option>
            </select>
          </label>
        </div>
      </div>

      <div class="px-5 pt-4 text-sm text-gray-600 dark:text-gray-400">
        {{ t('suppliersBalance.paymentsTotal') }}:
        <span
          v-for="(c, i) in paymentsTotalCurrencies"
          :key="c"
          class="font-semibold text-gray-800 dark:text-white/90"
        >{{ i > 0 ? ' · ' : '' }}{{ fmt(paymentsTotal[c], c) }}</span>
      </div>

      <div v-if="paymentsError" class="err mx-5 mt-4">{{ paymentsError }}</div>

      <div class="overflow-x-auto pt-2">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">#</th>
              <th class="th">{{ t('common.date') }}</th>
              <th class="th">{{ t('common.supplier') }}</th>
              <th class="th">{{ t('common.amount') }}</th>
              <th class="th">{{ t('suppliersBalance.rateColumn') }}</th>
              <th class="th">{{ t('suppliersBalance.paymentType') }}</th>
              <th class="th">{{ t('suppliersBalance.cashSource') }}</th>
              <th class="th">{{ t('common.note') }}</th>
              <th class="th">{{ t('suppliersBalance.createdBy') }}</th>
              <th class="th text-end">{{ t('common.actions') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="paymentsLoading"><td colspan="10" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="filteredPayments.length === 0"><td colspan="10" class="empty">{{ t('suppliersBalance.noPayments') }}</td></tr>
            <tr v-for="p in pagedPayments" :key="p.id" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td">{{ p.id }}</td>
              <td class="td">{{ formatDate(p.paidDate) }}</td>
              <td class="td font-medium text-gray-800 dark:text-white/90">{{ p.supplierName || p.supplierId }}</td>
              <td class="td">
                <span class="font-semibold text-emerald-600 dark:text-emerald-400">{{ fmt(p.paidSumm, p.currency) }}</span>
                <span v-if="p.debtCurrency && p.debtCurrency !== (p.currency || 'UZS')" class="sub-line">
                  {{ t('suppliersBalance.closedDebt', { value: fmt(p.appliedAmount, p.debtCurrency), rate: formatRate(p.exchangeRate) }) }}
                </span>
              </td>
              <td class="td">{{ paymentRate(p) }}</td>
              <td class="td">{{ p.paymentTypeName || '—' }}</td>
              <td class="td">
                <span class="source-badge" :class="(p.cashSource || 'OPERATIONAL') === 'VAULT' ? 'vault' : 'ops'">
                  {{ (p.cashSource || 'OPERATIONAL') === 'VAULT' ? t('suppliersBalance.vault') : t('suppliersBalance.operational') }}
                </span>
              </td>
              <td class="td">{{ p.comment || '—' }}</td>
              <td class="td">{{ p.createdUsername || '—' }}</td>
              <td class="td text-end">
                <RowActions
                  :edit="auth.isElevated && auth.can('SUPPLIER_PAYMENT_EDIT') && !writeBlocked"
                  :remove="auth.isElevated && auth.can('SUPPLIER_PAYMENT_DELETE') && !writeBlocked"
                  @edit="openPaymentEdit(p)"
                  @delete="onPaymentDelete(p)"
                />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <div v-if="filteredPayments.length && paymentLimit > 0" class="pager">
        <span class="pager-info">{{ paymentPage + 1 }} / {{ paymentTotalPages }}</span>
        <button type="button" class="ghost" :disabled="paymentPage <= 0" @click="paymentPage -= 1">{{ t('common.prev') }}</button>
        <button type="button" class="ghost" :disabled="paymentPage >= paymentTotalPages - 1" @click="paymentPage += 1">{{ t('common.next') }}</button>
      </div>
    </div>

    <div v-if="paymentModal" class="fixed inset-0 z-99999 flex items-center justify-center bg-black/40 p-4">
      <div class="pay-modal w-full max-w-3xl rounded-2xl border border-gray-200 bg-white p-5 dark:border-gray-800 dark:bg-gray-900 sm:p-6">
        <div class="mb-4 flex items-start justify-between gap-3">
          <div>
            <h3 class="text-lg font-semibold text-gray-800 dark:text-white/90">
              {{ editingPaymentId ? t('suppliersBalance.editPayment') : t('suppliersBalance.newPaymentTitle') }}
            </h3>
            <p class="mt-0.5 text-xs text-gray-500">{{ t('suppliersBalance.expenseNoticeShort') }}</p>
          </div>
          <button type="button" class="ghost h-9 shrink-0" @click="paymentModal = false">{{ t('common.cancel') }}</button>
        </div>
        <div v-if="formError" class="err mb-3">{{ formError }}</div>
        <form class="pay-form" @submit.prevent="onPaymentSubmit">
          <label class="lbl pay-span-2">
            {{ t('common.supplier') }}
            <select v-model.number="form.supplierId" required class="field" :disabled="!!editingPaymentId">
              <option :value="0" disabled>{{ t('common.select') }}</option>
              <option v-for="s in suppliers" :key="s.id" :value="s.id">{{ s.name }}</option>
            </select>
          </label>

          <div :class="{ 'pay-span-2': !auth.isElevated }">
            <span class="lbl">{{ t('suppliersBalance.debtTarget') }}</span>
            <div class="period-toggle debt-toggle" role="radiogroup" :aria-label="t('suppliersBalance.debtTarget')">
              <button type="button" class="period-btn" :class="{ active: form.debtTarget === 'SUMMA' }" @click="form.debtTarget = 'SUMMA'">
                {{ t('suppliersBalance.debtTargetSum') }}
              </button>
              <button type="button" class="period-btn" :class="{ active: form.debtTarget === 'CASH' }" @click="form.debtTarget = 'CASH'">
                {{ t('suppliersBalance.debtTargetCash') }}
              </button>
            </div>
          </div>

          <div v-if="auth.isElevated">
            <span class="lbl">{{ t('suppliersBalance.cashSource') }}</span>
            <div class="period-toggle debt-toggle" role="radiogroup" :aria-label="t('suppliersBalance.cashSource')">
              <button type="button" class="period-btn" :class="{ active: form.cashSource === 'OPERATIONAL' }" @click="form.cashSource = 'OPERATIONAL'">
                {{ t('suppliersBalance.operational') }}
              </button>
              <button
                type="button"
                class="period-btn"
                :class="{ active: form.cashSource === 'VAULT' }"
                :title="t('suppliersBalance.vaultHint')"
                @click="form.cashSource = 'VAULT'"
              >
                {{ t('suppliersBalance.vault') }}
              </button>
              <button
                v-if="canUseInvestor"
                type="button"
                class="period-btn"
                :class="{ active: form.cashSource === 'INVESTOR' }"
                @click="form.cashSource = 'INVESTOR'"
              >
                {{ t('suppliersBalance.investor') }}
              </button>
            </div>
          </div>

          <div>
            <span class="lbl">{{ t('suppliersBalance.debtCurrency') }}</span>
            <div class="period-toggle debt-toggle" role="radiogroup" :aria-label="t('suppliersBalance.debtCurrency')">
              <button
                v-for="c in CURRENCIES"
                :key="`debt-${c}`"
                type="button"
                class="period-btn"
                :class="{ active: form.debtCurrency === c }"
                @click="form.debtCurrency = c"
              >
                {{ t(`suppliersBalance.currencyMode.${c}`) }}
              </button>
            </div>
          </div>

          <div>
            <span class="lbl">{{ t('suppliersBalance.payCurrency') }}</span>
            <div class="period-toggle debt-toggle" role="radiogroup" :aria-label="t('suppliersBalance.payCurrency')">
              <button
                v-for="c in CURRENCIES"
                :key="`pay-${c}`"
                type="button"
                class="period-btn"
                :class="{ active: form.payCurrency === c }"
                :disabled="!hasPaymentType(c)"
                @click="setPayCurrency(c)"
              >
                {{ t(`suppliersBalance.currencyMode.${c}`) }}
              </button>
            </div>
          </div>

          <div
            v-if="form.supplierId && form.debtTarget && form.debtCurrency && !editingPaymentId"
            class="debt-hint pay-span-2"
          >
            <span>{{ t('suppliersBalance.currentDebt') }}: <strong>{{ fmt(selectedSupplierDebt, form.debtCurrency) }}</strong></span>
            <button
              v-if="selectedSupplierDebt > 0 && form.payCurrency && (!isCross || form.exchangeRate > 0)"
              type="button"
              class="link text-xs"
              @click="payFull"
            >
              {{ t('suppliersBalance.payFull') }}
            </button>
          </div>

          <label class="lbl">
            {{ t('suppliersBalance.paymentType') }}
            <select v-model.number="form.paymentTypeId" required class="field" :disabled="!form.payCurrency">
              <option :value="0" disabled>{{ t('common.select') }}</option>
              <option v-for="pt in filteredPaymentTypes" :key="pt.id" :value="pt.id">{{ pt.name }}</option>
            </select>
            <span v-if="cashLeft !== null && form.payCurrency" class="cash-left" :class="{ bad: exceedsCash }">
              {{ t('suppliersBalance.cashLeft', { sum: moneyIn(cashLeft, form.payCurrency) }) }}
            </span>
          </label>

          <label class="lbl">
            {{ t('common.date') }}
            <input v-model="form.paidDate" type="datetime-local" required class="field" />
          </label>

          <label class="lbl" :class="{ 'pay-span-2': !isCross }">
            {{ t('common.amount') }}{{ form.payCurrency ? ` (${currencySymbol(form.payCurrency, t('common.currency'))})` : '' }}
            <input :value="amountText" inputmode="decimal" required class="field" placeholder="0" :disabled="!form.payCurrency" @input="onAmountInput" />
          </label>

          <label v-if="isCross" class="lbl">
            {{ t('suppliersBalance.rate') }}
            <input
              :value="rateText"
              inputmode="decimal"
              autocomplete="off"
              required
              class="field"
              :placeholder="rateLoading ? t('exchangeRates.rateLoading') : '0'"
              :title="cbuRateDate ? `${t('exchangeRates.cbuRate')} · ${cbuRateDate.split('-').reverse().join('.')}` : t('suppliersBalance.rateRequired')"
              @input="onRateInput"
            />
          </label>

          <div v-if="isCross && form.paidSumm > 0 && form.exchangeRate > 0" class="close-preview pay-span-2">
            {{ t('suppliersBalance.willClose', { value: fmt(appliedPreview, form.debtCurrency) }) }}
          </div>

          <label class="lbl pay-span-2">
            {{ t('common.note') }}
            <input v-model="form.comment" type="text" class="field" maxlength="400" />
          </label>

          <div class="pay-actions pay-span-2">
            <button type="submit" class="btn" :disabled="saving">
              {{ saving ? t('common.saving') : t('common.save') }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup lang="ts">
import DateField from '@/components/crm/DateField.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { Banknote, ListFilter, RefreshCw } from 'lucide-vue-next'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import RowActions from '@/components/crm/RowActions.vue'
import {
  createSupplierPayment,
  deleteSupplierPayment,
  fetchSupplierBalances,
  fetchSuppliers,
  filterSupplierPayments,
  updateSupplierPayment,
  type CashSource,
  type Supplier,
  type SupplierBalance,
  type SupplierPayment,
} from '@/api/suppliers'
import { fetchWarehouseOrdersBySupplier, type WarehouseOrder } from '@/api/warehouseOrders'
import { fetchPaymentTypes, type PaymentType } from '@/api/payments'
import { fetchCashAvailable, type CashAvailable } from '@/api/expenses'
import { formatApiError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { useFilialScope } from '@/composables/useFilialScope'
import { formatAmountInput, formatDate, nowLocal, toApiDate } from '@/utils/format'
import { CURRENCIES, currencySymbol, formatRate, moneyIn, type CurrencyCode } from '@/utils/currency'
import { useCbuRate } from '@/composables/useCbuRate'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const { writeBlocked } = useFilialScope()

const tab = ref<'balances' | 'payments'>('balances')
const items = ref<SupplierBalance[]>([])
const loading = ref(false)
const error = ref<string | null>(null)
const showFilters = ref(true)
const search = ref('')
const onlyDebtors = ref(false)
const CURRENCY_MODES = ['all', 'UZS', 'USD'] as const
const currencyFilter = ref<CurrencyCode | ''>('')

const suppliers = ref<Supplier[]>([])
const paymentTypes = ref<PaymentType[]>([])

const payments = ref<SupplierPayment[]>([])
const paymentsLoading = ref(false)
const paymentsError = ref<string | null>(null)
const paymentSearch = ref('')
const paymentFilter = reactive({ supplierId: 0, from: '', to: '' })
const PAYMENT_LIMITS = [10, 20, 50, 100]
const paymentLimit = ref(20)
const paymentPage = ref(0)

const paymentModal = ref(false)
const editingPaymentId = ref<number | null>(null)
const cash = ref<CashAvailable[]>([])
const editingSpend = ref<{ paymentTypeId: number; amount: number; cashSource: CashSource } | null>(null)
const saving = ref(false)
const formError = ref<string | null>(null)
const amountText = ref('')
const rateText = ref('')
const rateTouched = ref(false)
const form = reactive({
  supplierId: 0,
  paidSumm: 0,
  paidDate: nowLocal(),
  paymentTypeId: 0,
  comment: '',
  debtCurrency: null as CurrencyCode | null,
  payCurrency: null as CurrencyCode | null,
  exchangeRate: 0,
  debtTarget: '' as '' | 'SUMMA' | 'CASH',
  cashSource: '' as '' | CashSource,
})
const hintOrders = ref<WarehouseOrder[]>([])
const hintPayments = ref<SupplierPayment[]>([])

watch([() => paymentModal.value, () => form.supplierId], async ([open, id]) => {
  if (!open || !id) return
  const [ordersRes, paymentsRes] = await Promise.all([
    fetchWarehouseOrdersBySupplier(id).catch(() => null),
    filterSupplierPayments({ supplierId: id }, 0, 500).catch(() => null),
  ])
  if (form.supplierId !== id) return
  hintOrders.value = ordersRes?.data || []
  hintPayments.value = paymentsRes?.data?.content || []
})

function debtOf(b: SupplierBalance) {
  if (b.totalDebt != null) return Number(b.totalDebt)
  if (b.balance != null) return Number(b.balance)
  return Math.max(0, Number(b.totalPurchase || 0) - Number(b.totalPaid || 0))
}

function hasAmounts(b: SupplierBalance) {
  return Number(b.totalPurchase || 0) !== 0 || Number(b.totalPaid || 0) !== 0 || debtOf(b) !== 0
}

function curOf(b: SupplierBalance): CurrencyCode {
  return b.currency || 'UZS'
}

function fmt(v: number | null | undefined, currency?: CurrencyCode | null) {
  return moneyIn(Number(v || 0), currency, t('common.currency'))
}

function paymentRate(p: SupplierPayment) {
  if (!p.debtCurrency || p.debtCurrency === (p.currency || 'UZS') || !(Number(p.exchangeRate) > 0)) return '—'
  return formatRate(p.exchangeRate)
}

function formatRateInput(raw: string) {
  const cleaned = raw.replace(/\s/g, '').replace(',', '.').replace(/[^\d.]/g, '')
  const dot = cleaned.indexOf('.')
  const intPart = (dot === -1 ? cleaned : cleaned.slice(0, dot)).replace(/^0+(?=\d)/, '')
  const fraction = dot === -1 ? '' : cleaned.slice(dot + 1).replace(/\./g, '').slice(0, 4)
  const grouped = intPart.replace(/\B(?=(\d{3})+(?!\d))/g, ' ')
  const text = dot === -1 ? grouped : `${grouped}.${fraction}`
  const value = Number(`${intPart || '0'}.${fraction || '0'}`)
  return { text, value: Number.isFinite(value) ? value : 0 }
}


const filtered = computed(() => {
  const q = search.value.trim().toLowerCase()
  return [...items.value]
    .filter((b) => {
      if (!hasAmounts(b)) return false
      if (onlyDebtors.value && debtOf(b) <= 0) return false
      if (currencyFilter.value && curOf(b) !== currencyFilter.value) return false
      if (!q) return true
      const id = String(b.supplierId || b.id || '')
      const name = (b.supplierName || '').toLowerCase()
      return id.includes(q) || name.includes(q)
    })
    .sort(
      (a, b) =>
        Number(a.supplierId || a.id || 0) - Number(b.supplierId || b.id || 0) ||
        CURRENCIES.indexOf(curOf(a)) - CURRENCIES.indexOf(curOf(b)),
    )
})

type Totals = { purchase: number; paid: number; debt: number }

const totals = computed(() => {
  const acc: Partial<Record<CurrencyCode, Totals>> = {}
  for (const b of filtered.value) {
    const row = (acc[curOf(b)] ??= { purchase: 0, paid: 0, debt: 0 })
    row.purchase += Number(b.totalPurchase || 0)
    row.paid += Number(b.totalPaid || 0)
    row.debt += debtOf(b)
  }
  return acc
})

/** Valyutalar hech qachon qo'shilmaydi - har biri alohida qatorda; bo'sh bo'lsa so'mda 0. */
const totalsCurrencies = computed<CurrencyCode[]>(() => {
  const list = CURRENCIES.filter((c) => totals.value[c])
  return list.length ? list : ['UZS']
})

const filteredPayments = computed(() => {
  const q = paymentSearch.value.trim().toLowerCase()
  if (!q) return payments.value
  return payments.value.filter((p) =>
    [p.id, p.supplierName, p.comment, p.paymentTypeName, p.createdUsername, p.paidSumm]
      .some((v) => String(v ?? '').toLowerCase().includes(q)),
  )
})

const paymentTotalPages = computed(() => {
  if (paymentLimit.value <= 0) return 1
  return Math.max(1, Math.ceil(filteredPayments.value.length / paymentLimit.value))
})

const pagedPayments = computed(() => {
  if (paymentLimit.value <= 0) return filteredPayments.value
  const start = paymentPage.value * paymentLimit.value
  return filteredPayments.value.slice(start, start + paymentLimit.value)
})

watch([paymentSearch, paymentLimit], () => {
  paymentPage.value = 0
})
watch(paymentTotalPages, (total) => {
  if (paymentPage.value > total - 1) paymentPage.value = Math.max(0, total - 1)
})

const paymentsTotal = computed(() => {
  const acc: Partial<Record<CurrencyCode, number>> = {}
  for (const p of filteredPayments.value) {
    const c = p.currency || 'UZS'
    acc[c] = (acc[c] || 0) + Number(p.paidSumm || 0)
  }
  return acc
})

const paymentsTotalCurrencies = computed<CurrencyCode[]>(() => {
  const list = CURRENCIES.filter((c) => paymentsTotal.value[c] != null)
  return list.length ? list : ['UZS']
})

function paymentDebtTarget(p: SupplierPayment): 'SUMMA' | 'CASH' {
  return p.debtTarget === 'CASH' ? 'CASH' : 'SUMMA'
}

/** Tanlangan maqsad bo‘yicha qarz: SUMMA = kirim summasi − summa to‘lovlar; CASH = naqd − naqd to‘lovlar. */
const selectedSupplierDebt = computed(() => {
  if (!form.debtCurrency || !form.debtTarget) return 0
  const currency = form.debtCurrency
  const target = form.debtTarget
  const purchase = hintOrders.value
    .filter((o) => (o.currency || 'UZS') === currency)
    .reduce((sum, o) => {
      if (target === 'CASH') return sum + Number(o.cashTotal || 0)
      return sum + Number(o.totalSum || 0)
    }, 0)
  const paid = hintPayments.value
    .filter(
      (p) =>
        paymentDebtTarget(p) === target &&
        (p.debtCurrency || p.currency || 'UZS') === currency,
    )
    .reduce((sum, p) => sum + Number(p.appliedAmount ?? p.paidSumm ?? 0), 0)
  return Math.max(0, purchase - paid)
})

const paymentCurrency = computed<CurrencyCode | null>(() => form.payCurrency)
const isCross = computed(
  () => !!form.payCurrency && !!form.debtCurrency && form.payCurrency !== form.debtCurrency,
)
const filteredPaymentTypes = computed(() => {
  if (!form.payCurrency) return []
  return paymentTypes.value.filter((pt) => (pt.currency || 'UZS') === form.payCurrency)
})

function hasPaymentType(currency: CurrencyCode) {
  return paymentTypes.value.some((pt) => (pt.currency || 'UZS') === currency)
}

function round2(v: number) {
  return Math.round(v * 100) / 100
}

/** Backend bilan bir xil: so'm → $ bo'lishda, $ → so'm ko'paytirishda, 2 xonagacha. */
function convert(amount: number, from: CurrencyCode, to: CurrencyCode) {
  if (from === to) return amount
  if (!(form.exchangeRate > 0)) return 0
  return from === 'UZS' ? round2(amount / form.exchangeRate) : round2(amount * form.exchangeRate)
}

const appliedPreview = computed(() =>
  form.payCurrency && form.debtCurrency
    ? convert(form.paidSumm, form.payCurrency, form.debtCurrency)
    : 0,
)

function payFull() {
  if (!form.debtCurrency || !form.payCurrency) return
  setAmount(convert(selectedSupplierDebt.value, form.debtCurrency, form.payCurrency))
}

function setAmount(value: number) {
  form.paidSumm = value
  amountText.value = value > 0 ? formatAmountInput(String(value)).text : ''
}

/** Valyuta almashtirilganda summarni konvert qilish (kurs kelguncha kutadi). */
const pendingPayConvertFrom = ref<CurrencyCode | null>(null)

function setPayCurrency(currency: CurrencyCode) {
  if (!hasPaymentType(currency) || form.payCurrency === currency) return
  if (form.payCurrency) pendingPayConvertFrom.value = form.payCurrency
  form.payCurrency = currency
  form.paymentTypeId = 0
}

function flushPayConvert() {
  const from = pendingPayConvertFrom.value
  const to = form.payCurrency
  if (!from || !to) return
  if (from === to) {
    pendingPayConvertFrom.value = null
    return
  }
  if (!(form.paidSumm > 0)) {
    pendingPayConvertFrom.value = null
    return
  }
  if (!(form.exchangeRate > 0) && from !== to) return
  setAmount(convert(form.paidSumm, from, to))
  pendingPayConvertFrom.value = null
}

watch([() => form.payCurrency, () => form.exchangeRate], flushPayConvert)

const { rate: cbuRate, rateDate: cbuRateDate, loading: rateLoading } = useCbuRate(
  () => (isCross.value ? (form.payCurrency !== 'UZS' ? form.payCurrency : form.debtCurrency) : null),
  () => form.paidDate,
)

watch(
  [isCross, cbuRate],
  () => {
    if (!isCross.value) {
      form.exchangeRate = 0
      rateTouched.value = false
      rateText.value = ''
      return
    }
    if (rateTouched.value) return
    form.exchangeRate = cbuRate.value
    rateText.value = cbuRate.value > 0 ? formatRateInput(String(cbuRate.value)).text : ''
  },
  { immediate: true },
)

function onRateInput(e: Event) {
  const el = e.target as HTMLInputElement
  const { text, value } = formatRateInput(el.value)
  rateText.value = text
  el.value = text
  rateTouched.value = true
  form.exchangeRate = value
}

function onAmountInput(e: Event) {
  const el = e.target as HTMLInputElement
  const { text, value } = formatAmountInput(el.value)
  amountText.value = text
  el.value = text
  form.paidSumm = value
}

const canUseInvestor = computed(
  () => auth.hasRole('SUPER_ADMIN') || auth.hasRole('DIRECTOR'),
)

function poolOf(c: CashAvailable, source: CashSource) {
  if (source === 'VAULT') return Number(c.vaultAvailable ?? 0)
  if (source === 'INVESTOR') return Number(c.investorAvailable ?? 0)
  return Number(c.operationalAvailable ?? c.available ?? 0)
}

const cashLeft = computed<number | null>(() => {
  if (!form.paymentTypeId) return null
  if (auth.isElevated && !form.cashSource) return null
  const source: CashSource = form.cashSource || 'OPERATIONAL'
  const c = cash.value.find((x) => x.paymentTypeId === form.paymentTypeId)
  if (!c) return null
  const spend = editingSpend.value
  const returned =
    spend && spend.paymentTypeId === c.paymentTypeId && spend.cashSource === source ? spend.amount : 0
  return poolOf(c, source) + returned
})

const exceedsCash = computed(() => cashLeft.value !== null && form.paidSumm > cashLeft.value + 1e-9)

async function loadCash() {
  try {
    cash.value = ((await fetchCashAvailable()).data || []).map((c) => ({
      ...c,
      available: Number(c.available || 0),
      operationalAvailable: Number(c.operationalAvailable ?? c.available ?? 0),
      vaultAvailable: Number(c.vaultAvailable ?? 0),
      investorAvailable: Number(c.investorAvailable ?? 0),
    }))
  } catch {
    cash.value = []
  }
}

function openPayment(supplierId?: number, _debt?: number, _currency: CurrencyCode = 'UZS') {
  editingPaymentId.value = null
  editingSpend.value = null
  pendingPayConvertFrom.value = null
  rateTouched.value = false
  rateText.value = ''
  loadCash()
  formError.value = null
  form.supplierId = supplierId || 0
  form.paidDate = nowLocal()
  form.debtCurrency = null
  form.payCurrency = null
  form.debtTarget = ''
  form.paymentTypeId = 0
  form.comment = ''
  form.cashSource = ''
  form.exchangeRate = 0
  setAmount(0)
  amountText.value = ''
  paymentModal.value = true
}

function openPaymentEdit(p: SupplierPayment) {
  editingPaymentId.value = p.id
  const source: CashSource = p.cashSource || 'OPERATIONAL'
  editingSpend.value = p.paymentTypeId
    ? { paymentTypeId: p.paymentTypeId, amount: Number(p.paidSumm || 0), cashSource: source }
    : null
  loadCash()
  formError.value = null
  form.supplierId = p.supplierId || 0
  form.paidDate = p.paidDate ? p.paidDate.slice(0, 16) : nowLocal()
  form.debtCurrency = p.debtCurrency || p.currency || null
  form.payCurrency = p.currency || null
  form.debtTarget = p.debtTarget || 'SUMMA'
  form.paymentTypeId = p.paymentTypeId || 0
  form.comment = p.comment || ''
  form.cashSource = auth.isElevated ? source : ''
  const savedRate = Number(p.exchangeRate || 0)
  const cross = !!form.debtCurrency && !!form.payCurrency && form.debtCurrency !== form.payCurrency
  rateTouched.value = cross && savedRate > 0
  form.exchangeRate = cross ? savedRate : 0
  rateText.value = cross && savedRate > 0 ? formatRateInput(String(savedRate)).text : ''
  setAmount(Number(p.paidSumm || 0))
  paymentModal.value = true
}

async function onPaymentSubmit() {
  formError.value = null
  if (!form.supplierId) {
    formError.value = t('suppliersBalance.fillRequired')
    return
  }
  const debtTarget = form.debtTarget
  if (!debtTarget) {
    formError.value = t('suppliersBalance.debtTargetRequired')
    return
  }
  if (auth.isElevated && !form.cashSource) {
    formError.value = t('suppliersBalance.cashSourceRequired')
    return
  }
  if (!form.debtCurrency) {
    formError.value = t('suppliersBalance.debtCurrencyRequired')
    return
  }
  if (!form.payCurrency || !form.paymentTypeId) {
    formError.value = t('suppliersBalance.payCurrencyRequired')
    return
  }
  if (!(form.paidSumm > 0)) {
    formError.value = t('suppliersBalance.amountRequired')
    return
  }
  if (isCross.value && !(form.exchangeRate > 0)) {
    formError.value = t('suppliersBalance.rateRequired')
    return
  }
  if (exceedsCash.value) {
    formError.value = t('suppliersBalance.cashExceeds', {
      sum: moneyIn(Math.max(cashLeft.value || 0, 0), form.payCurrency),
    })
    return
  }
  const payload = {
    supplierId: form.supplierId,
    paidSumm: form.paidSumm,
    paidDate: toApiDate(form.paidDate),
    paymentTypeId: form.paymentTypeId,
    comment: form.comment.trim() || undefined,
    debtCurrency: form.debtCurrency,
    exchangeRate: isCross.value && form.exchangeRate > 0 ? form.exchangeRate : undefined,
    debtTarget,
    cashSource: (form.cashSource || 'OPERATIONAL') as CashSource,
  }
  saving.value = true
  try {
    if (editingPaymentId.value) await updateSupplierPayment(editingPaymentId.value, payload)
    else await createSupplierPayment(payload)
    paymentModal.value = false
    await Promise.all([load(), tab.value === 'payments' ? loadPayments() : Promise.resolve()])
  } catch (e) {
    formError.value = formatApiError(e)
  } finally {
    saving.value = false
  }
}

async function onPaymentDelete(p: SupplierPayment) {
  if (!confirm(t('suppliersBalance.deleteConfirm', { id: p.id }))) return
  try {
    await deleteSupplierPayment(p.id)
    await Promise.all([load(), loadPayments()])
  } catch (e) {
    paymentsError.value = formatApiError(e)
  }
}

function showHistory(supplierId: number) {
  paymentFilter.supplierId = supplierId
  tab.value = 'payments'
}

async function load() {
  loading.value = true
  error.value = null
  try {
    const res = await fetchSupplierBalances(0, 500)
    items.value = res.data?.content || []
  } catch (e) {
    error.value = formatApiError(e)
  } finally {
    loading.value = false
  }
}

async function loadPayments() {
  paymentsLoading.value = true
  paymentsError.value = null
  paymentPage.value = 0
  try {
    const res = await filterSupplierPayments({
      supplierId: paymentFilter.supplierId || undefined,
      fromDate: paymentFilter.from ? `${paymentFilter.from}T00:00:00` : undefined,
      toDate: paymentFilter.to ? `${paymentFilter.to}T23:59:59` : undefined,
    }, 0, 2000)
    payments.value = res.data?.content || []
  } catch (e) {
    paymentsError.value = formatApiError(e)
  } finally {
    paymentsLoading.value = false
  }
}

async function loadLookups() {
  const canPay = auth.can('SUPPLIER_PAYMENT_CREATE') || auth.can('SUPPLIER_PAYMENT_VIEW')
  if (!canPay) return
  const [s, pt] = await Promise.allSettled([fetchSuppliers(0, 500), fetchPaymentTypes()])
  if (s.status === 'fulfilled') suppliers.value = s.value.data?.content || []
  if (pt.status === 'fulfilled') paymentTypes.value = pt.value.data?.content || []
}

watch(tab, (v) => {
  if (v === 'payments') loadPayments()
})

async function openEditFromQuery() {
  const raw = route.query.editPayment
  const id = Number(Array.isArray(raw) ? raw[0] : raw)
  if (!id) return
  tab.value = 'payments'
  await loadPayments()
  const payment = payments.value.find((p) => p.id === id)
  if (payment && auth.can('SUPPLIER_PAYMENT_EDIT') && !writeBlocked.value) {
    openPaymentEdit(payment)
  }
  const nextQuery = { ...route.query }
  delete nextQuery.editPayment
  void router.replace({ query: nextQuery })
}

onMounted(async () => {
  await Promise.all([load(), loadLookups()])
  await openEditFromQuery()
})
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.title { font-size: 1.125rem; font-weight: 600; color: #1f2937; }
.sub { margin-top: 0.25rem; font-size: 0.875rem; color: #6b7280; }
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; padding: 1.25rem 1.25rem 1rem; border-bottom: 1px solid #f3f4f6; }
.filters { padding: 1rem 1.25rem; border-bottom: 1px solid #f3f4f6; }
.lbl { display: flex; flex-direction: column; gap: 0.35rem; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.check { display: inline-flex; align-items: center; gap: 0.5rem; height: 2.5rem; font-size: 0.875rem; color: #374151; white-space: nowrap; }
.stats { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 1rem; padding: 1.25rem; }
.stat { border-radius: 0.75rem; border: 1px solid #e5e7eb; background: #fff; padding: 1rem 1.1rem; border-bottom-width: 3px; }
.stat-blue { border-bottom-color: #465fff; }
.stat-green { border-bottom-color: #10b981; }
.stat-red { border-bottom-color: #ef4444; }
.stat-label { font-size: 0.8125rem; color: #6b7280; margin-bottom: 0.35rem; }
.stat-value { font-size: 1.25rem; font-weight: 700; color: #111827; }
.stat-value.paid { color: #059669; }
.stat-value.debt { color: #dc2626; }
.th { padding: 0.75rem 1rem; text-align: start; font-size: 0.75rem; font-weight: 500; color: #6b7280; white-space: nowrap; }
.th.text-end { text-align: end; }
.th-paid { color: #059669; font-weight: 600; }
.th-debt { color: #dc2626; font-weight: 600; }
.td { padding: 0.75rem 1rem; font-size: 0.875rem; color: #4b5563; }
.td.amount-paid { color: #059669; font-weight: 600; }
.td.amount-debt { color: #dc2626; font-weight: 600; }
.empty { padding: 2rem; text-align: center; color: #6b7280; }
.field { height: 2.5rem; width: 100%; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.75rem; font-size: 0.875rem; background: #fff; color: #1f2937; }
.field.textarea { height: auto; padding-block: 0.5rem; }
.field:disabled { background: #f9fafb; color: #6b7280; }
.icon-btn { display: inline-flex; height: 2.5rem; width: 2.5rem; align-items: center; justify-content: center; border-radius: 0.5rem; border: 1px solid #d1d5db; color: #4b5563; background: #fff; }
.link { color: #465fff; font-weight: 500; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem; color: #dc2626; font-size: 0.875rem; }
.tab { border-radius: 0.5rem; border: 1px solid #e5e7eb; background: #fff; padding: 0.5rem 1rem; font-size: 0.875rem; font-weight: 500; color: #4b5563; }
.tab.active { border-color: #465fff; background: #465fff; color: #fff; }
.btn { display: inline-flex; align-items: center; gap: 0.4rem; border-radius: 0.5rem; background: #465fff; padding: 0.55rem 1rem; font-size: 0.875rem; font-weight: 500; color: #fff; }
.btn:disabled { opacity: 0.5; cursor: not-allowed; }
.btn-outline { border-radius: 0.5rem; border: 1px solid #d1d5db; background: #fff; padding: 0.55rem 1rem; font-size: 0.875rem; color: #374151; }
.limit-field { width: 7.5rem; }
.pager { display: flex; flex-wrap: wrap; align-items: center; justify-content: flex-end; gap: 0.5rem; border-top: 1px solid #f3f4f6; padding: 0.75rem 1.25rem; }
.pager-info { font-size: 0.875rem; color: #6b7280; }
.ghost { height: 2.25rem; display: inline-flex; align-items: center; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.75rem; font-size: 0.875rem; white-space: nowrap; background: #fff; }
.ghost:disabled { opacity: 0.5; cursor: not-allowed; }
.pay-btn { border-radius: 0.5rem; background: #ecfdf5; padding: 0.3rem 0.75rem; font-size: 0.8125rem; font-weight: 600; color: #059669; }
.pay-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.pay-form {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 0.75rem 1rem;
  align-items: start;
}
.pay-span-2 { grid-column: 1 / -1; }
.pay-actions { display: flex; justify-content: flex-end; padding-top: 0.25rem; }
.dark .pay-modal { border-color: #1f2937; background: #111827; }
.debt-hint {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 0.5rem;
  border-radius: 0.5rem;
  background: #fef2f2;
  padding: 0.45rem 0.75rem;
  font-size: 0.8125rem;
  color: #b91c1c;
}
.cash-left { font-size: 0.75rem; font-weight: 500; color: #039855; }
.cash-left.bad { color: #d92d20; }
.close-preview { border-radius: 0.5rem; background: #eff6ff; padding: 0.45rem 0.75rem; font-size: 0.8125rem; font-weight: 500; color: #1d4ed8; }
@media (max-width: 640px) {
  .pay-form { grid-template-columns: 1fr; }
}
.cur-badge { margin-inline-start: 0.4rem; border-radius: 0.375rem; background: #ecfdf5; padding: 0.05rem 0.4rem; font-size: 0.6875rem; font-weight: 600; color: #047857; }
.period-toggle { display: inline-grid; grid-template-columns: repeat(3, minmax(4.5rem, 1fr)); gap: 0.15rem; height: 2.5rem; border-radius: 0.6rem; background: #f2f4f7; padding: 0.15rem; }
.debt-toggle { grid-template-columns: repeat(2, minmax(0, 1fr)); width: 100%; }
.period-btn { display: inline-flex; height: 100%; align-items: center; justify-content: center; border-radius: 0.45rem; padding: 0 0.75rem; font-size: 0.8125rem; font-weight: 600; color: #667085; white-space: nowrap; cursor: pointer; }
.period-btn:hover:not(.active):not(:disabled) { color: #344054; background: rgb(255 255 255 / 60%); }
.period-btn.active { background: #fff; color: #465fff; box-shadow: 0 1px 3px rgba(16, 24, 40, 0.12); }
.period-btn:disabled { opacity: 0.45; cursor: not-allowed; }
:global(html.dark .period-toggle) { background: rgb(255 255 255 / 5%); }
:global(html.dark .period-btn) { color: #98a2b3; }
:global(html.dark .period-btn.active) { background: #1d2939; color: #9cb0ff; }
.sub-line { display: block; font-size: 0.75rem; color: #6b7280; }
.source-badge { display: inline-flex; align-items: center; border-radius: 9999px; padding: 0.125rem 0.5rem; font-size: 0.75rem; font-weight: 600; white-space: nowrap; }
.source-badge.ops { background: #eff4ff; color: #3538cd; }
.source-badge.vault { background: #f4f3ff; color: #5925dc; }
.dark .card { border-color: #1f2937; background: rgba(255, 255, 255, 0.03); }
.dark .head, .dark .filters { border-bottom-color: #1f2937; }
.dark .title { color: rgba(255, 255, 255, 0.9); }
.dark .sub, .dark .lbl, .dark .th, .dark .empty { color: #9ca3af; }
.dark .th-paid { color: #34d399; }
.dark .th-debt { color: #f87171; }
.dark .td { color: #d1d5db; }
.dark .td.amount-paid { color: #34d399; }
.dark .td.amount-debt { color: #f87171; }
.dark .check { color: #d1d5db; }
.dark .stat { border-color: #1f2937; background: rgba(255, 255, 255, 0.03); }
.dark .stat-blue { border-bottom-color: #465fff !important; }
.dark .stat-green { border-bottom-color: #10b981 !important; }
.dark .stat-red { border-bottom-color: #ef4444 !important; }
.dark .stat-label { color: #9ca3af; }
.dark .stat-value { color: rgba(255, 255, 255, 0.92); }
.dark .stat-value.paid { color: #34d399; }
.dark .stat-value.debt { color: #f87171; }
.dark .field, .dark .icon-btn, .dark .btn-outline { border-color: #374151; background: #111827; color: #e5e7eb; }
.dark .field:disabled { background: #1f2937; color: #9ca3af; }
.dark .tab { border-color: #374151; background: #111827; color: #d1d5db; }
.dark .tab.active { border-color: #465fff; background: #465fff; color: #fff; }
.dark .pay-btn { background: rgba(16, 185, 129, 0.12); color: #34d399; }
.dark .debt-hint { background: rgba(239, 68, 68, 0.12); color: #fca5a5; }
.dark .close-preview { background: rgba(59, 130, 246, 0.12); color: #93c5fd; }
.dark .cur-badge { background: rgba(16, 185, 129, 0.12); color: #34d399; }
.dark .sub-line { color: #9ca3af; }
.dark .source-badge.ops { background: rgb(70 95 255 / 14%); color: #9cb0ff; }
.dark .source-badge.vault { background: rgb(122 90 248 / 16%); color: #bdb4fe; }
.dark .err { border-color: rgba(239, 68, 68, 0.3); background: rgba(239, 68, 68, 0.1); color: #fca5a5; }
@media (max-width: 768px) {
  .stats { grid-template-columns: 1fr; }
}
</style>
