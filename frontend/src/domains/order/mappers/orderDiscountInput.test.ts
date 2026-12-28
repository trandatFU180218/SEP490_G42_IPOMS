import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import type { RxOrderDetailDto } from '@/types/api/order'
import { fromOrder } from '../components/rxOrderFormState'
import { fromDetailDto } from './orderMapper'

/** Chi tiết đơn tối thiểu theo GET /rx-orders/{id}; phần giá do từng test truyền vào. */
const detail = (prices: Partial<RxOrderDetailDto>) =>
  ({ id: 1, items: [], additionalServices: [], retailTotal: 2_000_000, ...prices }) as unknown as RxOrderDetailDto

/** Mở lại đơn bị trả về: chi tiết đơn → form (không cần danh mục tròng vì đơn không có dòng tròng). */
const reopen = (prices: Partial<RxOrderDetailDto>) => fromOrder(fromDetailDto(detail(prices)), [])

describe('mở lại đơn bị trả về theo discountInput / netAmount của BE', () => {
  it('đọc discountInput và netAmount từ chi tiết đơn', () => {
    const order = fromDetailDto(detail({ discountInput: 'AMOUNT', discountPercent: 26.32, netAmount: 1_400_000, total: 1_450_000 }))
    assert.equal(order.businessPriceMode, 'AMOUNT')
    assert.equal(order.netAmount, 1_400_000)
  })

  it('AMOUNT: mở form dạng số tiền với netAmount, không lấy total (total đã cộng phí theo đơn)', () => {
    // Sales nhập 1.400.000; phí gấp 50.000 là phí theo đơn nên total = 1.450.000.
    const form = reopen({ discountInput: 'AMOUNT', discountPercent: 26.32, netAmount: 1_400_000, total: 1_450_000 })
    assert.equal(form.businessMode, 'AMOUNT')
    assert.equal(form.netAmount, '1400000')
    assert.equal(form.discountPercent, '')
  })

  it('PERCENT: giữ % chiết khấu như cũ, ô số tiền để trống', () => {
    const form = reopen({ discountInput: 'PERCENT', discountPercent: 30, netAmount: null, total: 1_400_000 })
    assert.equal(form.businessMode, 'PERCENT')
    assert.equal(form.discountPercent, '30')
    assert.equal(form.netAmount, '')
  })

  it('tài khoản đại lý / chi nhánh (BE ẩn giá): mặc định PERCENT, không có số tiền', () => {
    const form = reopen({ discountInput: null, discountPercent: null, netAmount: null, total: null })
    assert.equal(form.businessMode, 'PERCENT')
    assert.equal(form.discountPercent, '')
    assert.equal(form.netAmount, '')
  })
})
