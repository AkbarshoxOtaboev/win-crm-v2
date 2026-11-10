<template>
  <div
    v-if="open"
    class="fixed inset-0 z-99999 flex items-center justify-center overflow-y-auto bg-black/40 p-4"
  >
    <div class="my-6 w-full max-w-lg rounded-2xl border border-gray-200 bg-white p-5 shadow-xl dark:border-gray-800 dark:bg-gray-900">
      <h3 class="mb-4 text-lg font-semibold text-gray-800 dark:text-white/90">
        {{ supplier ? t('suppliers.editTitle') : t('suppliers.createTitle') }}
      </h3>

      <div
        v-if="formError"
        class="mb-3 rounded-lg border border-error-200 bg-error-50 px-3 py-2 text-sm text-error-600 dark:border-error-500/30 dark:bg-error-500/10 dark:text-error-400"
      >
        {{ formError }}
      </div>

      <form class="space-y-3" @submit.prevent="onSubmit">
        <div>
          <span class="m-lbl">{{ t('suppliers.kind') }} <span class="req">*</span></span>
          <div class="kind-toggle" role="radiogroup" :aria-label="t('suppliers.kind')">
            <button type="button" class="kind-btn" :class="{ active: form.kind === 'LOCAL' }" @click="setKind('LOCAL')">
              {{ t('suppliers.kindLocal') }}
            </button>
            <button
              type="button"
              class="kind-btn"
              :class="{ active: form.kind === 'INTERNATIONAL' }"
              @click="setKind('INTERNATIONAL')"
            >
              {{ t('suppliers.kindInternational') }}
            </button>
          </div>
          <p v-if="form.kind" class="mt-1 text-xs text-gray-400">
            {{ form.kind === 'LOCAL' ? t('suppliers.kindLocalHint') : t('suppliers.kindInternationalHint') }}
          </p>
        </div>
        <div>
          <label class="m-lbl">{{ t('common.name') }} <span class="req">*</span></label>
          <div class="relative">
            <Building2 class="field-icon" />
            <input v-model="form.name" required class="m-field" :placeholder="t('suppliers.orgNamePlaceholder')" />
          </div>
        </div>
        <div v-if="form.kind" class="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label class="m-lbl">{{ t('common.phone') }} <span class="req">*</span></label>
            <div class="relative">
              <Phone class="field-icon" />
              <input
                :value="form.phone"
                required
                inputmode="tel"
                :placeholder="form.kind === 'INTERNATIONAL' ? t('suppliers.intlPhonePlaceholder') : '+998-(97)-221-88-96'"
                :maxlength="form.kind === 'INTERNATIONAL' ? 20 : 19"
                class="m-field"
                @input="onPhoneInput('phone', $event)"
              />
            </div>
          </div>
          <div>
            <label class="m-lbl">{{ t('suppliers.additionalPhone') }}</label>
            <div class="relative">
              <Phone class="field-icon" />
              <input
                :value="form.additionalPhone"
                inputmode="tel"
                :placeholder="form.kind === 'INTERNATIONAL' ? t('suppliers.intlPhonePlaceholder') : '+998-(97)-221-88-96'"
                :maxlength="form.kind === 'INTERNATIONAL' ? 20 : 19"
                class="m-field"
                @input="onPhoneInput('additionalPhone', $event)"
              />
            </div>
          </div>
        </div>
        <div>
          <label class="m-lbl">{{ t('common.address') }}</label>
          <div class="relative">
            <MapPin class="field-icon" />
            <input v-model="form.address" class="m-field" :placeholder="t('suppliers.addressPlaceholder')" />
          </div>
        </div>
        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label class="m-lbl">{{ t('common.inn') }}</label>
            <div class="relative">
              <Hash class="field-icon" />
              <input
                :value="form.inn"
                inputmode="numeric"
                maxlength="9"
                placeholder="123456789"
                class="m-field"
                @input="onDigitsInput('inn', 9, $event)"
              />
            </div>
            <p class="mt-1 text-xs text-gray-400">{{ t('suppliers.innHint') }}</p>
          </div>
          <div>
            <label class="m-lbl">{{ t('suppliers.bank') }}</label>
            <div class="relative">
              <Landmark class="field-icon" />
              <input v-model="form.bankName" maxlength="150" class="m-field" :placeholder="t('suppliers.bankPlaceholder')" />
            </div>
          </div>
        </div>
        <div class="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label class="m-lbl">{{ t('suppliers.mfo') }}</label>
            <div class="relative">
              <Landmark class="field-icon" />
              <input
                :value="form.mfo"
                inputmode="numeric"
                maxlength="5"
                placeholder="00000"
                class="m-field"
                @input="onDigitsInput('mfo', 5, $event)"
              />
            </div>
            <p class="mt-1 text-xs text-gray-400">{{ t('suppliers.mfoHint') }}</p>
          </div>
          <div>
            <label class="m-lbl">{{ t('suppliers.accountNumber') }}</label>
            <div class="relative">
              <CreditCard class="field-icon" />
              <input v-model="form.accountNumber" maxlength="30" class="m-field" placeholder="20208000..." />
            </div>
          </div>
        </div>
        <div>
          <label class="m-lbl">{{ t('common.note') }}</label>
          <div class="relative">
            <AlignLeft class="field-icon field-icon-top" />
            <textarea
              v-model="form.description"
              rows="2"
              class="m-field m-textarea"
              :placeholder="t('suppliers.descriptionPlaceholder')"
            />
          </div>
        </div>
        <div class="flex justify-end gap-2 pt-2">
          <button type="button" class="ghost" @click="close">{{ t('common.cancel') }}</button>
          <button type="submit" class="btn" :disabled="saving">
            {{ saving ? t('common.saving') : t('common.save') }}
          </button>
        </div>
      </form>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { AlignLeft, Building2, CreditCard, Hash, Landmark, MapPin, Phone } from 'lucide-vue-next'
import { createSupplier, updateSupplier, type Supplier, type SupplierKind } from '@/api/suppliers'
import { formatApiError } from '@/api/http'
import {
  formatIntlPhone,
  formatSupplierPhone,
  formatUzPhone,
  isCompleteIntlPhone,
  isCompleteUzPhone,
  phoneDigits,
  phonesEqual,
} from '@/utils/phone'

const open = defineModel<boolean>('open', { default: false })

const props = defineProps<{
  supplier?: Supplier | null
  peers?: Supplier[]
}>()

const emit = defineEmits<{ saved: [supplier: Supplier] }>()

const { t } = useI18n()
const formError = ref<string | null>(null)
const saving = ref(false)
const form = reactive({
  name: '',
  kind: '' as '' | SupplierKind,
  phone: '',
  additionalPhone: '',
  inn: '',
  address: '',
  bankName: '',
  mfo: '',
  accountNumber: '',
  description: '',
})

function blank() {
  Object.assign(form, {
    name: '',
    kind: '' as '' | SupplierKind,
    phone: '',
    additionalPhone: '',
    inn: '',
    address: '',
    bankName: '',
    mfo: '',
    accountNumber: '',
    description: '',
  })
}

function fill(s: Supplier) {
  Object.assign(form, {
    name: s.name,
    kind: (s.kind || 'LOCAL') as SupplierKind,
    phone: formatSupplierPhone(s.phone || '', s.kind || 'LOCAL'),
    additionalPhone: s.additionalPhone ? formatSupplierPhone(s.additionalPhone, s.kind || 'LOCAL') : '',
    inn: (s.inn || '').replace(/\D/g, '').slice(0, 9),
    address: s.address || '',
    bankName: s.bankName || '',
    mfo: (s.mfo || '').replace(/\D/g, '').slice(0, 5),
    accountNumber: s.accountNumber || '',
    description: s.description || '',
  })
}

watch(open, (shown) => {
  if (!shown) return
  formError.value = null
  if (props.supplier) fill(props.supplier)
  else blank()
})

function blankPhone(kind: SupplierKind) {
  return kind === 'INTERNATIONAL' ? '+' : '+998-'
}

function setKind(kind: SupplierKind) {
  if (form.kind === kind) return
  form.kind = kind
  form.phone = blankPhone(kind)
  form.additionalPhone = ''
}

function onPhoneInput(field: 'phone' | 'additionalPhone', e: Event) {
  const el = e.target as HTMLInputElement
  const format = form.kind === 'INTERNATIONAL' ? formatIntlPhone : formatUzPhone
  form[field] = format(el.value)
  el.value = form[field]
}

function onDigitsInput(field: 'inn' | 'mfo', max: number, e: Event) {
  const el = e.target as HTMLInputElement
  const digits = el.value.replace(/\D/g, '').slice(0, max)
  form[field] = digits
  el.value = digits
}

function close() {
  if (saving.value) return
  open.value = false
}

function payload() {
  const international = form.kind === 'INTERNATIONAL'
  const format = international ? formatIntlPhone : formatUzPhone
  const complete = international ? isCompleteIntlPhone : isCompleteUzPhone
  const additional = form.additionalPhone.trim()
  return {
    name: form.name.trim(),
    kind: form.kind as SupplierKind,
    phone: format(form.phone),
    additionalPhone: additional && complete(additional) ? format(additional) : undefined,
    inn: form.inn.trim() || undefined,
    address: form.address.trim() || undefined,
    bankName: form.bankName.trim() || undefined,
    mfo: form.mfo.trim() || undefined,
    accountNumber: form.accountNumber.trim() || undefined,
    description: form.description.trim() || undefined,
  }
}

async function onSubmit() {
  formError.value = null
  if (!form.kind) {
    formError.value = t('suppliers.kindRequired')
    return
  }
  if (!form.name.trim()) {
    formError.value = t('suppliers.nameRequired')
    return
  }
  const international = form.kind === 'INTERNATIONAL'
  const phoneOk = international ? isCompleteIntlPhone(form.phone) : isCompleteUzPhone(form.phone)
  if (!phoneOk) {
    formError.value = t(international ? 'suppliers.phoneInvalidIntl' : 'suppliers.phoneInvalid')
    return
  }
  const extraOk = !form.additionalPhone.trim()
    || (international ? isCompleteIntlPhone(form.additionalPhone) : isCompleteUzPhone(form.additionalPhone))
  if (!extraOk) {
    formError.value = t(international ? 'suppliers.phoneInvalidIntl' : 'suppliers.additionalPhoneInvalid')
    return
  }
  const inn = form.inn.trim()
  if (inn && inn.length !== 9) {
    formError.value = t('suppliers.innLength')
    return
  }
  const mfo = form.mfo.trim()
  if (mfo && mfo.length !== 5) {
    formError.value = t('suppliers.mfoLength')
    return
  }
  const dup = (props.peers || []).find((s) => {
    if (props.supplier && s.id === props.supplier.id) return false
    if (form.kind === 'INTERNATIONAL') {
      const a = phoneDigits(s.phone)
      const b = phoneDigits(form.phone)
      return a.length >= 8 && a === b
    }
    return phonesEqual(s.phone, form.phone)
  })
  if (dup) {
    formError.value = t('suppliers.phoneTaken', { name: dup.name })
    return
  }
  saving.value = true
  try {
    const res = props.supplier
      ? await updateSupplier(props.supplier.id, payload())
      : await createSupplier(payload())
    const saved = res.data
    if (!saved) throw new Error(t('common.saveError'))
    open.value = false
    emit('saved', saved)
  } catch (e) {
    formError.value = formatApiError(e)
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.m-lbl { display: block; margin-bottom: 0.375rem; font-size: 0.875rem; font-weight: 500; color: #374151; }
.req { color: #ef4444; }
.field-icon {
  position: absolute;
  top: 50%;
  left: 0.75rem;
  z-index: 10;
  height: 1.1rem;
  width: 1.1rem;
  transform: translateY(-50%);
  color: #98a2b3;
  pointer-events: none;
}
.field-icon-top { top: 0.9rem; transform: none; }
.m-field {
  height: 2.75rem;
  width: 100%;
  border-radius: 0.5rem;
  border: 1px solid #d1d5db;
  background: transparent;
  padding: 0 0.75rem 0 2.5rem;
  font-size: 0.875rem;
  color: #1f2937;
  outline: none;
}
.m-field:focus { border-color: #9cb0ff; box-shadow: 0 0 0 4px rgb(70 95 255 / 10%); }
.m-textarea { height: auto; min-height: 4.5rem; padding-top: 0.75rem; padding-bottom: 0.75rem; resize: vertical; }
.btn { height: 2.75rem; border-radius: 0.5rem; background: #465fff; padding: 0 1.25rem; color: #fff; font-size: 0.875rem; font-weight: 500; }
.btn:disabled { opacity: 0.6; }
.ghost { height: 2.75rem; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 1.25rem; font-size: 0.875rem; color: #374151; }
.kind-toggle { display: grid; grid-template-columns: 1fr 1fr; gap: 0.15rem; height: 2.5rem; border-radius: 0.6rem; background: #f2f4f7; padding: 0.15rem; }
.kind-btn { border-radius: 0.45rem; font-size: 0.8125rem; font-weight: 600; color: #667085; cursor: pointer; }
.kind-btn.active { background: #fff; color: #465fff; box-shadow: 0 1px 3px rgba(16, 24, 40, 0.12); }
.dark .m-lbl { color: #9ca3af; }
.dark .m-field { border-color: #344054; color: rgba(255, 255, 255, 0.9); }
.dark .m-field::placeholder { color: rgba(255, 255, 255, 0.3); }
.dark .ghost { border-color: #344054; color: #d1d5db; }
.dark .kind-toggle { background: rgb(255 255 255 / 6%); }
.dark .kind-btn.active { background: #1d2939; color: #9cb0ff; }
</style>
