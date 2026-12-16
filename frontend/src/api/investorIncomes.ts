import { apiRequest } from './http'
import type { RestApiResponse } from './types'
import type { CurrencyCode } from '@/utils/currency'

export interface InvestorIncome {
  id: number
  investorName: string
  incomeDate: string
  amount: number
  releasedAmount?: number
  remainingAmount?: number
  paymentTypeId?: number | null
  paymentTypeName?: string | null
  currency?: CurrencyCode
  exchangeRate?: number | null
  note?: string | null
  status?: string
  createdAt?: string
}

export interface InvestorIncomePayload {
  investorName: string
  incomeDate: string
  amount: number
  paymentTypeId: number
  note?: string
}

export function fetchInvestorIncomes(params: { startDate: string; endDate: string }) {
  const q = new URLSearchParams({
    startDate: params.startDate,
    endDate: params.endDate,
  })
  return apiRequest<RestApiResponse<InvestorIncome[]>>(`/api/investor-incomes?${q}`)
}

export function createInvestorIncome(payload: InvestorIncomePayload) {
  return apiRequest<RestApiResponse<InvestorIncome>>('/api/investor-incomes/create', {
    method: 'POST',
    body: payload,
  })
}

export function deleteInvestorIncome(id: number) {
  return apiRequest<RestApiResponse<null>>(`/api/investor-incomes/delete/${id}`, {
    method: 'DELETE',
  })
}
