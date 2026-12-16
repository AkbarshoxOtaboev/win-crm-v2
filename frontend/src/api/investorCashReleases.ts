import { apiRequest } from './http'
import type { RestApiResponse } from './types'
import type { CurrencyCode } from '@/utils/currency'
import type { CashSource } from './expenses'

export interface InvestorCashRelease {
  id: number
  investorIncomeId: number
  investorName?: string | null
  paymentTypeId?: number | null
  paymentTypeName?: string | null
  amount: number
  currency?: CurrencyCode
  targetCashSource: 'OPERATIONAL' | 'VAULT'
  releaseDate: string
  note?: string | null
  createdById?: number | null
  createdByName?: string | null
  createdAt?: string
}

export interface InvestorCashReleasePayload {
  investorIncomeId: number
  amount: number
  targetCashSource: Extract<CashSource, 'OPERATIONAL' | 'VAULT'>
  releaseDate: string
  note?: string
}

export function fetchInvestorCashReleases(params: { startDate: string; endDate: string }) {
  const q = new URLSearchParams({
    startDate: params.startDate,
    endDate: params.endDate,
  })
  return apiRequest<RestApiResponse<InvestorCashRelease[]>>(`/api/investor-cash-releases?${q}`)
}

export function createInvestorCashRelease(payload: InvestorCashReleasePayload) {
  return apiRequest<RestApiResponse<InvestorCashRelease>>('/api/investor-cash-releases/create', {
    method: 'POST',
    body: payload,
  })
}
