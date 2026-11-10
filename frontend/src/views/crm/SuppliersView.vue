<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('nav.suppliers')" />

    <div class="card">
      <div class="head">
        <div>
          <h3 class="title">{{ t('nav.suppliers') }}</h3>
          <p class="sub">{{ t('suppliers.subtitle') }}</p>
        </div>
        <div class="flex items-center gap-2">
          <button type="button" class="icon-btn" :title="t('common.filter')" @click="showFilters = !showFilters">
            <ListFilter class="h-4 w-4" />
          </button>
          <button type="button" class="icon-btn" :title="t('common.refresh')" :disabled="loading" @click="load">
            <RefreshCw class="h-4 w-4" :class="{ 'animate-spin': loading }" />
          </button>
          <button type="button" class="btn-plus" :title="t('suppliers.newTitle')" :disabled="writeBlocked" @click="openCreate">
            <Plus class="h-5 w-5" />
          </button>
        </div>
      </div>

      <div v-if="showFilters" class="filters">
        <div class="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <label class="lbl">
            {{ t('common.name') }}
            <input v-model="filters.name" type="search" class="field" :placeholder="t('suppliers.namePlaceholder')" />
          </label>
          <label class="lbl">
            {{ t('common.inn') }}
            <input v-model="filters.inn" type="search" class="field" :placeholder="t('suppliers.innPlaceholder')" />
          </label>
          <label class="lbl">
            {{ t('common.phone') }}
            <input v-model="filters.phone" type="search" class="field" :placeholder="t('suppliers.phonePlaceholder')" />
          </label>
          <label class="lbl">
            {{ t('common.statusLabel') }}
            <select v-model="filters.status" class="field">
              <option value="">{{ t('common.all') }}</option>
              <option value="ACTIVE">{{ t('common.active') }}</option>
              <option value="DISABLED">{{ t('common.inactive') }}</option>
            </select>
          </label>
          <label class="lbl">
            {{ t('common.perPage') }}
            <select v-model.number="pageSize" class="field">
              <option :value="10">{{ t('common.perPageN', { n: 10 }) }}</option>
              <option :value="20">{{ t('common.perPageN', { n: 20 }) }}</option>
              <option :value="50">{{ t('common.perPageN', { n: 50 }) }}</option>
              <option :value="100">{{ t('common.perPageN', { n: 100 }) }}</option>
            </select>
          </label>
        </div>
        <div class="mt-3 flex flex-wrap items-center gap-2">
          <button type="button" class="ghost" @click="clearFilters">{{ t('common.clearFilter') }}</button>
          <span class="text-sm text-gray-500">{{ t('common.totalCount', { n: filtered.length }) }}</span>
        </div>
      </div>

      <div v-if="error" class="err mx-5 mb-4">{{ error }}</div>

      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr class="border-b border-gray-100">
              <th class="th">ID</th>
              <th class="th">{{ t('common.name') }}</th>
              <th class="th">{{ t('common.inn') }}</th>
              <th class="th">{{ t('common.phone') }}</th>
              <th class="th">{{ t('common.additionalPhone') }}</th>
              <th class="th">{{ t('common.address') }}</th>
              <th class="th">{{ t('common.statusLabel') }}</th>
              <th class="th">{{ t('suppliers.toggle') }}</th>
              <th class="th">{{ t('common.createdAt') }}</th>
              <th class="th text-right">{{ t('common.actions') }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="loading"><td colspan="10" class="empty">{{ t('common.loading') }}</td></tr>
            <tr v-else-if="paged.length === 0"><td colspan="10" class="empty">{{ t('suppliers.empty') }}</td></tr>
            <tr v-for="s in paged" :key="s.id" class="border-b border-gray-100">
              <td class="td">{{ s.id }}</td>
              <td class="td">
                <button type="button" class="link" @click="openSupplier(s)">{{ s.name }}</button>
                <span class="kind-badge" :class="s.kind === 'INTERNATIONAL' ? 'kind-intl' : 'kind-local'">
                  {{ s.kind === 'INTERNATIONAL' ? t('suppliers.kindInternational') : t('suppliers.kindLocal') }}
                </span>
              </td>
              <td class="td">{{ s.inn || '—' }}</td>
              <td class="td">{{ s.phone ? formatSupplierPhone(s.phone, s.kind) : '—' }}</td>
              <td class="td">{{ s.additionalPhone ? formatSupplierPhone(s.additionalPhone, s.kind) : '—' }}</td>
              <td class="td">{{ s.address || '—' }}</td>
              <td class="td">
                <span class="badge" :class="s.status === 'ACTIVE' ? 'badge-ok' : 'badge-off'">
                  {{ s.status ? (s.status === 'ACTIVE' ? t('common.active') : t('common.inactive')) : '—' }}
                </span>
              </td>
              <td class="td">
                <button
                  type="button"
                  class="status-toggle"
                  :class="s.status === 'ACTIVE' ? 'on' : 'off'"
                  :aria-pressed="s.status === 'ACTIVE'"
                  :title="s.status === 'ACTIVE' ? t('suppliers.deactivate') : t('suppliers.activate')"
                  @click="toggleStatus(s)"
                >
                  <span class="status-knob" />
                </button>
              </td>
              <td class="td">{{ formatDate(s.createdAt) }}</td>
              <td class="td text-right">
                <RowActions @edit="openEdit(s)" @delete="onDelete(s)" />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <SupplierFormModal
      v-model:open="modalOpen"
      :supplier="editingSupplier"
      :peers="items"
      @saved="onSupplierSaved"
    />
  </AdminLayout>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ListFilter, Plus, RefreshCw } from 'lucide-vue-next'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import RowActions from '@/components/crm/RowActions.vue'
import SupplierFormModal from '@/components/crm/SupplierFormModal.vue'
import {
  changeSupplierStatus,
  deleteSupplier,
  fetchSuppliers,
  type Supplier,
} from '@/api/suppliers'
import { formatApiError } from '@/api/http'
import { useFilialScope } from '@/composables/useFilialScope'
import { formatSupplierPhone, phoneDigits } from '@/utils/phone'
import { formatDate } from '@/utils/format'

const { t } = useI18n()
const { writeBlocked } = useFilialScope()
const route = useRoute()
const router = useRouter()
const items = ref<Supplier[]>([])
const loading = ref(false)
const error = ref<string | null>(null)
const showFilters = ref(true)
const pageSize = ref(20)
const modalOpen = ref(false)
const editingId = ref<number | null>(null)
const filters = reactive({ name: '', inn: '', phone: '', status: '' })
const editingSupplier = computed(() => items.value.find((s) => s.id === editingId.value) || null)

const filtered = computed(() => {
  const name = filters.name.trim().toLowerCase()
  const inn = filters.inn.trim().toLowerCase()
  const phoneQ = filters.phone.trim()
  const phoneDigitsQ = phoneDigits(phoneQ)
  return [...items.value]
    .filter((s) => {
      if (name && !(s.name || '').toLowerCase().includes(name)) return false
      if (inn && !(s.inn || '').toLowerCase().includes(inn)) return false
      if (phoneQ) {
        if (phoneDigitsQ.length >= 2) {
          const hit =
            phoneDigits(s.phone).includes(phoneDigitsQ) ||
            phoneDigits(s.additionalPhone).includes(phoneDigitsQ)
          if (!hit) return false
        } else {
          const q = phoneQ.toLowerCase()
          if (
            !(s.phone || '').toLowerCase().includes(q) &&
            !(s.additionalPhone || '').toLowerCase().includes(q)
          ) {
            return false
          }
        }
      }
      if (filters.status && s.status !== filters.status) return false
      return true
    })
    .sort((a, b) => Number(a.id) - Number(b.id))
})

const paged = computed(() => filtered.value.slice(0, pageSize.value))

function clearFilters() {
  filters.name = ''
  filters.inn = ''
  filters.phone = ''
  filters.status = ''
}

async function load() {
  loading.value = true
  error.value = null
  try {
    const s = await fetchSuppliers(0, 500)
    items.value = s.data?.content || []
  } catch (e) {
    error.value = formatApiError(e)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  modalOpen.value = true
}

function openEdit(s: Supplier) {
  editingId.value = s.id
  modalOpen.value = true
}

async function onSupplierSaved() {
  await load()
}

async function onDelete(s: Supplier) {
  if (!confirm(t('common.deleteConfirmNamed', { name: s.name }))) return
  try {
    await deleteSupplier(s.id)
    await load()
  } catch (e) {
    error.value = formatApiError(e)
  }
}

async function toggleStatus(s: Supplier) {
  const next = s.status === 'ACTIVE' ? 'DISABLED' : 'ACTIVE'
  try {
    await changeSupplierStatus(s.id, next)
    await load()
  } catch (e) {
    error.value = formatApiError(e)
  }
}

function openSupplier(s: Supplier) {
  void router.push(`/suppliers/${s.id}`)
}

watch(() => route.query.id, (id) => {
  const focusId = Number(id || 0)
  if (!focusId) return
  void router.replace(`/suppliers/${focusId}`)
}, { immediate: true })

onMounted(load)
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.title { font-size: 1.125rem; font-weight: 600; color: #1f2937; }
.sub { margin-top: 0.25rem; font-size: 0.875rem; color: #6b7280; }
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; padding: 1.25rem 1.25rem 1rem; border-bottom: 1px solid #f3f4f6; }
.filters { padding: 1rem 1.25rem; border-bottom: 1px solid #f3f4f6; }
.lbl { display: flex; flex-direction: column; gap: 0.35rem; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.th { padding: 0.75rem 1rem; text-align: left; font-size: 0.75rem; font-weight: 500; color: #6b7280; white-space: nowrap; }
.td { padding: 0.75rem 1rem; font-size: 0.875rem; color: #4b5563; }
.empty { padding: 2rem; text-align: center; color: #6b7280; }
.field { height: 2.5rem; width: 100%; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.75rem; font-size: 0.875rem; background: #fff; }
.btn-plus { display: inline-flex; height: 2.5rem; width: 2.5rem; align-items: center; justify-content: center; border-radius: 0.5rem; background: #465fff; color: #fff; }
.icon-btn { display: inline-flex; height: 2.5rem; width: 2.5rem; align-items: center; justify-content: center; border-radius: 0.5rem; border: 1px solid #d1d5db; color: #4b5563; background: #fff; }
.ghost { height: 2.75rem; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 1.25rem; font-size: 0.875rem; color: #374151; }
.link { color: #465fff; font-weight: 500; }
.status-toggle {
  position: relative;
  display: inline-flex;
  height: 1.5rem;
  width: 2.75rem;
  align-items: center;
  border-radius: 9999px;
  transition: background 0.15s ease;
  border: none;
  cursor: pointer;
  padding: 0;
}
.status-toggle.on { background: #12b76a; }
.status-toggle.off { background: #d1d5db; }
.status-knob {
  position: absolute;
  left: 0.15rem;
  height: 1.2rem;
  width: 1.2rem;
  border-radius: 9999px;
  background: #fff;
  transition: transform 0.15s ease;
  box-shadow: 0 1px 2px rgba(0,0,0,.15);
}
.status-toggle.off .status-knob { transform: translateX(0); }
.status-toggle.on .status-knob { transform: translateX(1.25rem); }
.dark .status-toggle.off { background: #4b5563; }
.kind-badge { display: inline-flex; margin-left: 0.4rem; border-radius: 9999px; padding: 0.05rem 0.45rem; font-size: 0.7rem; font-weight: 600; vertical-align: middle; }
.kind-local { background: #eef2ff; color: #465fff; }
.kind-intl { background: #fff6ed; color: #c4320a; }
.badge { display: inline-flex; border-radius: 9999px; padding: 0.15rem 0.55rem; font-size: 0.75rem; font-weight: 600; }
.badge-ok { background: #ecfdf5; color: #059669; }
.badge-off { background: #f3f4f6; color: #6b7280; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem; color: #dc2626; font-size: 0.875rem; }
.dark .ghost { border-color: #344054; color: #d1d5db; }
</style>
