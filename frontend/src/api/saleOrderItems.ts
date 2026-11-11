import { apiRequest } from './http'
import type { PageResponse, RestApiResponse } from './types'

export interface SaleOrderItem {
  id: number
  warehouseId?: number
  warehouseName?: string
  saleOrderId?: number
  orderNumber?: string | null
  clientId?: number
  clientFullName?: string
  goodsId?: number
  goodsName?: string
  priceCost?: number
  priceSelling?: number
  width?: number
  height?: number
  count?: number
  weightKg?: number | null
  cutKerfMm?: number | null
  cutAllowRotate?: boolean | null
  cutCandidateGoodsIds?: string | null
  cutCategoryId?: number | null
  /** Steklo paket qavati: 2 yoki 3. Bo'sh bo'lsa oddiy kesish. */
  glassLayers?: number | null
  spacerWidthMm?: number | null
  sealantDepthMm?: number | null
  formulaId?: number | null
  formulaName?: string | null
  packageMeters?: number | null
  meterPrice?: number | null
  glassAmount?: number | null
  /** Oyna qatlamlari kv narxi, formula tartibida. null — eski, qatlamlarga bo'linmagan summa. */
  glassLayerPrices?: number[] | null
  assemblyAmount?: number | null
  /** JSON: ShatlankaDrawing va ShatlankaCalcLine[] */
  shatlanka?: string | null
  shatlankaCalc?: string | null
  shatlankaMeters?: number | null
  shatlankaAmount?: number | null
  glassThicknessMm?: number | null
  priceNote?: string | null
  arrivalDate?: string
  status?: string
}

export interface SaleOrderItemPayload {
  warehouseId: number
  saleOrderId: number
  clientId: number
  goodsId: number
  priceCost: number
  priceSelling: number
  count: number
  arrivalDate: string
  width?: number
  height?: number
}

export function fetchSaleOrderItems(saleOrderId: number) {
  return apiRequest<RestApiResponse<SaleOrderItem[]>>(
    `/api/sale-order-items/sale-order/${saleOrderId}`,
  )
}

export function fetchSaleOrderItemsByClient(clientId: number, page = 0, size = 200) {
  return apiRequest<RestApiResponse<PageResponse<SaleOrderItem>>>(
    `/api/sale-order-items/client/${clientId}?page=${page}&size=${size}&sort=id,asc`,
  )
}

export function createSaleOrderItem(payload: SaleOrderItemPayload) {
  return apiRequest<RestApiResponse<SaleOrderItem>>('/api/sale-order-items/create', {
    method: 'POST',
    body: payload,
  })
}

export function updateSaleOrderItem(id: number, payload: SaleOrderItemPayload) {
  return apiRequest<RestApiResponse<SaleOrderItem>>(`/api/sale-order-items/update/${id}`, {
    method: 'PUT',
    body: payload,
  })
}

export function deleteSaleOrderItem(id: number) {
  return apiRequest<RestApiResponse<null>>(`/api/sale-order-items/delete/${id}`, {
    method: 'DELETE',
  })
}
