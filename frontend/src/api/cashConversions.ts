import { apiRequest } from './http'
import type { RestApiResponse } from './types'
import type { CurrencyCode } from '@/utils/currency'
import type { CashSource } from './expenses'

export interface CashConversion {
  id: number
  fromPaymentTypeId: number
  fromPaymentTypeName?: string | null
  toPaymentTypeId: number
  toPaymentTypeName?: string | null
  fromAmount: number
  toAmount: number
  fromCurrency: CurrencyCode
  toCurrency: CurrencyCode
  exchangeRate?: number | null
  reason: string
  conversionDate: string
  createdById?: number | null
  createdByName?: string | null
  cashSource?: CashSource
  createdAt?: string
}

export interface CashConversionPayload {
  fromPaymentTypeId: number
  toPaymentTypeId: number
  fromAmount: number
  toAmount?: number
  exchangeRate?: number
  reason: string
  conversionDate: string
  cashSource?: CashSource
}

export function fetchCashConversions(params: { startDate: string; endDate: string }) {
  const q = new URLSearchParams({
    startDate: params.startDate,
    endDate: params.endDate,
  })
  return apiRequest<RestApiResponse<CashConversion[]>>(`/api/cash-conversions?${q}`)
}

export function createCashConversion(payload: CashConversionPayload) {
  return apiRequest<RestApiResponse<CashConversion>>('/api/cash-conversions/create', {
    method: 'POST',
    body: payload,
  })
}
