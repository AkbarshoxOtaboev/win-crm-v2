<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="t('steklopaket.tariffsTitle')" />
    <div class="card">
      <div class="head">
        <div>
          <h3 class="title">{{ t('steklopaket.tariffsTitle') }}</h3>
          <p class="sub">{{ t('steklopaket.tariffsHint') }}</p>
        </div>
        <button type="button" class="btn" :disabled="saving" @click="save">{{ t('steklopaket.save') }}</button>
      </div>
      <div v-if="error" class="err">{{ error }}</div>
      <div class="options">
        <label class="check">
          <input v-model="chargeGlass" type="checkbox" />
          {{ t('steklopaket.chargeGlass') }}
        </label>
        <label class="lbl">{{ t('steklopaket.sealantProduct') }}
          <SearchableSelect
            v-model="sealantId"
            floating
            :options="sealantOptions"
            :placeholder="t('common.none')"
            :search-placeholder="t('saleOrderCreate.productSearch')"
          />
        </label>
        <label class="lbl">{{ t('steklopaket.desiccantProduct') }}
          <SearchableSelect
            v-model="desiccantId"
            floating
            :options="sealantOptions"
            :placeholder="t('common.none')"
            :search-placeholder="t('saleOrderCreate.productSearch')"
          />
        </label>
      </div>
      <div class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr>
              <th class="th">{{ t('steklopaket.layerChita') }}</th>
              <th class="th">{{ t('steklopaket.waste') }}</th>
              <th class="th">{{ t('steklopaket.sealant') }}</th>
              <th class="th">{{ t('steklopaket.desiccant') }}</th>
              <th class="th">{{ t('steklopaket.standard') }}</th>
              <th v-for="group in groups" :key="group.id" class="th">{{ group.name }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="chita in chitas" :key="chita.id">
              <td class="td">{{ chita.name }}</td>
              <td class="td"><input v-model.number="chita.wastePct" type="number" min="0" class="cell" /></td>
              <td class="td"><input v-model.number="chita.sealantGramsPerMeter" type="number" min="0" class="cell" /></td>
              <td class="td"><input v-model.number="chita.desiccantGramsPerMeter" type="number" min="0" class="cell" /></td>
              <td class="td"><input v-model.number="price(chita.id, null).price" type="number" min="0" class="cell" /></td>
              <td v-for="group in groups" :key="group.id" class="td">
                <input v-model.number="price(chita.id, group.id).price" type="number" min="0" class="cell" />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <h4 class="section">{{ t('steklopaket.shatlankaTitle') }}</h4>
      <div class="options">
        <label v-for="part in partFields" :key="part.key" class="lbl">{{ t(`steklopaket.part.${part.key}`) }}
          <SearchableSelect
            v-model="parts[part.key]"
            floating
            :options="sealantOptions"
            :placeholder="t('common.none')"
            :search-placeholder="t('saleOrderCreate.productSearch')"
          />
        </label>
        <label class="lbl narrow">{{ t('steklopaket.screwsPerEnd') }}
          <input v-model.number="screwsPerEnd" type="number" min="1" class="field" />
        </label>
        <label class="lbl narrow">{{ t('steklopaket.shatlankaDeduct') }}
          <input v-model.number="deductMm" type="number" min="0" class="field" />
        </label>
      </div>
      <div v-if="shatlankas.length" class="overflow-x-auto">
        <table class="min-w-full">
          <thead>
            <tr>
              <th class="th">{{ t('steklopaket.shatlankaProfile') }}</th>
              <th class="th">{{ t('steklopaket.standard') }}</th>
              <th v-for="group in groups" :key="group.id" class="th">{{ group.name }}</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="row in shatlankas" :key="row.id">
              <td class="td">{{ row.name }}</td>
              <td class="td"><input v-model.number="price(row.id, null).price" type="number" min="0" class="cell" /></td>
              <td v-for="group in groups" :key="group.id" class="td">
                <input v-model.number="price(row.id, group.id).price" type="number" min="0" class="cell" />
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-else class="sub pad">{{ t('steklopaket.shatlankaEmpty') }}</p>
    </div>
  </AdminLayout>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import SearchableSelect from '@/components/crm/SearchableSelect.vue'
import { formatApiError } from '@/api/http'
import { fetchGoods, type Goods } from '@/api/goods'
import { fetchStekloCatalog, saveStekloTariffs, type StekloGoods } from '@/api/steklopaket'

const { t } = useI18n()
const chitas = ref<StekloGoods[]>([])
const products = ref<Goods[]>([])
const groups = ref<{ id: number; name: string }[]>([])
const cells = ref<{ chitaId: number; groupId: number | null; price: number }[]>([])
const chargeGlass = ref(true)
const sealantId = ref(0)
const desiccantId = ref(0)
const shatlankas = ref<StekloGoods[]>([])
const partFields = [{ key: 'CROSS' }, { key: 'TEE' }, { key: 'END' }, { key: 'SCREW' }] as const
const parts = reactive<Record<'CROSS' | 'TEE' | 'END' | 'SCREW', number>>({ CROSS: 0, TEE: 0, END: 0, SCREW: 0 })
const screwsPerEnd = ref(1)
const deductMm = ref(0)
const error = ref<string | null>(null)
const saving = ref(false)

const sealantOptions = computed(() => [
  { value: 0, label: t('common.none') },
  ...products.value
    .filter((goods) => !goods.status || goods.status === 'ACTIVE')
    .slice()
    .sort((a, b) => a.name.localeCompare(b.name, 'uz'))
    .map((goods) => ({
      value: goods.id,
      label: goods.name,
      searchText: [goods.name, goods.categoryName, goods.barcode, goods.typeLabel].filter(Boolean).join(' '),
    })),
])

function price(chitaId: number, groupId: number | null) {
  let row = cells.value.find((cell) => cell.chitaId === chitaId && cell.groupId === groupId)
  if (!row) {
    row = { chitaId, groupId, price: 0 }
    cells.value.push(row)
  }
  return row
}

async function load() {
  error.value = null
  try {
    const [res, goodsRes] = await Promise.all([fetchStekloCatalog(), fetchGoods()])
    const data = res.data
    chitas.value = (data?.chitas || []).map((row) => ({ ...row, wastePct: row.wastePct ?? 5 }))
    products.value = goodsRes.data || []
    groups.value = data?.groups || []
    cells.value = (data?.tariffs || []).map((row) => ({
      chitaId: row.chitaId,
      groupId: row.groupId,
      price: Number(row.price || 0),
    }))
    chargeGlass.value = data?.glassChargedSeparately !== false
    sealantId.value = data?.sealantGoodsId || 0
    desiccantId.value = data?.desiccantGoodsId || 0
    shatlankas.value = data?.shatlankas || []
    parts.CROSS = data?.crossGoodsId || 0
    parts.TEE = data?.teeGoodsId || 0
    parts.END = data?.endGoodsId || 0
    parts.SCREW = data?.screwGoodsId || 0
    screwsPerEnd.value = data?.screwsPerEnd || 1
    deductMm.value = data?.shatlankaDeductMm || 0
  } catch (e) {
    error.value = formatApiError(e)
  }
}

async function save() {
  saving.value = true
  error.value = null
  try {
    await saveStekloTariffs({
      tariffs: cells.value.filter((cell) => cell.price > 0).map((cell) => ({
        chitaId: cell.chitaId,
        groupId: cell.groupId,
        price: cell.price,
        currency: 'UZS',
      })),
      chitas: chitas.value.map((row) => ({
        goodsId: row.id,
        wastePct: row.wastePct ?? null,
        sealantGramsPerMeter: row.sealantGramsPerMeter ?? null,
        desiccantGramsPerMeter: row.desiccantGramsPerMeter ?? null,
      })),
      glassChargedSeparately: chargeGlass.value,
      sealantGoodsId: sealantId.value > 0 ? sealantId.value : null,
      desiccantGoodsId: desiccantId.value > 0 ? desiccantId.value : 0,
      crossGoodsId: parts.CROSS || 0,
      teeGoodsId: parts.TEE || 0,
      endGoodsId: parts.END || 0,
      screwGoodsId: parts.SCREW || 0,
      screwsPerEnd: Number(screwsPerEnd.value) || 1,
      shatlankaDeductMm: Number(deductMm.value) || 0,
    })
    await load()
  } catch (e) {
    error.value = formatApiError(e)
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.head { display: flex; justify-content: space-between; gap: 1rem; padding: 1.25rem; border-bottom: 1px solid #f3f4f6; }
.title { font-size: 1.125rem; font-weight: 600; }
.sub { margin-top: 0.25rem; font-size: 0.875rem; color: #6b7280; }
.options { display: flex; flex-wrap: wrap; gap: 1rem; align-items: end; padding: 1rem 1.25rem; }
.lbl { display: flex; flex-direction: column; gap: 0.3rem; font-size: 0.75rem; color: #6b7280; min-width: 16rem; }
.check { display: flex; align-items: center; gap: 0.4rem; font-size: 0.875rem; }
.field, .cell { height: 2.4rem; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.6rem; font-size: 0.875rem; }
.cell { width: 7rem; }
.th, .td { padding: 0.7rem 0.8rem; text-align: left; white-space: nowrap; }
.th { font-size: 0.75rem; color: #6b7280; }
.btn { height: 2.5rem; border-radius: 0.5rem; background: #465fff; color: #fff; padding: 0 1rem; font-weight: 600; }
.err { margin: 0 1.25rem 1rem; color: #dc2626; }
.section { padding: 1.25rem 1.25rem 0; border-top: 1px solid #f3f4f6; font-size: 1rem; font-weight: 600; }
.lbl.narrow { min-width: 9rem; }
.pad { padding: 0 1.25rem 1.25rem; }
</style>
