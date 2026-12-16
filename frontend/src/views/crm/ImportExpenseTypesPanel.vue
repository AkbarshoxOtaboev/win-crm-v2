<template>
  <div class="rounded-2xl border border-gray-200 bg-white dark:border-gray-800 dark:bg-white/[0.03]">
    <div class="flex flex-col gap-3 border-b border-gray-100 px-5 py-4 sm:flex-row sm:items-center sm:justify-between dark:border-gray-800">
      <div>
        <h3 class="text-lg font-semibold text-gray-800 dark:text-white/90">{{ t('expenses.importTypesTab') }}</h3>
        <p class="mt-1 text-sm text-gray-500 dark:text-gray-400">{{ t('expenses.importTypesHint') }}</p>
      </div>
      <button type="button" class="btn" :disabled="writeBlocked" @click="openCreate">
        {{ t('expenses.importTypeAdd') }}
      </button>
    </div>

    <div v-if="error" class="err mx-5 mt-4">{{ error }}</div>

    <div class="overflow-x-auto">
      <table class="min-w-full">
        <thead>
          <tr class="border-b border-gray-100 dark:border-gray-800">
            <th class="th">#</th>
            <th class="th">{{ t('common.name') }}</th>
            <th class="th">{{ t('expenses.importTypeActive') }}</th>
            <th class="th text-right">{{ t('common.actions') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-if="loading"><td colspan="4" class="empty">{{ t('common.loading') }}</td></tr>
          <tr v-else-if="rows.length === 0"><td colspan="4" class="empty">{{ t('expenses.importTypesEmpty') }}</td></tr>
          <tr v-for="row in rows" :key="row.id" class="border-b border-gray-100 dark:border-gray-800">
            <td class="td">{{ row.id }}</td>
            <td class="td font-medium text-gray-800 dark:text-white/90">
              {{ row.name }}
              <span v-if="row.code" class="code">{{ row.code }}</span>
            </td>
            <td class="td">
              <button
                type="button"
                class="sw"
                :class="{ on: row.visible !== false }"
                role="switch"
                :aria-checked="row.visible !== false"
                :disabled="writeBlocked || togglingId === row.id"
                :title="row.visible !== false ? t('expenses.importTypeActiveOn') : t('expenses.importTypeActiveOff')"
                @click="onToggleVisible(row)"
              >
                <span class="sw-knob" />
                <span class="sw-label">
                  {{ row.visible !== false ? t('expenses.importTypeActiveOn') : t('expenses.importTypeActiveOff') }}
                </span>
              </button>
            </td>
            <td class="td text-right">
              <button type="button" class="link-btn" :disabled="writeBlocked" @click="openEdit(row)">
                {{ t('common.edit') }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="modal" class="overlay">
      <div class="modal" role="dialog" aria-modal="true">
        <div class="mb-4 flex items-start justify-between gap-3">
          <h3 class="title">{{ editingId ? t('expenses.importTypeEdit') : t('expenses.importTypeAdd') }}</h3>
          <button type="button" class="ghost" @click="modal = false">{{ t('common.close') }}</button>
        </div>
        <div v-if="formError" class="err mb-3">{{ formError }}</div>
        <form class="space-y-3" @submit.prevent="onSave">
          <label class="block">
            <span class="lbl">{{ t('common.name') }} <span class="req">*</span></span>
            <input v-model="form.name" required maxlength="150" class="field" :placeholder="t('expenses.importTypeName')" />
          </label>
          <label class="flex items-center gap-2 text-sm text-gray-700 dark:text-gray-300">
            <input v-model="form.visible" type="checkbox" class="rounded border-gray-300" />
            {{ t('expenses.importTypeActiveInModal') }}
          </label>
          <div class="flex justify-end gap-2 pt-1">
            <button type="button" class="ghost" :disabled="saving" @click="modal = false">{{ t('common.cancel') }}</button>
            <button type="submit" class="btn" :disabled="saving || !form.name.trim()">
              {{ saving ? t('common.saving') : t('common.save') }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  createImportExpenseType,
  fetchImportExpenseTypes,
  setImportExpenseTypeVisible,
  updateImportExpenseType,
  type ImportExpenseType,
} from '@/api/importExpenses'
import { ApiError } from '@/api/http'
import { useFilialScope } from '@/composables/useFilialScope'

const { t } = useI18n()
const { writeBlocked } = useFilialScope()

const rows = ref<ImportExpenseType[]>([])
const loading = ref(false)
const saving = ref(false)
const togglingId = ref<number | null>(null)
const error = ref<string | null>(null)
const formError = ref<string | null>(null)
const modal = ref(false)
const editingId = ref<number | null>(null)
const form = reactive({ name: '', visible: true })

async function load() {
  loading.value = true
  error.value = null
  try {
    const res = await fetchImportExpenseTypes()
    rows.value = res.data || []
  } catch (e) {
    error.value = e instanceof ApiError ? e.message : t('common.loadError')
    rows.value = []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  form.name = ''
  form.visible = true
  formError.value = null
  modal.value = true
}

function openEdit(row: ImportExpenseType) {
  editingId.value = row.id
  form.name = row.name
  form.visible = row.visible !== false
  formError.value = null
  modal.value = true
}

async function onSave() {
  const name = form.name.trim()
  if (!name) return
  saving.value = true
  formError.value = null
  try {
    if (editingId.value) {
      await updateImportExpenseType(editingId.value, { name, visible: form.visible })
    } else {
      await createImportExpenseType({ name, visible: form.visible })
    }
    modal.value = false
    await load()
  } catch (e) {
    formError.value = e instanceof ApiError ? e.message : t('common.saveError')
  } finally {
    saving.value = false
  }
}

async function onToggleVisible(row: ImportExpenseType) {
  const next = !(row.visible !== false)
  togglingId.value = row.id
  error.value = null
  try {
    await setImportExpenseTypeVisible(row.id, next)
    row.visible = next
  } catch (e) {
    error.value = e instanceof ApiError ? e.message : t('common.saveError')
  } finally {
    togglingId.value = null
  }
}

onMounted(load)
</script>

<style scoped>
.th { padding: 0.75rem 1.25rem; text-align: left; font-size: 0.75rem; font-weight: 500; color: #6b7280; }
.td { padding: 0.75rem 1.25rem; font-size: 0.875rem; color: #4b5563; }
.empty { padding: 2rem; text-align: center; font-size: 0.875rem; color: #6b7280; }
.lbl { display: block; margin-bottom: 0.35rem; font-size: 0.8rem; font-weight: 500; color: #344054; }
.req { color: #f04438; }
.field { height: 2.5rem; width: 100%; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.75rem; background: #fff; color: #111827; }
.btn { height: 2.5rem; border-radius: 0.5rem; background: #465fff; padding: 0 1rem; color: #fff; font-size: 0.875rem; font-weight: 500; }
.btn:disabled { opacity: 0.55; }
.ghost { height: 2.5rem; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 1rem; font-size: 0.875rem; color: #344054; background: #fff; }
.link-btn { color: #465fff; font-size: 0.875rem; font-weight: 500; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem; color: #dc2626; font-size: 0.875rem; }
.overlay { position: fixed; inset: 0; z-index: 99999; display: flex; align-items: center; justify-content: center; background: rgba(0,0,0,.4); padding: 1rem; }
.modal { width: 100%; max-width: 26rem; border-radius: 1rem; background: #fff; padding: 1.25rem; }
.title { font-size: 1.05rem; font-weight: 600; color: #101828; }
.code { margin-inline-start: 0.4rem; border-radius: 9999px; background: #f2f4f7; padding: 0.1rem 0.45rem; font-size: 0.7rem; font-weight: 600; color: #667085; }
.sw {
  display: inline-flex; align-items: center; gap: 0.5rem;
  border: none; background: transparent; padding: 0; cursor: pointer;
}
.sw:disabled { opacity: 0.55; cursor: not-allowed; }
.sw-knob {
  position: relative; width: 2.5rem; height: 1.4rem; border-radius: 9999px;
  background: #d0d5dd; transition: background 0.15s ease; flex-shrink: 0;
}
.sw-knob::after {
  content: ''; position: absolute; top: 0.15rem; inset-inline-start: 0.15rem;
  width: 1.1rem; height: 1.1rem; border-radius: 9999px; background: #fff;
  box-shadow: 0 1px 2px rgb(16 24 40 / 12%); transition: transform 0.15s ease;
}
.sw.on .sw-knob { background: #12b76a; }
.sw.on .sw-knob::after { transform: translateX(1.1rem); }
:global(html[dir='rtl']) .sw.on .sw-knob::after { transform: translateX(-1.1rem); }
.sw-label { font-size: 0.75rem; font-weight: 600; color: #667085; }
.sw.on .sw-label { color: #027a48; }
.dark .td, .dark .lbl, .dark .title { color: #e5e7eb; }
.dark .field, .dark .ghost, .dark .modal { background: #1d2939; border-color: #344054; color: #e5e7eb; }
.dark .code { background: rgb(255 255 255 / 8%); color: #98a2b3; }
.dark .sw-knob { background: #344054; }
.dark .sw.on .sw-knob { background: #12b76a; }
.dark .sw-label { color: #98a2b3; }
.dark .sw.on .sw-label { color: #6ce9a6; }
</style>
