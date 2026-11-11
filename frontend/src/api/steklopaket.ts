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
  desiccantGramsPerMeter?: number | null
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
  desiccantGoodsId?: number | null
  shatlankas: StekloGoods[]
  crossGoodsId?: number | null
  teeGoodsId?: number | null
  endGoodsId?: number | null
  screwGoodsId?: number | null
  screwsPerEnd: number
  shatlankaDeductMm: number
  canEditTariff: boolean
}

/** at, from, to — 0..1 ulushda (vertikal uchun eni bo‘yicha joy, bo‘yi bo‘yicha uchlar). */
export interface ShatlankaLine {
  vertical: boolean
  at: number
  from: number
  to: number
}

export type ShatlankaEnds = 'CONNECTOR' | 'SCREW'

export interface ShatlankaVariant {
  count: number
  ends: ShatlankaEnds
  lines: ShatlankaLine[]
}

export type ShatlankaPartKey = 'CROSS' | 'TEE' | 'END' | 'SCREW'

export interface ShatlankaDrawing {
  profileId: number
  variants: ShatlankaVariant[]
  parts: Partial<Record<ShatlankaPartKey, number>>
}

export interface ShatlankaCalcLine {
  key: 'PROFILE' | ShatlankaPartKey
  name: string
  unit: 'm' | 'dona'
  auto: number
  qty: number
  price: number
  sum: number
}

export interface ShatlankaCalc {
  meters: number
  lines: ShatlankaCalcLine[]
  total: number
  piecesMm: number[]
}

export function quoteShatlanka(itemId: number, drawing: ShatlankaDrawing) {
  return apiRequest<RestApiResponse<ShatlankaCalc>>(`/api/steklopaket/shatlanka/${itemId}/quote`, { method: 'POST', body: drawing })
}

export function saveShatlanka(itemId: number, drawing: ShatlankaDrawing) {
  return apiRequest<RestApiResponse<ShatlankaCalc>>(`/api/steklopaket/shatlanka/${itemId}`, { method: 'PUT', body: drawing })
}

export function removeShatlanka(itemId: number) {
  return apiRequest<RestApiResponse<null>>(`/api/steklopaket/shatlanka/${itemId}`, { method: 'DELETE' })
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
  desiccantKg: number
  priceNote?: string | null
}

export interface StekloCostLine {
  name: string
  unit: 'kv' | 'm' | 'kg'
  qty: number
  unitCost: number
  sum: number
}

/** Summalar asosiy valyutada (so‘m). */
export interface StekloItemCost {
  itemId: number
  lines: StekloCostLine[]
  total: number
  selling: number
}

export function fetchStekloCosts(saleOrderId: number) {
  return apiRequest<RestApiResponse<StekloItemCost[]>>(`/api/steklopaket/cost/${saleOrderId}`)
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
  chitas: { goodsId: number; wastePct: number | null; sealantGramsPerMeter: number | null; desiccantGramsPerMeter: number | null }[]
  glassChargedSeparately: boolean
  sealantGoodsId: number | null
  desiccantGoodsId: number | null
  crossGoodsId: number
  teeGoodsId: number
  endGoodsId: number
  screwGoodsId: number
  screwsPerEnd: number
  shatlankaDeductMm: number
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
