<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('nav.investorIncomes')" />

    <section class="mb-5">
      <div class="mb-3 flex flex-wrap items-center justify-between gap-3">
        <div class="min-w-0">
          <h3 class="flex items-center gap-2 text-base font-semibold text-gray-800 dark:text-white/90">
            <Landmark class="h-4 w-4 text-brand-500" />
            {{ t('managerCash.investorList') }}
          </h3>
          <p class="text-xs text-gray-500 dark:text-gray-400">{{ t('managerCash.investorHint') }}</p>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <DateField v-model="fromDate" class="field" />
          <DateField v-model="toDate" class="field" />
          <button type="button" class="btn btn-with-icon" @click="openInvestorModal">
            <Plus class="h-4 w-4" />
            {{ t('managerCash.investorIncome') }}
          </button>
        </div>
      </div>
      <p v-if="success" class="mb-3 text-xs text-success-600 dark:text-success-400">{{ success }}</p>
    </section>

    <div class="card">
      <div v-if="error" class="err mx-5 mt-4">{{ error }}</div>
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100 dark:border-gray-800">
              <th class="th th-start">#</th>
              <th class="th th-center">{{ t('common.date') }}</th>
              <th class="th th-center">{{ t('managerCash.investorName') }}</th>
              <th class="th th-center">{{ t('managerCash.cashbox') }}</th>
              <th class="th th-center">{{ t('common.amount') }}</th>
              <th class="th th-center">{{ t('managerCash.investorRemaining') }}</th>
              <th class="th th-center">{{ t('managerCash.investorNote') }}</th>
              <th class="th th-end">{{ t('common.actions') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading"><td colspan="8" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="rows.length === 0"><td colspan="8" class="empty">{{ t('managerCash.investorEmpty') }}</td></tr>
            <tr v-for="row in rows" :key="row.id" class="border-b border-gray-100 dark:border-gray-800">
              <td class="td th-start text-gray-400">{{ row.id }}</td>
              <td class="td th-center">{{ formatDate(row.incomeDate) }}</td>
              <td class="td th-center font-medium text-gray-800 dark:text-white/90">{{ row.investorName }}</td>
              <td class="td th-center">
                {{ row.paymentTypeName || '—' }}
                <span v-if="row.currency" class="cur-badge" :class="row.currency === 'USD' ? 'usd' : 'uzs'">{{ row.currency }}</span>
              </td>
              <td class="td th-center font-semibold text-emerald-600 dark:text-emerald-400">
                {{ moneyIn(row.amount, row.currency || 'UZS', t('common.currency')) }}
                <div v-if="Number(row.releasedAmount || 0) > 0" class="text-xs font-normal text-gray-400">
                  {{ t('managerCash.investorReleased') }}:
                  {{ moneyIn(row.releasedAmount || 0, row.currency || 'UZS', t('common.currency')) }}
                </div>
              </td>
              <td class="td th-center font-medium text-gray-800 dark:text-white/90">
                {{ moneyIn(remainingOf(row), row.currency || 'UZS', t('common.currency')) }}
              </td>
              <td class="td th-center">{{ row.note || '—' }}</td>
              <td class="td th-end">
                <div class="inline-flex flex-wrap items-center justify-end gap-2">
                  <button
                    v-if="remainingOf(row) > 1e-9"
                    type="button"
                    class="link-btn"
                    @click="openReleaseModal(row)"
                  >
                    {{ t('managerCash.investorRelease') }}
                  </button>
                  <RowActions :edit="false" @delete="onDelete(row)" />
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <div v-if="modal" class="overlay">
      <div class="modal" role="dialog" aria-modal="true">
        <div class="mb-5 flex items-start justify-between gap-3">
          <div class="flex items-start gap-3">
            <span class="modal-badge"><Landmark class="h-5 w-5" /></span>
            <div>
              <h3 class="title">{{ t('managerCash.investorIncome') }}</h3>
              <p class="sub">{{ t('managerCash.investorHint') }}</p>
            </div>
          </div>
          <button type="button" class="close-btn" :aria-label="t('common.close')" @click="modal = false">
            <X class="h-5 w-5" />
          </button>
        </div>
        <div v-if="formError" class="err mb-3">{{ formError }}</div>
        <form class="space-y-4" @submit.prevent="onSubmit">
          <div>
            <label class="lbl-form">{{ t('managerCash.investorName') }} <span class="req">*</span></label>
            <input v-model="form.investorName" required maxlength="200" class="field field-form" />
          </div>
          <div>
            <span class="lbl-form">{{ t('expenses.currencyLabel') }} <span class="req">*</span></span>
            <div class="cur-switch" role="radiogroup">
              <button
                v-for="c in CURRENCIES"
                :key="c"
                type="button"
                role="radio"
                class="cur-switch-btn"
                :class="{ active: form.currency === c }"
                @click="setCurrency(c)"
              >
                <component :is="c === 'USD' ? DollarSign : Coins" class="h-4 w-4" />
                {{ c === 'USD' ? t('expenses.usd') : t('expenses.uzs') }}
              </button>
            </div>
          </div>
          <div>
            <span class="lbl-form">{{ t('managerCash.cashbox') }} <span class="req">*</span></span>
            <p v-if="cashOptions.length === 0" class="hint-box">{{ t('expenses.noCashbox') }}</p>
            <div v-else class="grid grid-cols-1 gap-2 sm:grid-cols-2">
              <button
                v-for="c in cashOptions"
                :key="c.paymentTypeId"
                type="button"
                class="cash-card"
                :class="{ active: form.paymentTypeId === c.paymentTypeId }"
                @click="form.paymentTypeId = c.paymentTypeId"
              >
                <span class="cash-icon"><component :is="cashIcon(c)" class="h-4 w-4" /></span>
                <span class="min-w-0 text-start">
                  <span class="block truncate text-sm font-medium">{{ c.paymentTypeName }}</span>
                  <span class="cash-balance">
                    {{ moneyIn(Number(c.investorAvailable || 0), c.currency, t('common.currency')) }}
                  </span>
                </span>
                <CheckCircle2
                  v-if="form.paymentTypeId === c.paymentTypeId"
                  class="ms-auto h-4 w-4 shrink-0 text-brand-500"
                />
              </button>
            </div>
          </div>
          <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label class="lbl-form">{{ t('common.amount') }} <span class="req">*</span></label>
              <div class="relative">
                <input
                  v-model="amountText"
                  type="text"
                  inputmode="decimal"
                  required
                  class="field field-form field-with-suffix"
                  @input="onAmountInput"
                />
                <span class="field-suffix">{{ form.currency === 'USD' ? '$' : t('common.currency') }}</span>
              </div>
            </div>
            <div>
              <label class="lbl-form">{{ t('common.date') }} <span class="req">*</span></label>
              <DateField v-model="form.incomeDate" required class="field field-form" />
            </div>
          </div>
          <div>
            <label class="lbl-form">{{ t('managerCash.investorNote') }}</label>
            <input v-model="form.note" maxlength="500" class="field field-form" />
          </div>
          <div class="flex justify-end gap-2 pt-1">
            <button type="button" class="ghost" @click="modal = false">{{ t('common.cancel') }}</button>
            <button type="submit" class="btn btn-with-icon" :disabled="saving || !canSubmit">
              <Check class="h-4 w-4" />
              {{ saving ? t('common.saving') : t('common.save') }}
            </button>
          </div>
        </form>
      </div>
    </div>

    <div v-if="releaseModal" class="overlay">
      <div class="modal" role="dialog" aria-modal="true">
        <div class="mb-5 flex items-start justify-between gap-3">
          <div class="flex items-start gap-3">
            <span class="modal-badge"><ArrowLeftRight class="h-5 w-5" /></span>
            <div>
              <h3 class="title">{{ t('managerCash.investorRelease') }}</h3>
              <p class="sub">{{ t('managerCash.investorReleaseHint') }}</p>
            </div>
          </div>
          <button type="button" class="close-btn" :aria-label="t('common.close')" @click="releaseModal = false">
            <X class="h-5 w-5" />
          </button>
        </div>
        <div v-if="releaseFormError" class="err mb-3">{{ releaseFormError }}</div>
        <p v-if="releaseRow" class="mb-3 text-sm text-gray-600 dark:text-gray-300">
          <span class="font-medium">{{ releaseRow.investorName }}</span>
          · {{ releaseRow.paymentTypeName }}
          · {{ t('managerCash.investorRemaining') }}:
          {{ moneyIn(remainingOf(releaseRow), releaseRow.currency || 'UZS', t('common.currency')) }}
        </p>
        <form class="space-y-4" @submit.prevent="onReleaseSubmit">
          <div>
            <span class="lbl-form">{{ t('expenses.cashSource') }} <span class="req">*</span></span>
            <div class="cur-switch" role="radiogroup">
              <button
                type="button"
                class="cur-switch-btn"
                :class="{ active: releaseForm.targetCashSource === 'OPERATIONAL' }"
                @click="releaseForm.targetCashSource = 'OPERATIONAL'"
              >
                {{ t('managerCash.operational') }}
              </button>
              <button
                type="button"
                class="cur-switch-btn"
                :class="{ active: releaseForm.targetCashSource === 'VAULT' }"
                @click="releaseForm.targetCashSource = 'VAULT'"
              >
                {{ t('managerCash.vault') }}
              </button>
            </div>
          </div>
          <div class="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <label class="lbl-form">{{ t('managerCash.investorReleaseAmount') }} <span class="req">*</span></label>
              <div class="relative">
                <input
                  v-model="releaseAmountText"
                  type="text"
                  inputmode="decimal"
                  required
                  class="field field-form field-with-suffix"
                  @input="onReleaseAmountInput"
                />
                <span class="field-suffix">{{ releaseRow?.currency === 'USD' ? '$' : t('common.currency') }}</span>
              </div>
            </div>
            <div>
              <label class="lbl-form">{{ t('common.date') }} <span class="req">*</span></label>
              <DateField v-model="releaseForm.releaseDate" required class="field field-form" />
            </div>
          </div>
          <div>
            <label class="lbl-form">{{ t('common.comment') }}</label>
            <input v-model="releaseForm.note" maxlength="500" class="field field-form" />
          </div>
          <div class="flex justify-end gap-2 pt-1">
            <button type="button" class="ghost" @click="releaseModal = false">{{ t('common.cancel') }}</button>
            <button type="submit" class="btn btn-with-icon" :disabled="releaseSaving || !canSubmitRelease">
              <Check class="h-4 w-4" />
              {{ releaseSaving ? t('common.saving') : t('common.save') }}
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
import { ArrowLeftRight, Check, CheckCircle2, Coins, DollarSign, Landmark, Plus, X } from 'lucide-vue-next'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import RowActions from '@/components/crm/RowActions.vue'
import { fetchCashAvailable, type CashAvailable, type CashSource } from '@/api/expenses'
import {
  createInvestorIncome,
  deleteInvestorIncome,
  fetchInvestorIncomes,
  type InvestorIncome,
} from '@/api/investorIncomes'
import { createInvestorCashRelease } from '@/api/investorCashReleases'
import { formatApiError } from '@/api/http'
import { formatAmountInput, formatDate } from '@/utils/format'
import { CURRENCIES, moneyIn, type CurrencyCode } from '@/utils/currency'
import { paymentTypeIcon } from '@/utils/paymentTypeIcons'

const { t } = useI18n()

const rows = ref<InvestorIncome[]>([])
const cash = ref<CashAvailable[]>([])
const loading = ref(false)
const saving = ref(false)
const error = ref<string | null>(null)
const formError = ref<string | null>(null)
const success = ref<string | null>(null)
const modal = ref(false)
const amountText = ref('')
const releaseModal = ref(false)
const releaseSaving = ref(false)
const releaseFormError = ref<string | null>(null)
const releaseAmountText = ref('')
const releaseRow = ref<InvestorIncome | null>(null)
const releaseForm = reactive({
  amount: null as number | null,
  targetCashSource: 'VAULT' as Extract<CashSource, 'OPERATIONAL' | 'VAULT'>,
  releaseDate: '',
  note: '',
})
let successTimer: ReturnType<typeof setTimeout> | undefined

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
const form = reactive({
  investorName: '',
  incomeDate: '',
  amount: null as number | null,
  currency: 'UZS' as CurrencyCode,
  paymentTypeId: 0,
  note: '',
})

const cashOptions = computed(() => cash.value.filter((c) => c.currency === form.currency))
const canSubmit = computed(
  () =>
    !!form.investorName.trim() &&
    form.paymentTypeId > 0 &&
    Number(form.amount || 0) > 0 &&
    !!form.incomeDate,
)
const canSubmitRelease = computed(
  () =>
    !!releaseRow.value &&
    Number(releaseForm.amount || 0) > 0 &&
    Number(releaseForm.amount || 0) <= remainingOf(releaseRow.value) + 1e-9 &&
    !!releaseForm.releaseDate,
)

function remainingOf(row: InvestorIncome) {
  if (row.remainingAmount != null) return Number(row.remainingAmount)
  return Math.max(0, Number(row.amount || 0) - Number(row.releasedAmount || 0))
}

function cashIcon(c: CashAvailable) {
  const kind = (c.paymentTypeIcon || 'CARD').toUpperCase()
  return paymentTypeIcon(kind)
}

function setCurrency(c: CurrencyCode) {
  form.currency = c
  const options = cash.value.filter((x) => x.currency === c)
  if (!options.some((x) => x.paymentTypeId === form.paymentTypeId)) {
    form.paymentTypeId = options[0]?.paymentTypeId || 0
  }
}

function onAmountInput(e: Event) {
  const el = e.target as HTMLInputElement
  const { text, value } = formatAmountInput(el.value)
  amountText.value = text
  el.value = text
  form.amount = value > 0 ? value : null
}

function openInvestorModal() {
  formError.value = null
  form.investorName = ''
  form.incomeDate = today()
  form.amount = null
  form.currency = 'UZS'
  form.note = ''
  amountText.value = ''
  const options = cash.value.filter((c) => c.currency === 'UZS')
  form.paymentTypeId = options[0]?.paymentTypeId || 0
  modal.value = true
}

function openReleaseModal(row: InvestorIncome) {
  releaseRow.value = row
  releaseFormError.value = null
  releaseForm.targetCashSource = 'VAULT'
  releaseForm.releaseDate = today()
  releaseForm.note = ''
  const rem = remainingOf(row)
  releaseForm.amount = rem > 0 ? rem : null
  releaseAmountText.value = rem > 0 ? String(rem) : ''
  releaseModal.value = true
}

function onReleaseAmountInput(e: Event) {
  const el = e.target as HTMLInputElement
  const { text, value } = formatAmountInput(el.value)
  releaseAmountText.value = text
  el.value = text
  releaseForm.amount = value > 0 ? value : null
}

async function onReleaseSubmit() {
  if (!canSubmitRelease.value || !releaseRow.value) return
  releaseSaving.value = true
  releaseFormError.value = null
  try {
    await createInvestorCashRelease({
      investorIncomeId: releaseRow.value.id,
      amount: Number(releaseForm.amount),
      targetCashSource: releaseForm.targetCashSource,
      releaseDate: releaseForm.releaseDate,
      note: releaseForm.note.trim() || undefined,
    })
    releaseModal.value = false
    success.value = t('managerCash.investorReleaseSaved')
    if (successTimer) clearTimeout(successTimer)
    successTimer = setTimeout(() => {
      success.value = null
    }, 4000)
    await Promise.all([load(), loadCash()])
  } catch (e) {
    releaseFormError.value = formatApiError(e)
  } finally {
    releaseSaving.value = false
  }
}

async function loadCash() {
  try {
    const res = await fetchCashAvailable()
    cash.value = (res.data || []).map((c) => ({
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

async function load() {
  if (!fromDate.value || !toDate.value || fromDate.value > toDate.value) return
  loading.value = true
  error.value = null
  try {
    const res = await fetchInvestorIncomes({
      startDate: fromDate.value,
      endDate: toDate.value,
    })
    rows.value = (res.data || []).slice().sort((a, b) => {
      const ta = a.incomeDate || a.createdAt || ''
      const tb = b.incomeDate || b.createdAt || ''
      return tb.localeCompare(ta) || b.id - a.id
    })
  } catch (e) {
    error.value = formatApiError(e)
    rows.value = []
  } finally {
    loading.value = false
  }
}

async function onSubmit() {
  if (!canSubmit.value) return
  saving.value = true
  formError.value = null
  try {
    await createInvestorIncome({
      investorName: form.investorName.trim(),
      incomeDate: form.incomeDate,
      amount: Number(form.amount),
      paymentTypeId: form.paymentTypeId,
      note: form.note.trim() || undefined,
    })
    modal.value = false
    success.value = t('managerCash.investorSaved')
    if (successTimer) clearTimeout(successTimer)
    successTimer = setTimeout(() => {
      success.value = null
    }, 4000)
    await Promise.all([load(), loadCash()])
  } catch (e) {
    formError.value = formatApiError(e)
  } finally {
    saving.value = false
  }
}

async function onDelete(row: InvestorIncome) {
  if (!confirm(t('common.deleteConfirmNamed', { name: row.investorName }))) return
  try {
    await deleteInvestorIncome(row.id)
    await Promise.all([load(), loadCash()])
  } catch (e) {
    error.value = formatApiError(e)
  }
}

watch([fromDate, toDate], ([from, to]) => {
  if (from && to && from <= to) void load()
})

onMounted(() => {
  void Promise.all([load(), loadCash()])
})
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.title { font-size: 1.125rem; font-weight: 600; color: #1f2937; }
.sub { margin-top: 0.25rem; font-size: 0.875rem; color: #6b7280; }
.lbl-form { display: block; margin-bottom: 0.375rem; font-size: 0.875rem; font-weight: 500; color: #374151; }
.field { height: 2.5rem; border-radius: 0.5rem; border: 1px solid #d1d5db; background: transparent; padding: 0 0.75rem; font-size: 0.875rem; }
.field-form { width: 100%; height: 2.75rem; }
.field-with-suffix { padding-inline-end: 3.5rem; }
.field-suffix { position: absolute; top: 50%; inset-inline-end: 0.75rem; transform: translateY(-50%); font-size: 0.8125rem; font-weight: 500; color: #98a2b3; pointer-events: none; }
.th { padding: 0.75rem 1.25rem; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.td { padding: 0.75rem 1.25rem; font-size: 0.875rem; color: #4b5563; vertical-align: middle; }
.th-start { text-align: start; }
.th-center { text-align: center; }
.th-end { text-align: end; }
.empty { padding: 2.5rem 1.25rem; text-align: center; font-size: 0.875rem; color: #6b7280; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem 1rem; font-size: 0.875rem; color: #dc2626; }
.req { color: #ef4444; }
.btn { display: inline-flex; height: 2.5rem; align-items: center; justify-content: center; border-radius: 0.5rem; background: #465fff; padding: 0 1rem; font-size: 0.875rem; font-weight: 500; color: #fff; }
.btn:disabled { cursor: not-allowed; opacity: 0.6; }
.btn-with-icon { gap: 0.4rem; }
.link-btn { color: #465fff; font-size: 0.8125rem; font-weight: 600; }
.link-btn:hover { text-decoration: underline; }
.ghost { height: 2.5rem; display: inline-flex; align-items: center; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 1rem; font-size: 0.875rem; }
.close-btn { display: flex; height: 2.25rem; width: 2.25rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 0.5rem; color: #9ca3af; }
.overlay { position: fixed; inset: 0; z-index: 99999; display: flex; align-items: center; justify-content: center; background: rgba(0, 0, 0, 0.4); padding: 1rem; }
.modal { width: 100%; max-width: 34rem; max-height: calc(100vh - 2rem); overflow-y: auto; border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; padding: 1.25rem; }
.modal-badge { display: flex; height: 2.5rem; width: 2.5rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 0.75rem; background: #eff4ff; color: #465fff; }
.cur-switch { display: grid; grid-template-columns: 1fr 1fr; gap: 0.25rem; border-radius: 0.625rem; background: #f2f4f7; padding: 0.25rem; }
.cur-switch-btn { display: inline-flex; height: 2.25rem; align-items: center; justify-content: center; gap: 0.5rem; border-radius: 0.5rem; font-size: 0.875rem; font-weight: 500; color: #667085; }
.cur-switch-btn.active { background: #fff; color: #465fff; box-shadow: 0 1px 3px rgba(16, 24, 40, 0.1); }
.cash-card { display: flex; width: 100%; align-items: center; gap: 0.625rem; border-radius: 0.625rem; border: 1px solid #e4e7ec; padding: 0.625rem 0.75rem; color: #344054; }
.cash-card.active { border-color: #465fff; box-shadow: 0 0 0 3px rgb(70 95 255 / 12%); }
.cash-icon { display: flex; height: 2rem; width: 2rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 0.5rem; background: #ecfdf3; color: #039855; }
.cash-balance { display: block; font-size: 0.75rem; color: #039855; }
.hint-box { border-radius: 0.5rem; border: 1px dashed #d0d5dd; padding: 0.75rem; text-align: center; font-size: 0.8125rem; color: #667085; }
.cur-badge { margin-inline-start: 0.375rem; border-radius: 0.25rem; padding: 0.0625rem 0.375rem; font-size: 0.6875rem; font-weight: 500; }
.cur-badge.uzs { background: #f2f4f7; color: #667085; }
.cur-badge.usd { background: #eff8ff; color: #175cd3; }
.dark .card, .dark .modal { border-color: #1f2937; background: rgb(255 255 255 / 3%); }
.dark .title { color: rgba(255, 255, 255, 0.9); }
.dark .td, .dark .lbl-form { color: #d1d5db; }
.dark .field { border-color: #344054; color: rgba(255, 255, 255, 0.9); }
.dark .cur-switch { background: rgb(255 255 255 / 5%); }
.dark .cur-switch-btn.active { background: #1d2939; color: #9cb0ff; }
.dark .cash-card { border-color: #344054; color: #e4e7ec; }
</style>
