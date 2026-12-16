<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('nav.managerCash')" />

    <section class="mb-5">
      <div class="mb-3 flex flex-wrap items-center justify-between gap-3">
        <div class="min-w-0">
          <h3 class="flex items-center gap-2 text-base font-semibold text-gray-800 dark:text-white/90">
            <Landmark class="h-4 w-4 text-brand-500" />
            {{ t('managerCash.title') }}
          </h3>
          <p class="text-xs text-gray-500 dark:text-gray-400">{{ t('managerCash.subtitle') }}</p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <div class="period-toggle cols-4" role="radiogroup" :aria-label="t('managerCash.title')">
            <button
              v-for="mode in POOLS"
              :key="mode"
              type="button"
              class="period-btn"
              :class="{ active: cashPool === mode }"
              role="radio"
              :aria-checked="cashPool === mode"
              @click="cashPool = mode"
            >
              {{ t(`managerCash.${poolLabelKey(mode)}`) }}
            </button>
          </div>
          <button
            v-if="canConvertCash"
            type="button"
            class="btn btn-with-icon"
            @click="openConversionModal"
          >
            <ArrowLeftRight class="h-4 w-4" />
            {{ t('managerCash.conversion') }}
          </button>
          <button
            v-if="cardOrder.length > 0"
            type="button"
            class="ghost-btn"
            :title="t('managerCash.resetOrder')"
            @click="resetCardOrder"
          >
            {{ t('managerCash.resetOrder') }}
          </button>
          <button
            type="button"
            class="icon-btn"
            :title="t('managerCash.refresh')"
            :disabled="cashLoading"
            @click="reload"
          >
            <RefreshCw class="h-4 w-4" :class="{ 'animate-spin': cashLoading }" />
          </button>
        </div>
      </div>
      <p class="mb-3 text-xs text-gray-500 dark:text-gray-400">{{ poolHint }}</p>
      <p class="mb-3 text-xs text-gray-400 dark:text-gray-500">{{ t('managerCash.reorderHint') }}</p>

      <div v-if="cashError" class="err mb-3">{{ cashError }}</div>
      <div v-else-if="cashLoading && orderedCash.length === 0" class="empty">{{ t('common.loading') }}</div>
      <div v-else-if="orderedCash.length === 0 && currencyTotals.length === 0" class="empty">
        {{ t('managerCash.empty') }}
      </div>
      <div v-else class="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5">
        <draggable
          v-model="orderedCash"
          item-key="paymentTypeId"
          handle=".card-drag-handle"
          class="contents"
          :animation="180"
          @end="persistCardOrder"
        >
          <template #item="{ element: c }">
            <div
              class="kassa-card"
              :class="[`tone-${cashKind(c)}`, { negative: poolAmount(c) < 0 }]"
            >
              <span class="flex items-start justify-between gap-2">
                <span class="flex items-center gap-1.5">
                  <button type="button" class="card-drag-handle" :title="t('managerCash.dragCard')">
                    <GripVertical class="h-4 w-4" />
                  </button>
                  <span class="kassa-icon"><component :is="cashIcon(c)" class="h-5 w-5" /></span>
                </span>
                <span class="cur-badge" :class="c.currency === 'USD' ? 'usd' : 'uzs'">
                  {{ c.currency === 'USD' ? '$' : t('expenses.uzs') }}
                </span>
              </span>
              <span class="mt-3 block truncate text-sm text-gray-500 dark:text-gray-400">{{ c.paymentTypeName }}</span>
              <span class="kassa-amount">{{ moneyIn(poolAmount(c), c.currency, t('common.currency')) }}</span>
              <span v-if="cashPool === 'ALL'" class="pool-split">
                {{ t('managerCash.operational') }}: {{ moneyIn(opsOf(c), c.currency, t('common.currency')) }}
                · {{ t('managerCash.vault') }}: {{ moneyIn(vaultOf(c), c.currency, t('common.currency')) }}
                <template v-if="Math.abs(investorOf(c)) > 1e-9">
                  · {{ t('managerCash.investor') }}: {{ moneyIn(investorOf(c), c.currency, t('common.currency')) }}
                </template>
              </span>
            </div>
          </template>
        </draggable>
        <div
          v-for="tot in currencyTotals"
          :key="tot.currency"
          class="kassa-card total"
          :class="[tot.currency === 'USD' ? 'total-usd' : 'total-uzs', { negative: tot.amount < 0 }]"
        >
          <span class="flex items-start justify-between gap-2">
            <span class="kassa-icon"><component :is="tot.currency === 'USD' ? DollarSign : Coins" class="h-5 w-5" /></span>
            <span class="kassa-count">{{ t('managerCash.cashCount', { n: tot.count }) }}</span>
          </span>
          <span class="mt-3 block truncate text-sm text-gray-500 dark:text-gray-400">
            {{ tot.currency === 'USD' ? t('managerCash.totalUsd') : t('managerCash.totalUzs') }}
          </span>
          <span class="kassa-amount">{{ moneyIn(tot.amount, tot.currency, t('common.currency')) }}</span>
        </div>
      </div>
    </section>

    <div class="mb-4 flex flex-wrap items-end justify-between gap-3">
      <div class="tabs-bar">
        <button
          v-for="item in historyTabs"
          :key="item.key"
          type="button"
          class="tab-pill"
          :class="{ active: historyTab === item.key }"
          @click="historyTab = item.key"
        >
          {{ item.label }}
        </button>
      </div>
      <div class="flex flex-wrap items-end gap-3">
        <label class="lbl">
          {{ t('common.from') }}
          <DateField v-model="fromDate" class="field" />
        </label>
        <label class="lbl">
          {{ t('common.to') }}
          <DateField v-model="toDate" class="field" />
        </label>
        <DateRangePresets v-model:start="fromDate" v-model:end="toDate" />
      </div>
    </div>

    <div v-show="historyTab === 'balances'" class="card mb-5">
      <div class="head">
        <div>
          <h3 class="title">{{ t('managerCash.periodBalances') }}</h3>
          <p class="sub">{{ t('managerCash.periodBalancesHint') }}</p>
        </div>
      </div>
      <div v-if="balancesError" class="err mx-5 mt-4">{{ balancesError }}</div>
      <div v-else-if="balancesLoading && periodBalances.length === 0" class="empty">{{ t('common.loading') }}</div>
      <div v-else-if="periodBalances.length === 0" class="empty">{{ t('managerCash.emptyBalances') }}</div>
      <div v-else class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">{{ t('managerCash.cashbox') }}</th>
              <th class="th text-end">{{ t('managerCash.cashIn') }}</th>
              <th class="th text-end">{{ t('managerCash.cashOut') }}</th>
              <th class="th text-end">{{ t('managerCash.cashExpenses') }}</th>
              <th class="th text-end">{{ t('managerCash.cashHanded') }}</th>
              <th class="th text-end">{{ t('managerCash.cashClosing') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="c in periodBalances"
              :key="`${c.paymentTypeId}-${c.currency}`"
              class="border-b border-gray-100 dark:border-gray-800"
            >
              <td class="td">
                {{ c.paymentTypeName }}
                <span class="cur-badge" :class="c.currency === 'USD' ? 'usd' : 'uzs'">{{ c.currency }}</span>
              </td>
              <td class="td text-end text-success-600 dark:text-success-400">+{{ cashMoney(c.incoming, c.currency) }}</td>
              <td class="td text-end text-error-600 dark:text-error-400">−{{ cashMoney(c.outgoing, c.currency) }}</td>
              <td class="td text-end text-error-600 dark:text-error-400">−{{ cashMoney(c.expenses, c.currency) }}</td>
              <td class="td text-end text-orange-600 dark:text-orange-400">−{{ cashMoney(c.handedOver, c.currency) }}</td>
              <td class="td text-end font-semibold text-gray-800 dark:text-white/90">{{ cashMoney(c.closing, c.currency) }}</td>
            </tr>
          </tbody>
          <tfoot>
            <tr v-for="tot in balanceTotals" :key="tot.currency" class="border-t border-gray-200 dark:border-gray-700">
              <td class="td font-semibold">{{ t('managerCash.cashTotal', { currency: tot.currency }) }}</td>
              <td class="td text-end">+{{ cashMoney(tot.incoming, tot.currency) }}</td>
              <td class="td text-end">−{{ cashMoney(tot.outgoing, tot.currency) }}</td>
              <td class="td text-end">−{{ cashMoney(tot.expenses, tot.currency) }}</td>
              <td class="td text-end">−{{ cashMoney(tot.handedOver, tot.currency) }}</td>
              <td class="td text-end font-semibold">{{ cashMoney(tot.closing, tot.currency) }}</td>
            </tr>
          </tfoot>
        </table>
      </div>
    </div>

    <div v-show="historyTab === 'handovers'" class="card mb-5">
      <div class="head">
        <div>
          <h3 class="title">{{ t('managerCash.historyTitle') }}</h3>
          <p class="sub">{{ t('managerCash.historySubtitle') }}</p>
        </div>
      </div>

      <div v-if="historyError" class="err mx-5 mt-4">{{ historyError }}</div>
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">#</th>
              <th class="th">{{ t('common.date') }}</th>
              <th class="th">{{ t('managerCash.cashier') }}</th>
              <th class="th">{{ t('cashHandover.cashbox') }}</th>
              <th class="th text-end">{{ t('common.amount') }}</th>
              <th class="th">{{ t('managerCash.reviewer') }}</th>
              <th class="th">{{ t('managerCash.acceptedAt') }}</th>
              <th class="th">{{ t('common.comment') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="historyLoading"><td colspan="8" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="history.length === 0"><td colspan="8" class="empty">{{ t('managerCash.emptyHistory') }}</td></tr>
            <tr v-for="h in history" :key="h.id" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td text-gray-400">{{ h.id }}</td>
              <td class="td">{{ formatDate(h.handoverDate) }}</td>
              <td class="td font-medium text-gray-800 dark:text-white/90">{{ h.cashierName || h.cashierId }}</td>
              <td class="td">
                {{ h.paymentTypeName || '—' }}
                <span class="cur-badge" :class="h.currency === 'USD' ? 'usd' : 'uzs'">{{ h.currency }}</span>
              </td>
              <td class="td text-end font-semibold text-emerald-600 dark:text-emerald-400">
                {{ moneyIn(h.amount, h.currency, t('common.currency')) }}
              </td>
              <td class="td">{{ h.reviewerName || '—' }}</td>
              <td class="td">{{ formatDate(h.reviewedAt) }}</td>
              <td class="td">{{ h.reviewComment || h.comment || '—' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-show="historyTab === 'conversions'" class="card mb-5">
      <div class="head">
        <div>
          <h3 class="title">{{ t('managerCash.conversionHistory') }}</h3>
          <p class="sub">{{ t('managerCash.conversionHistoryHint') }}</p>
        </div>
      </div>
      <div v-if="conversionError" class="err mx-5 mt-4">{{ conversionError }}</div>
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">#</th>
              <th class="th">{{ t('common.date') }}</th>
              <th class="th">{{ t('managerCash.conversionBy') }}</th>
              <th class="th">{{ t('managerCash.conversionFrom') }}</th>
              <th class="th">{{ t('managerCash.conversionTo') }}</th>
              <th class="th text-end">{{ t('fxDifference.paymentRate') }}</th>
              <th class="th">{{ t('managerCash.conversionReason') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="conversionLoading"><td colspan="7" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="conversions.length === 0">
              <td colspan="7" class="empty">
                <p class="font-medium text-gray-600 dark:text-gray-300">{{ t('managerCash.conversionEmpty') }}</p>
                <p class="mt-1 text-xs text-gray-400">{{ t('managerCash.conversionEmptyHint') }}</p>
              </td>
            </tr>
            <tr v-for="row in conversions" :key="row.id" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td text-gray-400">{{ row.id }}</td>
              <td class="td">{{ formatDate(row.conversionDate) }}</td>
              <td class="td">{{ row.createdByName || '—' }}</td>
              <td class="td">
                {{ row.fromPaymentTypeName }}
                <div class="text-xs text-error-600 dark:text-error-400">−{{ moneyIn(row.fromAmount, row.fromCurrency, t('common.currency')) }}</div>
              </td>
              <td class="td">
                {{ row.toPaymentTypeName }}
                <div class="text-xs text-success-600 dark:text-success-400">+{{ moneyIn(row.toAmount, row.toCurrency, t('common.currency')) }}</div>
              </td>
              <td class="td text-end">
                <template v-if="row.fromCurrency !== row.toCurrency && row.exchangeRate">
                  {{ formatRate(row.exchangeRate) }}
                </template>
                <span v-else class="text-gray-400">—</span>
              </td>
              <td class="td">{{ row.reason || '—' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-show="historyTab === 'releases'" class="card mb-5">
      <div class="head">
        <div>
          <h3 class="title">{{ t('managerCash.investorReleaseHistory') }}</h3>
          <p class="sub">{{ t('managerCash.investorReleaseHistoryHint') }}</p>
        </div>
      </div>
      <div v-if="releaseError" class="err mx-5 mt-4">{{ releaseError }}</div>
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th">#</th>
              <th class="th">{{ t('common.date') }}</th>
              <th class="th">{{ t('managerCash.conversionBy') }}</th>
              <th class="th">{{ t('managerCash.investorName') }}</th>
              <th class="th">{{ t('managerCash.cashbox') }}</th>
              <th class="th">{{ t('expenses.cashSource') }}</th>
              <th class="th text-end">{{ t('common.amount') }}</th>
              <th class="th">{{ t('common.comment') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="releaseLoading"><td colspan="8" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="releases.length === 0"><td colspan="8" class="empty">{{ t('managerCash.investorReleaseEmpty') }}</td></tr>
            <tr v-for="row in releases" :key="row.id" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td text-gray-400">{{ row.id }}</td>
              <td class="td">{{ formatDate(row.releaseDate) }}</td>
              <td class="td">{{ row.createdByName || '—' }}</td>
              <td class="td font-medium text-gray-800 dark:text-white/90">{{ row.investorName || '—' }}</td>
              <td class="td">
                {{ row.paymentTypeName || '—' }}
                <span class="cur-badge" :class="row.currency === 'USD' ? 'usd' : 'uzs'">{{ row.currency }}</span>
              </td>
              <td class="td">
                {{ row.targetCashSource === 'VAULT' ? t('managerCash.vault') : t('managerCash.operational') }}
              </td>
              <td class="td text-end font-semibold text-emerald-600 dark:text-emerald-400">
                +{{ moneyIn(row.amount, row.currency || 'UZS', t('common.currency')) }}
              </td>
              <td class="td">{{ row.note || '—' }}</td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-if="conversionModal" class="overlay">
      <div class="modal" role="dialog" aria-modal="true">
        <div class="mb-5 flex items-start justify-between gap-3">
          <div class="flex items-start gap-3">
            <span class="modal-badge"><ArrowLeftRight class="h-5 w-5" /></span>
            <div>
              <h3 class="title">{{ t('managerCash.conversion') }}</h3>
              <p class="sub">{{ t('managerCash.conversionHint') }}</p>
            </div>
          </div>
          <button type="button" class="close-btn" :aria-label="t('common.close')" @click="conversionModal = false">
            <X class="h-5 w-5" />
          </button>
        </div>
        <div v-if="conversionFormError" class="err mb-3">{{ conversionFormError }}</div>
        <form class="space-y-4" @submit.prevent="onConversionSubmit">
          <div v-if="auth.isElevated">
            <span class="lbl-form">{{ t('expenses.cashSource') }} <span class="req">*</span></span>
            <div class="cur-switch" role="radiogroup">
              <button
                type="button"
                class="cur-switch-btn"
                :class="{ active: conversionForm.cashSource === 'OPERATIONAL' }"
                @click="conversionForm.cashSource = 'OPERATIONAL'"
              >
                {{ t('managerCash.operational') }}
              </button>
              <button
                type="button"
                class="cur-switch-btn"
                :class="{ active: conversionForm.cashSource === 'VAULT' }"
                @click="conversionForm.cashSource = 'VAULT'"
              >
                {{ t('managerCash.vault') }}
              </button>
            </div>
          </div>
          <div>
            <span class="lbl-form">{{ t('managerCash.conversionFrom') }} <span class="req">*</span></span>
            <select v-model.number="conversionForm.fromPaymentTypeId" class="field field-form" required>
              <option :value="0" disabled>{{ t('managerCash.selectCashbox') }}</option>
              <option v-for="c in cash" :key="`from-${c.paymentTypeId}`" :value="c.paymentTypeId">
                {{ c.paymentTypeName }} ({{ moneyIn(sourceAmount(c), c.currency, t('common.currency')) }})
              </option>
            </select>
          </div>
          <div>
            <span class="lbl-form">{{ t('managerCash.conversionTo') }} <span class="req">*</span></span>
            <select v-model.number="conversionForm.toPaymentTypeId" class="field field-form" required>
              <option :value="0" disabled>{{ t('managerCash.selectCashbox') }}</option>
              <option
                v-for="c in cash.filter((x) => x.paymentTypeId !== conversionForm.fromPaymentTypeId)"
                :key="`to-${c.paymentTypeId}`"
                :value="c.paymentTypeId"
              >
                {{ c.paymentTypeName }} ({{ c.currency }})
              </option>
            </select>
          </div>
          <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label class="lbl-form">{{ t('common.amount') }} <span class="req">*</span></label>
              <div class="relative">
                <input
                  v-model="conversionAmountText"
                  type="text"
                  inputmode="decimal"
                  required
                  class="field field-form field-with-suffix"
                  @input="onConversionAmountInput"
                />
                <span class="field-suffix">{{ fromCash?.currency === 'USD' ? '$' : t('common.currency') }}</span>
              </div>
            </div>
            <div>
              <label class="lbl-form">{{ t('common.date') }} <span class="req">*</span></label>
              <DateField v-model="conversionForm.conversionDate" required class="field field-form" />
            </div>
          </div>
          <div v-if="needsConversionRate">
            <label class="lbl-form">{{ t('fxDifference.paymentRate') }} <span class="req">*</span></label>
            <input
              v-model.number="conversionForm.exchangeRate"
              type="number"
              min="0.0001"
              step="0.01"
              required
              class="field field-form"
              :placeholder="t('managerCash.ratePlaceholder')"
            />
            <p v-if="computedToAmount != null" class="mt-1 text-xs text-gray-500">
              {{ t('managerCash.conversionReceive') }}:
              {{ moneyIn(computedToAmount, toCash?.currency || 'UZS', t('common.currency')) }}
            </p>
          </div>
          <div>
            <label class="lbl-form">{{ t('managerCash.conversionReason') }} <span class="req">*</span></label>
            <input v-model="conversionForm.reason" required maxlength="500" class="field field-form" />
          </div>
          <div class="flex justify-end gap-2 pt-1">
            <button type="button" class="ghost" @click="conversionModal = false">{{ t('common.cancel') }}</button>
            <button type="submit" class="btn btn-with-icon" :disabled="conversionSaving || !canSubmitConversion">
              <Check class="h-4 w-4" />
              {{ conversionSaving ? t('common.saving') : t('common.save') }}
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
import { useI18n } from 'vue-i18n'
import { ArrowLeftRight, Check, Coins, DollarSign, GripVertical, Landmark, RefreshCw, X } from 'lucide-vue-next'
import draggable from 'vuedraggable'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import DateRangePresets from '@/components/crm/DateRangePresets.vue'
import { fetchCashAvailable, type CashAvailable, type CashSource } from '@/api/expenses'
import { fetchCashHandovers, type CashHandover } from '@/api/cashHandovers'
import { fetchCashBalances, type CashBalance } from '@/api/dashboard'
import {
  createCashConversion,
  fetchCashConversions,
  type CashConversion,
} from '@/api/cashConversions'
import {
  fetchInvestorCashReleases,
  type InvestorCashRelease,
} from '@/api/investorCashReleases'
import { formatApiError } from '@/api/http'
import { formatAmountInput, formatDate } from '@/utils/format'
import { CURRENCIES, formatRate, moneyIn, type CurrencyCode } from '@/utils/currency'
import { paymentTypeIcon } from '@/utils/paymentTypeIcons'
import { useAuthStore } from '@/stores/auth'

const CARD_ORDER_KEY = 'win-crm:kassa-card-order'

const { t } = useI18n()
const auth = useAuthStore()

const POOLS = ['OPERATIONAL', 'VAULT', 'INVESTOR', 'ALL'] as const
type CashPool = (typeof POOLS)[number]
const cashPool = ref<CashPool>('VAULT')

const canConvertCash = computed(
  () => auth.hasRole('SUPER_ADMIN') || auth.hasRole('DIRECTOR'),
)

type HistoryTab = 'balances' | 'handovers' | 'conversions' | 'releases'
const historyTab = ref<HistoryTab>('balances')
const historyTabs = computed(() => {
  const items: { key: HistoryTab; label: string }[] = [
    { key: 'balances', label: t('managerCash.tabBalances') },
    { key: 'handovers', label: t('managerCash.tabHandovers') },
  ]
  if (canConvertCash.value) {
    items.push(
      { key: 'conversions', label: t('managerCash.tabConversions') },
      { key: 'releases', label: t('managerCash.tabReleases') },
    )
  }
  return items
})

function poolLabelKey(mode: CashPool) {
  if (mode === 'OPERATIONAL') return 'operational'
  if (mode === 'VAULT') return 'vault'
  if (mode === 'INVESTOR') return 'investor'
  return 'all'
}

const cash = ref<CashAvailable[]>([])
const cashLoading = ref(false)
const cashError = ref<string | null>(null)

const periodBalances = ref<CashBalance[]>([])
const balancesLoading = ref(false)
const balancesError = ref<string | null>(null)

const history = ref<CashHandover[]>([])
const historyLoading = ref(false)
const historyError = ref<string | null>(null)

const conversions = ref<CashConversion[]>([])
const conversionLoading = ref(false)
const conversionError = ref<string | null>(null)
const releases = ref<InvestorCashRelease[]>([])
const releaseLoading = ref(false)
const releaseError = ref<string | null>(null)
const conversionModal = ref(false)
const conversionSaving = ref(false)
const conversionFormError = ref<string | null>(null)
const conversionAmountText = ref('')
const conversionForm = reactive({
  fromPaymentTypeId: 0,
  toPaymentTypeId: 0,
  fromAmount: null as number | null,
  exchangeRate: null as number | null,
  reason: '',
  conversionDate: '',
  cashSource: 'OPERATIONAL' as CashSource,
})

const cardOrder = ref<number[]>(loadCardOrder())
const orderedCash = ref<CashAvailable[]>([])

function monthStart() {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-01`
}
function today() {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

const fromDate = ref(monthStart())
const toDate = ref(today())

function opsOf(c: CashAvailable) {
  return Number(c.operationalAvailable ?? c.available ?? 0)
}
function vaultOf(c: CashAvailable) {
  return Number(c.vaultAvailable ?? 0)
}
function investorOf(c: CashAvailable) {
  return Number(c.investorAvailable ?? 0)
}
function poolAmount(c: CashAvailable) {
  if (cashPool.value === 'OPERATIONAL') return opsOf(c)
  if (cashPool.value === 'VAULT') return vaultOf(c)
  if (cashPool.value === 'INVESTOR') return investorOf(c)
  return opsOf(c) + vaultOf(c) + investorOf(c)
}
function sourceAmount(c: CashAvailable) {
  if (conversionForm.cashSource === 'VAULT') return vaultOf(c)
  if (conversionForm.cashSource === 'INVESTOR') return investorOf(c)
  return opsOf(c)
}

const poolHint = computed(() => {
  if (cashPool.value === 'OPERATIONAL') return t('managerCash.operationalHint')
  if (cashPool.value === 'VAULT') return t('managerCash.vaultHint')
  if (cashPool.value === 'INVESTOR') return t('managerCash.investorHint')
  return t('managerCash.allHint')
})

const currencyTotals = computed(() =>
  CURRENCIES.map((currency) => {
    const list = cash.value.filter((c) => c.currency === currency)
    const visible = list.filter((c) => Math.abs(poolAmount(c)) > 1e-9)
    return {
      currency,
      count: visible.length,
      amount: list.reduce((s, c) => s + poolAmount(c), 0),
    }
  }).filter((tot) => tot.count > 0 || Math.abs(tot.amount) > 1e-9),
)

const fromCash = computed(() => cash.value.find((c) => c.paymentTypeId === conversionForm.fromPaymentTypeId))
const toCash = computed(() => cash.value.find((c) => c.paymentTypeId === conversionForm.toPaymentTypeId))
const needsConversionRate = computed(
  () => !!fromCash.value && !!toCash.value && fromCash.value.currency !== toCash.value.currency,
)
const computedToAmount = computed(() => {
  const amount = Number(conversionForm.fromAmount || 0)
  const rate = Number(conversionForm.exchangeRate || 0)
  if (!needsConversionRate.value) return amount > 0 ? amount : null
  if (amount <= 0 || rate <= 0 || !fromCash.value || !toCash.value) return null
  if (fromCash.value.currency === 'UZS' && toCash.value.currency === 'USD') {
    return Math.round((amount / rate) * 100) / 100
  }
  if (fromCash.value.currency === 'USD' && toCash.value.currency === 'UZS') {
    return Math.round(amount * rate * 100) / 100
  }
  return null
})
const canSubmitConversion = computed(
  () =>
    conversionForm.fromPaymentTypeId > 0 &&
    conversionForm.toPaymentTypeId > 0 &&
    conversionForm.fromPaymentTypeId !== conversionForm.toPaymentTypeId &&
    Number(conversionForm.fromAmount || 0) > 0 &&
    !!conversionForm.conversionDate &&
    !!conversionForm.reason.trim() &&
    (!needsConversionRate.value || Number(conversionForm.exchangeRate || 0) > 0),
)

function loadCardOrder(): number[] {
  try {
    const raw = localStorage.getItem(CARD_ORDER_KEY)
    if (!raw) return []
    const parsed = JSON.parse(raw)
    return Array.isArray(parsed) ? parsed.map(Number).filter((n) => Number.isFinite(n)) : []
  } catch {
    return []
  }
}

function persistCardOrder() {
  cardOrder.value = orderedCash.value.map((c) => c.paymentTypeId)
  localStorage.setItem(CARD_ORDER_KEY, JSON.stringify(cardOrder.value))
}

function resetCardOrder() {
  cardOrder.value = []
  localStorage.removeItem(CARD_ORDER_KEY)
  syncOrderedCash()
}

function syncOrderedCash() {
  const visible = cash.value.filter((c) => Math.abs(poolAmount(c)) > 1e-9)
  if (cardOrder.value.length === 0) {
    orderedCash.value = visible.slice().sort((a, b) => poolAmount(b) - poolAmount(a))
    return
  }
  const rank = new Map(cardOrder.value.map((id, i) => [id, i]))
  orderedCash.value = visible.slice().sort((a, b) => {
    const ra = rank.has(a.paymentTypeId) ? rank.get(a.paymentTypeId)! : 9999
    const rb = rank.has(b.paymentTypeId) ? rank.get(b.paymentTypeId)! : 9999
    if (ra !== rb) return ra - rb
    return poolAmount(b) - poolAmount(a)
  })
}

function cashKind(c: CashAvailable) {
  if (c.paymentTypeIcon) return c.paymentTypeIcon.toLowerCase()
  const name = c.paymentTypeName.toLowerCase()
  if (/naqd|нал|cash/.test(name)) return 'cash'
  if (/bank|банк|perech|transfer|o.tkazma/.test(name)) return 'bank'
  return 'card'
}

function cashIcon(c: CashAvailable) {
  return paymentTypeIcon(cashKind(c).toUpperCase())
}

function cashMoney(v: number | null | undefined, currency: CurrencyCode) {
  return moneyIn(Number(v || 0), currency, t('common.currency'))
}

const balanceTotals = computed(() => {
  const map = new Map<
    CurrencyCode,
    {
      currency: CurrencyCode
      incoming: number
      outgoing: number
      expenses: number
      handedOver: number
      closing: number
    }
  >()
  for (const c of periodBalances.value) {
    const currency = (c.currency || 'UZS') as CurrencyCode
    const cur = map.get(currency) || {
      currency,
      incoming: 0,
      outgoing: 0,
      expenses: 0,
      handedOver: 0,
      closing: 0,
    }
    cur.incoming += Number(c.incoming || 0)
    cur.outgoing += Number(c.outgoing || 0)
    cur.expenses += Number(c.expenses || 0)
    cur.handedOver += Number(c.handedOver || 0)
    cur.closing += Number(c.closing || 0)
    map.set(currency, cur)
  }
  return [...map.values()]
})

function onConversionAmountInput(e: Event) {
  const el = e.target as HTMLInputElement
  const { text, value } = formatAmountInput(el.value)
  conversionAmountText.value = text
  el.value = text
  conversionForm.fromAmount = value > 0 ? value : null
}

function openConversionModal() {
  conversionFormError.value = null
  conversionForm.fromPaymentTypeId = cash.value[0]?.paymentTypeId || 0
  conversionForm.toPaymentTypeId =
    cash.value.find((c) => c.paymentTypeId !== conversionForm.fromPaymentTypeId)?.paymentTypeId || 0
  conversionForm.fromAmount = null
  conversionForm.exchangeRate = null
  conversionForm.reason = ''
  conversionForm.conversionDate = today()
  conversionForm.cashSource = cashPool.value === 'VAULT' ? 'VAULT' : 'OPERATIONAL'
  conversionAmountText.value = ''
  conversionModal.value = true
}

async function onConversionSubmit() {
  if (!canSubmitConversion.value) return
  conversionSaving.value = true
  conversionFormError.value = null
  try {
    await createCashConversion({
      fromPaymentTypeId: conversionForm.fromPaymentTypeId,
      toPaymentTypeId: conversionForm.toPaymentTypeId,
      fromAmount: Number(conversionForm.fromAmount),
      toAmount: computedToAmount.value ?? undefined,
      exchangeRate: needsConversionRate.value ? Number(conversionForm.exchangeRate) : undefined,
      reason: conversionForm.reason.trim(),
      conversionDate: conversionForm.conversionDate,
      cashSource: conversionForm.cashSource,
    })
    conversionModal.value = false
    await Promise.all([loadCash(), loadConversions()])
  } catch (e) {
    conversionFormError.value = formatApiError(e)
  } finally {
    conversionSaving.value = false
  }
}

async function loadCash() {
  cashLoading.value = true
  cashError.value = null
  try {
    const res = await fetchCashAvailable()
    cash.value = (res.data || []).map((c) => ({
      ...c,
      available: Number(c.available || 0),
      operationalAvailable: Number(c.operationalAvailable ?? c.available ?? 0),
      vaultAvailable: Number(c.vaultAvailable ?? 0),
      investorAvailable: Number(c.investorAvailable ?? 0),
    }))
    syncOrderedCash()
  } catch (e) {
    cashError.value = formatApiError(e)
    cash.value = []
    orderedCash.value = []
  } finally {
    cashLoading.value = false
  }
}

async function loadConversions() {
  if (!canConvertCash.value) {
    conversions.value = []
    return
  }
  if (!fromDate.value || !toDate.value || fromDate.value > toDate.value) return
  conversionLoading.value = true
  conversionError.value = null
  try {
    const res = await fetchCashConversions({
      startDate: fromDate.value,
      endDate: toDate.value,
    })
    conversions.value = (res.data || []).slice().sort((a, b) => {
      const ta = a.conversionDate || a.createdAt || ''
      const tb = b.conversionDate || b.createdAt || ''
      return tb.localeCompare(ta) || b.id - a.id
    })
  } catch (e) {
    conversionError.value = formatApiError(e)
    conversions.value = []
  } finally {
    conversionLoading.value = false
  }
}

async function loadReleases() {
  if (!canConvertCash.value) {
    releases.value = []
    return
  }
  if (!fromDate.value || !toDate.value || fromDate.value > toDate.value) return
  releaseLoading.value = true
  releaseError.value = null
  try {
    const res = await fetchInvestorCashReleases({
      startDate: fromDate.value,
      endDate: toDate.value,
    })
    releases.value = (res.data || []).slice().sort((a, b) => {
      const ta = a.releaseDate || a.createdAt || ''
      const tb = b.releaseDate || b.createdAt || ''
      return tb.localeCompare(ta) || b.id - a.id
    })
  } catch (e) {
    releaseError.value = formatApiError(e)
    releases.value = []
  } finally {
    releaseLoading.value = false
  }
}

async function loadBalances() {
  if (!fromDate.value || !toDate.value || fromDate.value > toDate.value) return
  balancesLoading.value = true
  balancesError.value = null
  try {
    const res = await fetchCashBalances(fromDate.value, toDate.value)
    periodBalances.value = res.data || []
  } catch (e) {
    balancesError.value = formatApiError(e)
    periodBalances.value = []
  } finally {
    balancesLoading.value = false
  }
}

async function loadHistory() {
  historyLoading.value = true
  historyError.value = null
  try {
    const res = await fetchCashHandovers({
      fromDate: fromDate.value || undefined,
      toDate: toDate.value || undefined,
      status: 'ACCEPTED',
    })
    history.value = (res.data || []).slice().sort((a, b) => {
      const ta = a.reviewedAt || a.handoverDate || ''
      const tb = b.reviewedAt || b.handoverDate || ''
      return tb.localeCompare(ta) || b.id - a.id
    })
  } catch (e) {
    historyError.value = formatApiError(e)
    history.value = []
  } finally {
    historyLoading.value = false
  }
}

async function onPeriodChange() {
  await Promise.all([loadBalances(), loadHistory(), loadConversions(), loadReleases()])
}

async function reload() {
  await Promise.all([loadCash(), loadBalances(), loadHistory(), loadConversions(), loadReleases()])
}

watch(cashPool, () => syncOrderedCash())

watch([fromDate, toDate], ([from, to]) => {
  if (from && to && from <= to) void onPeriodChange()
})

onMounted(() => {
  void reload()
})
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.tabs-bar {
  display: flex;
  flex-wrap: wrap;
  gap: 0.35rem;
  border-radius: 0.85rem;
  background: #f3f4f6;
  padding: 0.35rem;
}
.tab-pill {
  border-radius: 0.6rem;
  padding: 0.5rem 0.85rem;
  font-size: 0.8125rem;
  color: #6b7280;
  white-space: nowrap;
}
.tab-pill.active {
  background: #fff;
  color: #1f2937;
  font-weight: 600;
  box-shadow: 0 1px 2px rgb(0 0 0 / 0.06);
}
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; padding: 1.25rem 1.25rem 1rem; border-bottom: 1px solid #f3f4f6; }
.title { font-size: 1.125rem; font-weight: 600; color: #1f2937; }
.sub { margin-top: 0.25rem; font-size: 0.875rem; color: #6b7280; }
.filters { padding: 1rem 1.25rem; border-bottom: 1px solid #f3f4f6; }
.lbl { display: flex; flex-direction: column; gap: 0.35rem; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.lbl-form { display: block; margin-bottom: 0.375rem; font-size: 0.875rem; font-weight: 500; color: #374151; }
.field { height: 2.5rem; border-radius: 0.5rem; border: 1px solid #d1d5db; background: transparent; padding: 0 0.75rem; font-size: 0.875rem; }
.field-form { width: 100%; height: 2.75rem; }
.field-with-suffix { padding-inline-end: 3.5rem; }
.field-suffix { position: absolute; top: 50%; inset-inline-end: 0.75rem; transform: translateY(-50%); font-size: 0.8125rem; font-weight: 500; color: #98a2b3; pointer-events: none; }
.th { padding: 0.75rem 1.25rem; text-align: left; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.td { padding: 0.75rem 1.25rem; font-size: 0.875rem; color: #4b5563; }
.empty { padding: 2.5rem 1.25rem; text-align: center; font-size: 0.875rem; color: #6b7280; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem 1rem; font-size: 0.875rem; color: #dc2626; }
.req { color: #ef4444; }
.icon-btn { display: inline-flex; height: 2.5rem; width: 2.5rem; align-items: center; justify-content: center; border-radius: 0.5rem; border: 1px solid #d1d5db; color: #667085; background: transparent; }
.icon-btn:hover:not(:disabled) { background: #f9fafb; color: #344054; }
.icon-btn:disabled { opacity: 0.55; cursor: not-allowed; }
.ghost-btn { height: 2.5rem; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.85rem; font-size: 0.8rem; font-weight: 500; color: #667085; background: transparent; }
.card-drag-handle { display: inline-flex; align-items: center; justify-content: center; color: #98a2b3; cursor: grab; padding: 0.15rem; border-radius: 0.35rem; }
.card-drag-handle:active { cursor: grabbing; }
.card-drag-handle:hover { color: #667085; background: #f2f4f7; }
.btn { display: inline-flex; height: 2.5rem; align-items: center; justify-content: center; border-radius: 0.5rem; background: #465fff; padding: 0 1rem; font-size: 0.875rem; font-weight: 500; color: #fff; }
.btn:disabled { cursor: not-allowed; opacity: 0.6; }
.btn-with-icon { gap: 0.4rem; }
.ghost { height: 2.5rem; display: inline-flex; align-items: center; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 1rem; font-size: 0.875rem; }
.close-btn { display: flex; height: 2.25rem; width: 2.25rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 0.5rem; color: #9ca3af; }
.close-btn:hover { background: #f3f4f6; color: #374151; }

.period-toggle { display: inline-grid; grid-template-columns: repeat(2, minmax(5rem, 1fr)); gap: 0.15rem; height: 2.5rem; border-radius: 0.6rem; background: #f2f4f7; padding: 0.15rem; }
.period-toggle.cols-3 { grid-template-columns: repeat(3, minmax(5rem, 1fr)); }
.period-toggle.cols-4 { grid-template-columns: repeat(4, minmax(4.25rem, 1fr)); }
.period-btn { display: inline-flex; height: 100%; align-items: center; justify-content: center; border-radius: 0.45rem; padding: 0 0.75rem; font-size: 0.8125rem; font-weight: 600; color: #667085; white-space: nowrap; cursor: pointer; }
.period-btn:hover:not(.active) { color: #344054; background: rgb(255 255 255 / 60%); }
.period-btn.active { background: #fff; color: #465fff; box-shadow: 0 1px 3px rgba(16, 24, 40, 0.12); }

.overlay { position: fixed; inset: 0; z-index: 99999; display: flex; align-items: center; justify-content: center; background: rgba(0, 0, 0, 0.4); padding: 1rem; }
.modal { width: 100%; max-width: 34rem; max-height: calc(100vh - 2rem); overflow-y: auto; border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; padding: 1.25rem; }
.modal-badge { display: flex; height: 2.5rem; width: 2.5rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 0.75rem; background: #eff4ff; color: #465fff; }
.cur-switch { display: grid; grid-template-columns: 1fr 1fr; gap: 0.25rem; border-radius: 0.625rem; background: #f2f4f7; padding: 0.25rem; }
.cur-switch-btn { display: inline-flex; height: 2.25rem; align-items: center; justify-content: center; gap: 0.5rem; border-radius: 0.5rem; font-size: 0.875rem; font-weight: 500; color: #667085; transition: background-color 0.15s, color 0.15s; }
.cur-switch-btn.active { background: #fff; color: #465fff; box-shadow: 0 1px 3px rgba(16, 24, 40, 0.1); }
.cash-card { display: flex; width: 100%; align-items: center; gap: 0.625rem; border-radius: 0.625rem; border: 1px solid #e4e7ec; padding: 0.625rem 0.75rem; color: #344054; transition: border-color 0.15s, box-shadow 0.15s; }
.cash-card:hover { border-color: #9cb0ff; }
.cash-card.active { border-color: #465fff; box-shadow: 0 0 0 3px rgb(70 95 255 / 12%); }
.cash-icon { display: flex; height: 2rem; width: 2rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 0.5rem; background: #ecfdf3; color: #039855; }
.cash-balance { display: block; font-size: 0.75rem; color: #039855; }
.hint-box { border-radius: 0.5rem; border: 1px dashed #d0d5dd; padding: 0.75rem; text-align: center; font-size: 0.8125rem; color: #667085; }

.kassa-card { position: relative; display: flex; flex-direction: column; border-radius: 1rem; border: 1px solid #e4e7ec; background: #fff; padding: 1rem; text-align: start; }
.kassa-card.negative .kassa-amount { color: #d92d20; }
.pool-split { margin-top: 0.375rem; font-size: 0.6875rem; color: #667085; }
.kassa-icon { display: flex; height: 2.5rem; width: 2.5rem; align-items: center; justify-content: center; border-radius: 0.75rem; background: #eff4ff; color: #465fff; }
.tone-cash .kassa-icon { background: #ecfdf3; color: #039855; }
.tone-card .kassa-icon { background: #f4f3ff; color: #7a5af8; }
.tone-bank .kassa-icon { background: #eff8ff; color: #1570ef; }
.tone-online .kassa-icon { background: #f0f9ff; color: #0086c9; }
.tone-transfer .kassa-icon { background: #fff6ed; color: #ef6820; }
.tone-wallet .kassa-icon { background: #fffaeb; color: #dc6803; }
.kassa-amount { margin-top: 0.125rem; font-size: 1.25rem; font-weight: 600; line-height: 1.75rem; color: #101828; font-variant-numeric: tabular-nums; }
.kassa-card.total-uzs { background: linear-gradient(135deg, #f6fef9 0%, #fff 70%); border-color: #d1fadf; }
.kassa-card.total-usd { background: linear-gradient(135deg, #f5faff 0%, #fff 70%); border-color: #d1e9ff; }
.total-uzs .kassa-icon { background: #d1fadf; color: #027a48; }
.total-usd .kassa-icon { background: #d1e9ff; color: #175cd3; }
.kassa-count { border-radius: 9999px; background: #f2f4f7; padding: 0.0625rem 0.5rem; font-size: 0.6875rem; font-weight: 500; color: #667085; }
.cur-badge { margin-inline-start: 0.375rem; border-radius: 0.25rem; padding: 0.0625rem 0.375rem; font-size: 0.6875rem; font-weight: 500; }
.cur-badge.uzs { background: #f2f4f7; color: #667085; }
.cur-badge.usd { background: #eff8ff; color: #175cd3; }

.dark .card { border-color: #1f2937; background: rgb(255 255 255 / 3%); }
.dark .tabs-bar { background: #111827; }
.dark .tab-pill.active { background: #1f2937; color: #fff; }
.dark .head, .dark .filters { border-color: #1f2937; }
.dark .title { color: rgba(255, 255, 255, 0.9); }
.dark .sub, .dark .lbl { color: #98a2b3; }
.dark .lbl-form { color: #9ca3af; }
.dark .field { border-color: #344054; color: rgba(255, 255, 255, 0.9); }
.dark .td { color: #d1d5db; }
.dark .icon-btn { border-color: #344054; color: #98a2b3; }
.dark .ghost { border-color: #344054; color: #d0d5dd; }
.dark .period-toggle { background: rgb(255 255 255 / 5%); }
.dark .period-btn { color: #98a2b3; }
.dark .period-btn.active { background: #1d2939; color: #9cb0ff; }
.dark .kassa-card { border-color: #1f2937; background: rgb(255 255 255 / 3%); }
.dark .kassa-amount { color: rgba(255, 255, 255, 0.92); }
.dark .kassa-card.negative .kassa-amount { color: #f97066; }
.dark .pool-split { color: #98a2b3; }
.dark .kassa-card.total-uzs { background: linear-gradient(135deg, rgb(18 183 106 / 10%) 0%, rgb(255 255 255 / 3%) 70%); border-color: rgb(18 183 106 / 25%); }
.dark .kassa-card.total-usd { background: linear-gradient(135deg, rgb(46 144 250 / 10%) 0%, rgb(255 255 255 / 3%) 70%); border-color: rgb(46 144 250 / 25%); }
.dark .kassa-count { background: rgb(255 255 255 / 6%); color: #98a2b3; }
.dark .cur-badge.uzs { background: rgb(255 255 255 / 5%); color: #98a2b3; }
.dark .cur-badge.usd { background: rgb(46 144 250 / 12%); color: #84caff; }
.dark .modal { border-color: #1f2937; background: #101828; }
.dark .modal-badge { background: rgb(70 95 255 / 12%); color: #9cb0ff; }
.dark .close-btn:hover { background: rgb(255 255 255 / 5%); color: rgba(255, 255, 255, 0.8); }
.dark .cur-switch { background: rgb(255 255 255 / 5%); }
.dark .cur-switch-btn { color: #98a2b3; }
.dark .cur-switch-btn.active { background: #1d2939; color: #9cb0ff; }
.dark .cash-card { border-color: #344054; color: #e4e7ec; }
.dark .cash-card.active { border-color: #7592ff; }
.dark .cash-icon { background: rgb(18 183 106 / 12%); color: #32d583; }
.dark .cash-balance { color: #32d583; }
.dark .hint-box { border-color: #344054; color: #98a2b3; }
</style>
