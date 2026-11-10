import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as authApi from '@/api/auth'
import {
  clearTokens,
  getAccessToken,
  getRefreshToken,
  getSelectedFilialId,
  getSessionId,
  persistAuthProfile,
  setSelectedFilialId,
  setTokens,
} from '@/api/http'

const SUPER_ADMIN_KEY = 'wincrm_is_super_admin'
const ASSIGNED_FILIAL_KEY = 'wincrm_assigned_filial_id'
const ASSIGNED_FILIAL_NAME_KEY = 'wincrm_assigned_filial_name'
const ROLES_KEY = 'wincrm_roles'
const PERMISSIONS_KEY = 'wincrm_permissions'
const WORKSHOPS_KEY = 'wincrm_workshop_ids'
const WAREHOUSES_KEY = 'wincrm_warehouse_ids'

function readList<T = string>(key: string): T[] {
  try {
    const raw = localStorage.getItem(key)
    return raw ? (JSON.parse(raw) as T[]) : []
  } catch {
    return []
  }
}

/** `null` = unrestricted; array = seller-restricted (may be empty). */
function readWarehouseIds(): number[] | null {
  try {
    const raw = localStorage.getItem(WAREHOUSES_KEY)
    if (raw == null || raw === 'null') return null
    return JSON.parse(raw) as number[]
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const accessToken = ref<string | null>(getAccessToken())
  const refreshToken = ref<string | null>(getRefreshToken())
  const sessionId = ref<string | null>(getSessionId())
  const username = ref<string | null>(localStorage.getItem('wincrm_username'))
  const loading = ref(false)
  const error = ref<string | null>(null)
  const roles = ref<string[]>(readList(ROLES_KEY))
  const permissions = ref<string[]>(readList(PERMISSIONS_KEY))
  const workshopIds = ref<number[]>(readList<number>(WORKSHOPS_KEY))
  const warehouseIds = ref<number[] | null>(readWarehouseIds())
  const superAdmin = ref(localStorage.getItem(SUPER_ADMIN_KEY) === 'true')
  const assignedFilialId = ref<number | null>(
    localStorage.getItem(ASSIGNED_FILIAL_KEY) ? Number(localStorage.getItem(ASSIGNED_FILIAL_KEY)) : null,
  )
  const assignedFilialName = ref<string | null>(localStorage.getItem(ASSIGNED_FILIAL_NAME_KEY))
  const selectedFilialId = ref<number | null>(
    getSelectedFilialId() ? Number(getSelectedFilialId()) : null,
  )

  const isAuthenticated = computed(() => Boolean(accessToken.value))

  const isElevated = computed(
    () => superAdmin.value || roles.value.some((r) => ['SUPER_ADMIN', 'ADMIN', 'DIRECTOR'].includes(r)),
  )

  const isProductionManagerOnly = computed(
    () => !isElevated.value && roles.value.includes('PRODUCTION_MANAGER'),
  )

  const isTransportManagerOnly = computed(
    () =>
      !isElevated.value &&
      !roles.value.includes('PRODUCTION_MANAGER') &&
      roles.value.includes('TRANSPORT_MANAGER'),
  )

  /** Faqat to'lov kirituvchi (CASHIER) — boshqa ish rollari bo'lmasa */
  const isCashierOnly = computed(
    () =>
      !isElevated.value &&
      roles.value.includes('CASHIER') &&
      !roles.value.some((r) => ['SELLER', 'PRODUCTION_MANAGER', 'TRANSPORT_MANAGER'].includes(r)),
  )

  const canAccessTransport = computed(
    () => isElevated.value || roles.value.includes('TRANSPORT_MANAGER'),
  )

  /** Transport ishchilari oyligini tasdiqlash: faqat SUPER_ADMIN va ADMIN */
  const canApproveTransportSalary = computed(
    () => superAdmin.value || roles.value.includes('ADMIN'),
  )

  /** Sozlamalar menyusi: faqat SUPER_ADMIN va ADMIN */
  const canAccessSettings = computed(
    () => superAdmin.value || roles.value.includes('ADMIN'),
  )

  /** Asosiy > Xodimlar: filial direktori */
  const canManageEmployees = computed(
    () => !canAccessSettings.value && roles.value.includes('DIRECTOR'),
  )

  const canOverridePackagePrice = computed(
    () => superAdmin.value || roles.value.includes('SUPER_ADMIN') || roles.value.includes('DIRECTOR'),
  )

  const canManageTariffs = computed(
    () => canOverridePackagePrice.value || roles.value.includes('ADMIN'),
  )

  function hasRole(name: string) {
    return roles.value.includes(name)
  }

  /** Any of the given permissions. Empty list = profile not loaded yet, so nothing is hidden. */
  function can(...perms: string[]) {
    if (superAdmin.value || permissions.value.length === 0) return true
    return perms.some((p) => permissions.value.includes(p))
  }

  function applyProfile(data: authApi.AuthResponse) {
    roles.value = data.roles || []
    permissions.value = data.permissions || []
    superAdmin.value = Boolean(data.superAdmin)
    assignedFilialId.value = data.filialId ?? null
    assignedFilialName.value = data.filialName ?? null
    workshopIds.value = data.workshopIds || []
    localStorage.setItem(WORKSHOPS_KEY, JSON.stringify(workshopIds.value))
    warehouseIds.value = data.warehouseIds === undefined ? null : data.warehouseIds
    localStorage.setItem(WAREHOUSES_KEY, JSON.stringify(warehouseIds.value))
    persistAuthProfile({
      superAdmin: data.superAdmin,
      roles: data.roles,
      permissions: data.permissions,
      filialId: data.filialId,
      filialName: data.filialName,
    })
    if (!data.superAdmin && data.filialId) {
      selectedFilialId.value = data.filialId
      setSelectedFilialId(data.filialId)
    }
  }

  async function login(user: string, password: string) {
    loading.value = true
    error.value = null
    try {
      const data = await authApi.login({ username: user, password })
      setTokens(data.accessToken, data.refreshToken, data.sessionId)
      accessToken.value = data.accessToken
      refreshToken.value = data.refreshToken
      sessionId.value = String(data.sessionId)
      username.value = user
      localStorage.setItem('wincrm_username', user)
      applyProfile(data)
      return data
    } catch (e) {
      const message = e instanceof Error ? e.message : 'Login failed'
      error.value = message
      throw e
    } finally {
      loading.value = false
    }
  }

  async function hydrateProfile() {
    if (!accessToken.value) return
    try {
      const data = await authApi.fetchMe()
      applyProfile(data)
    } catch {
      /* ignore — token refresh/http layer handles session */
    }
  }

  function selectFilial(id: number | null) {
    selectedFilialId.value = id
    setSelectedFilialId(id)
  }

  async function logout() {
    try {
      if (accessToken.value) {
        await authApi.logout()
      }
    } catch {
      /* still clear local session */
    } finally {
      clearTokens()
      localStorage.removeItem('wincrm_username')
      accessToken.value = null
      refreshToken.value = null
      sessionId.value = null
      username.value = null
      error.value = null
      roles.value = []
      permissions.value = []
      workshopIds.value = []
      localStorage.removeItem(WORKSHOPS_KEY)
      warehouseIds.value = null
      localStorage.removeItem(WAREHOUSES_KEY)
      superAdmin.value = false
      assignedFilialId.value = null
      assignedFilialName.value = null
      selectedFilialId.value = null
    }
  }

  return {
    accessToken,
    refreshToken,
    sessionId,
    username,
    loading,
    error,
    roles,
    permissions,
    workshopIds,
    warehouseIds,
    superAdmin,
    assignedFilialId,
    assignedFilialName,
    selectedFilialId,
    isAuthenticated,
    isElevated,
    isProductionManagerOnly,
    isTransportManagerOnly,
    isCashierOnly,
    canAccessTransport,
    canApproveTransportSalary,
    canAccessSettings,
    canManageEmployees,
    canOverridePackagePrice,
    canManageTariffs,
    hasRole,
    can,
    login,
    logout,
    hydrateProfile,
    selectFilial,
  }
})
