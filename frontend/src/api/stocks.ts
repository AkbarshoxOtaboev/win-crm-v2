import { apiRequest } from './http'
import type { RestApiResponse } from './types'

export interface Stock {
  id: number
  goodsId?: number
  goodsName?: string
  goodsType?: string
  unitTypeName?: string
  width?: number
  height?: number
  thickness?: number
  weightPerSqm?: number
  /** Ombordagi jami vazn (kg): kvm × weightPerSqm */
  weight?: number
  warehouseId?: number
  warehouseName?: string
  count?: number
  pieceCount?: number
  kvm?: number
  priceCost?: number | null
  totalCost?: number | null
  currency?: string | null
  exchangeRate?: number | null
  foreignUnitCost?: number | null
  /** Import boj/yo‘l ulushi, 1 birlik so‘mda. */
  importUnitCost?: number | null
  priceSelling?: number | null
  sellingCurrency?: string | null
  sellingBase?: number | null
  status?: string
}

export interface StockTransferPayload {
  goodsId: number
  fromWarehouseId: number
  toWarehouseId: number
  count: number
  comment?: string
}

export interface StockTransfer {
  id: number
  goodsId?: number
  goodsName?: string
  fromWarehouseId?: number
  fromWarehouseName?: string
  toWarehouseId?: number
  toWarehouseName?: string
  fromFilialId?: number | null
  fromFilialName?: string | null
  toFilialId?: number | null
  toFilialName?: string | null
  toGoodsId?: number | null
  toGoodsName?: string | null
  direction?: 'INTERNAL' | 'OUTGOING' | 'INCOMING'
  movement?: 'TRANSFER' | 'RETURN'
  returned?: boolean
  returnOfId?: number | null
  count?: number
  pieceCount?: number | null
  comment?: string
  status?: string
  createdAt?: string
  createdUsername?: string
}

export interface TransferTargetWarehouse {
  id: number
  name: string
  filialId?: number | null
  filialName?: string | null
}

export function fetchTransferTargetWarehouses() {
  return apiRequest<RestApiResponse<TransferTargetWarehouse[]>>('/api/stock-transfers/target-warehouses')
}

export function fetchStocks() {
  return apiRequest<RestApiResponse<Stock[]>>('/api/stocks')
}

export function deleteStock(id: number) {
  return apiRequest<RestApiResponse<null>>(`/api/stocks/delete/${id}`, { method: 'DELETE' })
}

export function fetchStockTransfers() {
  return apiRequest<RestApiResponse<StockTransfer[]>>('/api/stock-transfers')
}

export function createStockTransfer(payload: StockTransferPayload) {
  return apiRequest<RestApiResponse<StockTransfer>>('/api/stock-transfers', {
    method: 'POST',
    body: payload,
  })
}

export function returnStockTransfer(id: number) {
  return apiRequest<RestApiResponse<StockTransfer>>(`/api/stock-transfers/${id}/return`, {
    method: 'POST',
  })
}

export function fetchStocksByWarehouse(warehouseId: number) {
  return apiRequest<RestApiResponse<Stock[]>>(`/api/stocks/by-warehouse/${warehouseId}`)
}

export function fetchStocksByGoods(goodsId: number) {
  return apiRequest<RestApiResponse<Stock[]>>(`/api/stocks/by-goods/${goodsId}`)
}

export type StockHistoryStatus = 'IN' | 'OUT'

export interface StockHistory {
  id: number
  goodsId?: number
  goodsName?: string
  warehouseId?: number
  warehouseName?: string
  count?: number
  /** API: IN = kirim, OUT = chiqish */
  stockStatus?: StockHistoryStatus | string
  type?: string
  movementType?: string
  balanceAfter?: number
  comment?: string
  warehouseOrderId?: number | null
  saleOrderId?: number | null
  createdAt?: string
  createdUsername?: string
}

export function fetchStockHistories() {
  return apiRequest<RestApiResponse<StockHistory[]>>('/api/stock-histories')
}

export function fetchStockHistoriesByWarehouse(warehouseId: number) {
  return apiRequest<RestApiResponse<StockHistory[]>>(
    `/api/stock-histories/by-warehouse/${warehouseId}`,
  )
}

export function fetchStockHistoriesByGoods(goodsId: number) {
  return apiRequest<RestApiResponse<StockHistory[]>>(`/api/stock-histories/by-goods/${goodsId}`)
}
