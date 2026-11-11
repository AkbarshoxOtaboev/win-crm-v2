<template>
  <div v-if="groups.length" class="lc">
    <div class="lc-head">
      <h3 class="lc-title">{{ t('linearCut.title') }}</h3>
      <label class="lc-kerf">
        {{ t('linearCut.kerf') }}
        <input v-model.number="kerfMm" type="number" min="0" max="20" class="lc-input" @change="load" />
      </label>
    </div>
    <p v-if="error" class="lc-err">{{ error }}</p>
    <section v-for="group in groups" :key="group.name" class="lc-group">
      <div class="lc-sum">
        <b>{{ group.name }}</b>
        <span>{{ t('linearCut.need') }} {{ meters(group.needMm) }} m</span>
        <template v-if="group.bars.length">
          <span>{{ group.stocks.map((s) => `${s.count} × ${meters(s.lengthMm)} m`).join(' + ') }}</span>
          <span>{{ t('linearCut.remnant') }} {{ meters(group.remnantMm) }} m</span>
          <span class="lc-waste">{{ t('linearCut.waste') }} {{ meters(group.wasteMm) }} m ({{ wastePct(group) }}%)</span>
          <span v-if="canSeeCost">{{ t('linearCut.cost') }} {{ money(group.cost) }}</span>
        </template>
      </div>
      <p v-if="!group.stocks.length" class="lc-err">{{ t('linearCut.noLengths') }}</p>
      <p v-else-if="group.unplaced.length" class="lc-err">
        {{ t('linearCut.unplaced', { list: group.unplaced.map((c) => c.lengthMm).join(', ') }) }}
      </p>
      <div v-for="(bar, idx) in group.bars" :key="idx" class="lc-bar">
        <span class="lc-len">{{ meters(bar.lengthMm) }} m</span>
        <div class="lc-track">
          <span
            v-for="(cut, cutIdx) in bar.cuts"
            :key="cutIdx"
            class="lc-cut"
            :style="{ flexGrow: cut.lengthMm, background: color(cut.itemNo) }"
            :title="`#${cut.itemNo} · ${cut.lengthMm} mm`"
          >{{ cut.lengthMm }}</span>
          <span
            v-if="bar.restMm > 0"
            class="lc-rest"
            :class="{ waste: bar.restMm < minRemnantMm }"
            :style="{ flexGrow: bar.restMm }"
            :title="`${bar.restMm} mm`"
          >{{ bar.restMm }}</span>
        </div>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { fetchLinearCut, type LinearCutGroup } from '@/api/cutting'
import { formatApiError } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const props = defineProps<{ orderId: number }>()

const { t } = useI18n()
const auth = useAuthStore()
const groups = ref<LinearCutGroup[]>([])
const kerfMm = ref(3)
const error = ref<string | null>(null)
const minRemnantMm = 500
const palette = ['#c7d7fe', '#fde68a', '#bbf7d0', '#fecdd3', '#ddd6fe', '#bae6fd', '#fed7aa', '#d9f99d']

const canSeeCost = computed(() => auth.canOverridePackagePrice)

function meters(mm: number) {
  return new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 2 }).format(mm / 1000)
}

function money(v: number) {
  return new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 0 }).format(v)
}

function wastePct(group: LinearCutGroup) {
  return group.stockMm > 0 ? Math.round((group.wasteMm / group.stockMm) * 1000) / 10 : 0
}

function color(itemNo: number) {
  return palette[(itemNo - 1) % palette.length]
}

async function load() {
  error.value = null
  try {
    groups.value = (await fetchLinearCut(props.orderId, Number(kerfMm.value) || 0)).data || []
  } catch (e) {
    error.value = formatApiError(e)
  }
}

onMounted(load)
</script>

<style scoped>
.lc { margin-bottom: 1rem; padding: 1.25rem; border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.lc-head { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; margin-bottom: 0.75rem; }
.lc-title { font-size: 1rem; font-weight: 600; color: #1f2937; }
.lc-kerf { display: flex; align-items: center; gap: 0.4rem; font-size: 0.75rem; color: #6b7280; }
.lc-input { width: 4rem; height: 2rem; border-radius: 0.375rem; border: 1px solid #d1d5db; padding: 0 0.5rem; font-size: 0.8125rem; }
.lc-group + .lc-group { margin-top: 1rem; padding-top: 1rem; border-top: 1px solid #f2f4f7; }
.lc-sum { display: flex; flex-wrap: wrap; gap: 0.35rem 1rem; margin-bottom: 0.5rem; font-size: 0.8125rem; color: #475467; }
.lc-sum b { color: #1f2937; }
.lc-waste { color: #b42318; }
.lc-err { margin-bottom: 0.5rem; font-size: 0.8125rem; color: #b42318; }
.lc-bar { display: flex; align-items: center; gap: 0.5rem; margin-bottom: 0.25rem; }
.lc-len { width: 3.5rem; flex: none; font-size: 0.75rem; color: #6b7280; font-variant-numeric: tabular-nums; }
.lc-track { display: flex; flex: 1; min-width: 0; height: 1.25rem; border-radius: 0.25rem; overflow: hidden; background: #f2f4f7; gap: 1px; }
.lc-cut, .lc-rest { flex-basis: 0; min-width: 0; overflow: hidden; font-size: 0.625rem; line-height: 1.25rem; text-align: center; white-space: nowrap; color: #344054; }
.lc-rest { background: repeating-linear-gradient(45deg, #e4e7ec 0 4px, #f2f4f7 4px 8px); color: #667085; }
.lc-rest.waste { background: #fee4e2; color: #b42318; }
:global(html.dark) .lc { background: #111827; border-color: #1f2937; }
:global(html.dark) .lc-title, :global(html.dark) .lc-sum b { color: rgba(255, 255, 255, 0.9); }
:global(html.dark) .lc-sum { color: #98a2b3; }
</style>
