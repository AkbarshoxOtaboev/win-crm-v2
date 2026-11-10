import { apiRequest } from './http'
import type { RestApiResponse } from './types'
import type { CurrencyCode } from '@/utils/currency'

export type StekloLayerType = 'GLASS' | 'CHITA'

export interface StekloLayer {
  type: StekloLayerType
  productId: number
  productName?: string
  thickness?: number | null
}

export interface StekloFormula {
  id: number
  name: string
  active: boolean
  sellable: boolean
  layers: StekloLayer[]
}

export interface StekloTariff {
  chitaId: number
  groupId: number | null
  price: number
  currency: CurrencyCode
}

export interface StekloGoods {
  id: number
  name: string
  thickness?: number | null
  priceSelling?: number | null
  priceCurrency?: CurrencyCode
  wastePct?: number | null
  sealantGramsPerMeter?: number | null
  unit?: string | null
}

export interface StekloCatalog {
  formulas: StekloFormula[]
  tariffs: StekloTariff[]
  groups: { id: number; name: string }[]
  chitas: StekloGoods[]
  glasses: StekloGoods[]
  glassChargedSeparately: boolean
  sealantGoodsId?: number | null
  canEditTariff: boolean
}

export interface StekloQuote {
  formulaId: number
  formulaName: string
  goodsId: number
  goodsName: string
  width: number
  height: number
  pieces: number
  areaTotal: number
  packageMeters: number
  meterPrice: number
  glassAmount: number
  assemblyAmount: number
  total: number
  unitPrice: number
  unitCost: number
  weightKg: number
  glassThicknessMm: number
  glassLayers: number
  chitaMeters: number
  sealantKg: number
  priceNote?: string | null
}

export function fetchStekloCatalog() {
  return apiRequest<RestApiResponse<StekloCatalog>>('/api/steklopaket/catalog')
}

export function saveStekloFormula(payload: { name?: string; layers: { type: StekloLayerType; productId: number }[] }, id?: number) {
  return apiRequest<RestApiResponse<StekloFormula>>(id ? `/api/steklopaket/formulas/${id}` : '/api/steklopaket/formulas', {
    method: id ? 'PUT' : 'POST',
    body: payload,
  })
}

export function deleteStekloFormula(id: number) {
  return apiRequest<RestApiResponse<null>>(`/api/steklopaket/formulas/${id}`, { method: 'DELETE' })
}

export function setStekloFormulaActive(id: number, active: boolean) {
  return apiRequest<RestApiResponse<StekloFormula>>(`/api/steklopaket/formulas/${id}/active`, {
    method: 'POST',
    body: { active },
  })
}

export function saveStekloTariffs(payload: {
  tariffs: { chitaId: number; groupId: number | null; price: number; currency: CurrencyCode }[]
  chitas: { goodsId: number; wastePct: number | null; sealantGramsPerMeter: number | null }[]
  glassChargedSeparately: boolean
  sealantGoodsId: number | null
}) {
  return apiRequest<RestApiResponse<StekloCatalog>>('/api/steklopaket/tariffs', {
    method: 'PUT',
    body: payload,
  })
}

export function quoteSteklopaket(payload: {
  formulaId: number
  clientId: number
  warehouseId?: number
  width: number
  height: number
  count: number
  currency?: CurrencyCode
  exchangeRate?: number
  meterPrice?: number
  priceNote?: string
}) {
  return apiRequest<RestApiResponse<StekloQuote>>('/api/steklopaket/quote', {
    method: 'POST',
    body: payload,
  })
}

export function ensureStekloFormula(layers: { type: StekloLayerType; productId: number }[]) {
  return apiRequest<RestApiResponse<StekloFormula>>('/api/steklopaket/ensure', {
    method: 'POST',
    body: { layers },
  })
}
