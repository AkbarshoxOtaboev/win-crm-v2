import { apiRequest } from './http'
import type { RestApiResponse } from './types'
import type { CurrencyCode } from '@/utils/currency'

export interface Goods {
  id: number
  name: string
  goodsGroupId?: number
  goodsGroupName?: string
  categoryId?: number | null
  categoryName?: string | null
  unitTypeId?: number
  unitTypeName?: string
  type?: string
  typeLabel?: string
  priceCost?: number
  priceSelling?: number
  /** Sotish narxi valyutasi; tannarx doim so'mda. */
  priceCurrency?: CurrencyCode
  barcode?: string
  maxDiscountPercent?: number | null
  /** Minimal qoldiq: PRODUCT — birlik; WINDOW — kv.m; null/undefined — chegaralanmagan. */
  minQuantity?: number | null
  /** WINDOW uchun minimal qoldiq donada; null/undefined — chegara yo‘q. */
  minPieceQuantity?: number | null
  photo?: string
  width?: number
  height?: number
  /** Oyna qalinligi (mm) */
  thickness?: number
  lengthMm?: number | null
  /** 1 kv.m vazni (kg) */
  weightPerSqm?: number
  status?: string
}

export interface GoodsGroup {
  id: number
  name: string
  status?: string
}

export interface GoodsCategory {
  id: number
  name: string
  status?: string
}

export interface UnitType {
  id: number
  name: string
  status?: string
}

export function fetchGoods() {
  return apiRequest<RestApiResponse<Goods[]>>('/api/goods')
}

export function deleteGoods(id: number) {
  return apiRequest<RestApiResponse<null>>(`/api/goods/delete/${id}`, { method: 'DELETE' })
}

export function createGoods(form: FormData) {
  return apiRequest<RestApiResponse<Goods>>('/api/goods/create', {
    method: 'POST',
    body: form,
  })
}

export function updateGoods(id: number, form: FormData) {
  return apiRequest<RestApiResponse<Goods>>(`/api/goods/update/${id}`, {
    method: 'PUT',
    body: form,
  })
}

export function fetchGoodsGroups() {
  return apiRequest<GoodsGroup[]>('/api/goods-groups')
}

export function createGoodsGroup(name: string) {
  return apiRequest<GoodsGroup>('/api/goods-groups', {
    method: 'POST',
    body: { name },
  })
}

export function updateGoodsGroup(id: number, name: string) {
  return apiRequest<GoodsGroup>(`/api/goods-groups/${id}`, {
    method: 'PUT',
    body: { name },
  })
}

export function deleteGoodsGroup(id: number) {
  return apiRequest<void>(`/api/goods-groups/${id}`, { method: 'DELETE' })
}

export function changeGoodsGroupStatus(id: number) {
  return apiRequest<GoodsGroup>(`/api/goods-groups/${id}/change-status`, {
    method: 'PUT',
  })
}

export function fetchGoodsCategories() {
  return apiRequest<GoodsCategory[]>('/api/goods-categories')
}

export function createGoodsCategory(name: string) {
  return apiRequest<GoodsCategory>('/api/goods-categories', {
    method: 'POST',
    body: { name },
  })
}

export function updateGoodsCategory(id: number, name: string) {
  return apiRequest<GoodsCategory>(`/api/goods-categories/${id}`, {
    method: 'PUT',
    body: { name },
  })
}

export function deleteGoodsCategory(id: number) {
  return apiRequest<void>(`/api/goods-categories/${id}`, { method: 'DELETE' })
}

export function changeGoodsCategoryStatus(id: number) {
  return apiRequest<GoodsCategory>(`/api/goods-categories/${id}/change-status`, {
    method: 'PUT',
  })
}

export function fetchUnitTypes() {
  return apiRequest<UnitType[]>('/api/unit-types')
}

export function createUnitType(name: string) {
  return apiRequest<UnitType>('/api/unit-types', {
    method: 'POST',
    body: { name },
  })
}

export function updateUnitType(id: number, name: string) {
  return apiRequest<UnitType>(`/api/unit-types/${id}`, {
    method: 'PUT',
    body: { name },
  })
}

export function deleteUnitType(id: number) {
  return apiRequest<void>(`/api/unit-types/${id}`, { method: 'DELETE' })
}

export function changeUnitTypeStatus(id: number) {
  return apiRequest<UnitType>(`/api/unit-types/${id}/change-status`, {
    method: 'PUT',
  })
}
