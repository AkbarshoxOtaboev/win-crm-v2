import { apiRequest } from './http'
import type { PageResponse, RestApiResponse, SpringPage } from './types'
import type { CurrencyCode } from '@/utils/currency'

export interface Payment {
  id: number
  clientId?: number
  clientFullName?: string
  userId?: number
  userFullName?: string
  saleOrderId?: number
  orderNumber?: string | null
  paymentTypeId?: number
  paymentTypeName?: string
  /** Kassaga tushgan summa - to'lov turi valyutasida. */
  paymentAmount?: number
  currency?: CurrencyCode
  /** Qaysi valyutadagi qarz yopiladi (buyurtma bo'lsa uning valyutasi). */
  debtCurrency?: CurrencyCode
  exchangeRate?: number
  /** Qarzdan yopilgan summa - debtCurrency'da. */
  appliedAmount?: number
  paymentDate?: string
  comment?: string
  status?: string
  /** Qaytarilgan asl to'lov. */
  refundOfId?: number | null
}

export interface PaymentPayload {
  clientId: number
  userId: number
  paymentTypeId: number
  /** To'lov turi valyutasidagi summa. */
  paymentAmount: number
  paymentDate: string
  saleOrderId?: number | null
  comment?: string
  debtCurrency?: CurrencyCode
  exchangeRate?: number
}

export interface PaymentAllocationPayload {
  clientId: number
  paymentIds: number[]
  allocations: { saleOrderId: number; amount: number }[]
}

export function allocatePayments(payload: PaymentAllocationPayload) {
  return apiRequest<RestApiResponse<Payment[]>>('/api/payments/allocate', {
    method: 'POST',
    body: payload,
  })
}

export function unallocatePayment(id: number) {
  return apiRequest<RestApiResponse<Payment>>(`/api/payments/${id}/unallocate`, { method: 'POST' })
}

export function refundPayment(id: number) {
  return apiRequest<RestApiResponse<Payment>>(`/api/payments/${id}/refund`, { method: 'POST' })
}

export interface PaymentType {
  id: number
  name: string
  icon?: string | null
  currency?: CurrencyCode
  status?: string
}

export interface PaymentFilters {
  clientId?: number
  paymentTypeId?: number
  fromDate?: string
  toDate?: string
}

export function fetchPayments(page = 0, size = 50, filters: PaymentFilters = {}) {
  const params = new URLSearchParams({ page: String(page), size: String(size) })
  if (filters.clientId) params.set('clientId', String(filters.clientId))
  if (filters.paymentTypeId) params.set('paymentTypeId', String(filters.paymentTypeId))
  if (filters.fromDate) params.set('fromDate', filters.fromDate)
  if (filters.toDate) params.set('toDate', filters.toDate)
  return apiRequest<RestApiResponse<PageResponse<Payment>>>(`/api/payments?${params}`)
}

export function createPayment(payload: PaymentPayload) {
  return apiRequest<RestApiResponse<Payment>>('/api/payments/create', {
    method: 'POST',
    body: payload,
  })
}

export function updatePayment(id: number, payload: PaymentPayload) {
  return apiRequest<RestApiResponse<Payment>>(`/api/payments/update/${id}`, {
    method: 'PUT',
    body: payload,
  })
}

export function deletePayment(id: number) {
  return apiRequest<RestApiResponse<null>>(`/api/payments/delete/${id}`, {
    method: 'DELETE',
  })
}

export function fetchPaymentTypes() {
  return apiRequest<RestApiResponse<SpringPage<PaymentType>>>(
    '/api/payment-types?page=0&size=100',
  )
}

export function createPaymentType(name: string, icon?: string, currency?: CurrencyCode) {
  return apiRequest<RestApiResponse<PaymentType>>('/api/payment-types/create', {
    method: 'POST',
    body: { name, icon, currency },
  })
}

export function updatePaymentType(id: number, name: string, icon?: string, currency?: CurrencyCode) {
  return apiRequest<RestApiResponse<PaymentType>>(`/api/payment-types/update/${id}`, {
    method: 'PUT',
    body: { name, icon, currency },
  })
}

export function deletePaymentType(id: number) {
  return apiRequest<RestApiResponse<null>>(`/api/payment-types/delete/${id}`, {
    method: 'DELETE',
  })
}

export function fetchPaymentsByClient(clientId: number, page = 0, size = 50) {
  return apiRequest<RestApiResponse<PageResponse<Payment>>>(
    `/api/payments/client/${clientId}?page=${page}&size=${size}&sort=id,asc`,
  )
}

export function fetchPaymentsBySaleOrder(saleOrderId: number, page = 0, size = 50) {
  return apiRequest<RestApiResponse<PageResponse<Payment>>>(
    `/api/payments/sale-order/${saleOrderId}?page=${page}&size=${size}`,
  )
}
