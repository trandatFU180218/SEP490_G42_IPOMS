import type { AdditionalServiceResponse, EyeSide, FrameType, LensCatalogItem, OrderEye, PrismBase, RxOrderResponse, SaveRxOrderRequest, BusinessPriceMode, TintType } from '@/types/order'
import { choiceOf, emptyEye, type EyeInput, type LensChoice } from '../constants/rxOrderRules'
import { GIFT_ORDER_ENABLED, pairTypeOf } from '@/constants/orderRules'

/** Các ô thông số gọng, giữ nguyên chuỗi người dùng gõ (PENDING BE: xem OrderFrame). */
export const FRAME_FIELDS = ['a', 'b', 'c', 'd', 'fhR', 'fhL', 'bvd', 'pantoscopicTilt', 'zTilt'] as const
export type FrameField = (typeof FRAME_FIELDS)[number]

export interface ItemState {
  key: number
  choice: LensChoice
  eyes: Record<EyeSide, EyeInput>
  frameType: FrameType | ''
  frame: Record<FrameField, string>
  corridor: string
  lensShape: string
  tintType: string
  tintColor: string
  tintDensity: string
}

export interface FormState {
  branchId: string
  customerName: string
  storeStaffName: string
  /** Đơn gấp (cột rx_order.is_urgent). */
  isUrgent: boolean
  expectedDate: string
  note: string
  items: ItemState[]
  serviceIds: number[]
  photoNames: string[]
  taxCode: string
  contactAddress: string
  contactPhone: string
  serviceCode: string
  mirrorColor: string
  /** Chỉ Sales (GBR-CM-15): cách tính giá, theo % chiết khấu (PERCENT) hoặc tổng tiền đơn sau chiết khấu (AMOUNT). */
  businessMode: BusinessPriceMode
  discountPercent: string
  netAmount: string
}

let nextKey = 1
const emptyFrame = () => Object.fromEntries(FRAME_FIELDS.map(field => [field, ''])) as Record<FrameField, string>
export const emptyItem = (): ItemState => ({ key: nextKey++, choice: {}, eyes: { R: emptyEye(), L: emptyEye() }, frameType: '', frame: emptyFrame(), corridor: '', lensShape: '', tintType: '', tintColor: '', tintDensity: '' })

export function emptyForm(branchId: number | null): FormState {
  return { branchId: branchId == null ? '' : String(branchId), customerName: '', storeStaffName: '', isUrgent: false, expectedDate: '', note: '', items: [emptyItem()], serviceIds: [], photoNames: [], taxCode: '', contactAddress: '', contactPhone: '', serviceCode: '', mirrorColor: '', businessMode: 'PERCENT', discountPercent: '', netAmount: '' }
}

const num = (text: string) => text.trim() === '' ? null : Number(text)
const text = (value: number | null | undefined, signed = false) => value == null ? '' : signed && value !== 0 ? `${value > 0 ? '+' : ''}${value.toFixed(2)}` : String(value)

function eyeRequest(side: EyeSide, eye: EyeInput): OrderEye {
  if (eye.quantity.trim() !== '' && Number(eye.quantity) === 0) eye = { ...emptyEye(), quantity: '0' }
  return {
    side, prismBaseIn: num(eye.prismBaseIn), prismBaseOut: num(eye.prismBaseOut), prismBaseUp: num(eye.prismBaseUp), prismBaseDown: num(eye.prismBaseDown), sph: num(eye.sph), cyl: num(eye.cyl), axis: num(eye.axis), addPower: num(eye.addPower), pdFar: num(eye.pdFar), pdNear: num(eye.pdNear),
    decentration: num(eye.decentration), base: num(eye.base), dia: num(eye.dia), prism: Number.isFinite(Number(eye.prism)) ? num(eye.prism) : null, prismText: eye.prism,
    // BE chỉ lưu một hướng đáy prism: lấy cột đáy đầu tiên có số (B.I, B.O, B.U, B.D).
    prismBase: (eye.prismBaseIn.trim() ? 'BI' : eye.prismBaseOut.trim() ? 'BO' : eye.prismBaseUp.trim() ? 'BU' : eye.prismBaseDown.trim() ? 'BD' : null) as PrismBase | null,
    quantity: eye.quantity.trim() === '' ? 1 : Number(eye.quantity),
  }
}

function eyeInput(eye: OrderEye | undefined): EyeInput {
  if (!eye) return { ...emptyEye(), quantity: '0' }
  return {
    prismBaseIn: text(eye.prismBaseIn), prismBaseOut: text(eye.prismBaseOut), prismBaseUp: text(eye.prismBaseUp), prismBaseDown: text(eye.prismBaseDown), sph: text(eye.sph, true), cyl: text(eye.cyl, true), axis: text(eye.axis), addPower: text(eye.addPower, true), pdFar: text(eye.pdFar),
    pdNear: text(eye.pdNear), decentration: text(eye.decentration), base: text(eye.base), dia: text(eye.dia), prism: eye.prismText ?? text(eye.prism),
    prismBase: eye.prismBase ?? '', quantity: String(eye.quantity),
  }
}

/** Form → body gửi BE. Dòng tròng chưa chọn xong tròng thì bỏ qua (đơn nháp có thể chưa đủ). */
/** `salesDealerId`: đơn do Sales lên cho đại lý đó; thêm dealerId và chiết khấu kinh doanh (UC-DE-01 luồng 1.1). */
export function toRequest(form: FormState, lensOf: (item: ItemState) => LensCatalogItem | undefined, salesDealerId?: number, businessDiscount = true): SaveRxOrderRequest {
  const note = form.note.trim()
  const discount = form.discountPercent.trim().replace(',', '.')
  return {
    ...(salesDealerId ? { dealerId: salesDealerId, ...(businessDiscount ? {
      businessPriceMode: form.businessMode,
      discountPercent: form.businessMode === 'PERCENT' && discount ? Number(discount) : undefined,
      netAmount: form.businessMode === 'AMOUNT' && form.netAmount.trim() ? Number(form.netAmount.trim()) : undefined,
    } : {}) } : {}),
    branchId: form.branchId ? Number(form.branchId) : null,
    customerName: form.customerName.trim(), storeStaffName: form.storeStaffName.trim(),
    isUrgent: form.isUrgent, expectedDate: form.expectedDate || null, note,
    items: form.items.flatMap(item => {
      const lens = lensOf(item)
      if (!lens) return []
      const frameValues = FRAME_FIELDS.map(field => (field === 'fhR' && item.eyes.R.quantity === '0') || (field === 'fhL' && item.eyes.L.quantity === '0') ? null : num(item.frame[field]))
      const hasFrame = !!item.frameType || frameValues.some(value => value != null)
      const eyes = [eyeRequest('R', item.eyes.R), eyeRequest('L', item.eyes.L)]
      return [{
        lensId: lens.id, pairType: pairTypeOf(eyes[0].quantity, eyes[1].quantity), eyes,
        corridor: item.corridor,
        frame: hasFrame || item.lensShape ? { frameType: item.frameType || null, lensShape: item.lensShape || null, ...Object.fromEntries(FRAME_FIELDS.map((field, index) => [field, frameValues[index]])) } as SaveRxOrderRequest['items'][number]['frame'] : null,
        tint: item.tintType && !lens.polarxName ? { type: (item.tintType || 'SOLID') as TintType, color: item.tintColor, density: ['SOLID', 'GRADIENT'].includes(item.tintType) ? num(item.tintDensity) : null } : null,
      }]
    }),
    additionalServiceIds: form.serviceIds, photoNames: form.photoNames, taxCode: form.taxCode, contactAddress: form.contactAddress, contactPhone: form.contactPhone, serviceCode: form.serviceCode, mirrorColor: form.mirrorColor,
  }
}

/** Đơn (nháp / bị trả lại) → form (UC-DE-01 luồng 10.1: người dùng làm tiếp đơn nháp đã lưu). */
export function fromOrder(order: RxOrderResponse, lenses: LensCatalogItem[]): FormState {
  const items = order.items.map((item): ItemState => {
    const lens = lenses.find(entry => entry.id === item.lensId)
    const frame = item.frame
    return {
      ...emptyItem(), choice: lens ? choiceOf(lens) : {},
      eyes: { R: eyeInput(item.eyes.find(eye => eye.side === 'R')), L: eyeInput(item.eyes.find(eye => eye.side === 'L')) },
      frameType: frame?.frameType ?? '', lensShape: frame?.lensShape ?? '', corridor: item.corridor ?? '', tintType: item.tint?.type ?? (item.tint ? 'SOLID' : ''),
      frame: Object.fromEntries(FRAME_FIELDS.map(field => [field, frame?.[field] == null ? '' : String(frame[field])])) as Record<FrameField, string>,
      tintColor: item.tint?.color ?? '', tintDensity: item.tint?.density == null ? '' : String(item.tint.density),
    }
  })
  return {
    branchId: order.branchId == null ? '' : String(order.branchId), customerName: order.customerName, storeStaffName: order.storeStaffName,
    isUrgent: !!order.isUrgent, expectedDate: order.expectedDate ?? '',
    note: order.note, items: items.length ? items : [emptyItem()],
    serviceIds: order.additionalServices.map(service => service.additionalServiceId), photoNames: order.photoNames, taxCode: order.dealerTaxCode ?? '', contactAddress: order.contactAddress ?? '', contactPhone: order.contactPhone ?? '', serviceCode: order.serviceCode ?? '', mirrorColor: order.mirrorColor ?? '',
    businessMode: order.businessPriceMode ?? 'PERCENT',
    discountPercent: (order.businessPriceMode ?? 'PERCENT') === 'PERCENT' && order.discountPercent != null ? String(order.discountPercent) : '',
    // AMOUNT: lấy đúng số Sales đã nhập (netAmount), không lấy total vì total đã cộng phí theo đơn (BE cộng lại khi gửi).
    netAmount: order.businessPriceMode === 'AMOUNT' && order.netAmount != null ? String(order.netAmount) : '',
  }
}

/** Nháp cũ từ thời còn đơn tặng (GIFT): đổi thành tổng tiền 0 (AMOUNT) cho cùng giá, để ô giá không bao giờ trống. */
export const withoutHiddenGift = (form: FormState): FormState =>
  form.businessMode === 'GIFT' && !GIFT_ORDER_ENABLED ? { ...form, businessMode: 'AMOUNT', netAmount: '0' } : form

/**
 * Tách dịch vụ của form theo chỗ BE nhận (BE develop 090af1ce): đơn vị giá ORDER (tính một lần mỗi đơn, vd phí gấp)
 * → orderServiceIds; PAIR / PIECE → gắn vào dòng tròng. Id không có trong danh mục thì để ở dòng tròng, server xử lý như cũ.
 */
export function splitServiceIds(ids: readonly number[], services: readonly Pick<AdditionalServiceResponse, 'id' | 'priceUnit'>[]) {
  const orderLevel = new Set(services.filter(service => service.priceUnit === 'ORDER').map(service => service.id))
  return { lineServiceIds: ids.filter(id => !orderLevel.has(id)), orderServiceIds: ids.filter(id => orderLevel.has(id)) }
}

/** Số tròng của một mắt theo cách server đọc: để trống = 1 (cùng luật với request). */
const eyeCount = (quantity: string) => (quantity.trim() === '' ? 1 : Number(quantity) || 0)

type LensPrices = Pick<LensCatalogItem, 'unitPricePair' | 'unitPriceSingle'>

/** Số cặp và số tròng lẻ của một dòng, tách như server (RxOrderItemBuilder): cặp = min(R, L), lẻ = phần chênh lệch. */
function splitPairs(quantities: { R: string; L: string }) {
  const right = eyeCount(quantities.R), left = eyeCount(quantities.L)
  const pairs = Math.min(right, left)
  return { pairs, singles: right + left - 2 * pairs }
}

/**
 * Tiền tròng giá lẻ của một dòng trên form, tính giống server (RxOrderPricingCalculator.priceItem, DR-06):
 * số cặp = min(R, L) tính giá cặp, số tròng dư của một mắt tính giá chiếc. Thiếu giá thì tính 0 ở đây,
 * còn việc chặn gửi do lensPriceMissing lo.
 */
export function lensRetailAmount(lens: LensPrices | undefined, quantities: { R: string; L: string }): number {
  if (!lens) return 0
  const { pairs, singles } = splitPairs(quantities)
  return pairs * (lens.unitPricePair ?? 0) + singles * (lens.unitPriceSingle ?? 0)
}

/**
 * MSG-CM-21: dòng cần loại giá mà tròng chưa có. Có cặp thì cần giá cặp; R và L lệch số lượng thì cần giá chiếc.
 * Server trả 422 LENS_COMBINATION_NOT_AVAILABLE trong đúng trường hợp này, nên form chặn gửi trước.
 */
export function lensPriceMissing(lens: LensPrices | undefined, quantities: { R: string; L: string }): boolean {
  if (!lens) return false
  const { pairs, singles } = splitPairs(quantities)
  return (pairs > 0 && lens.unitPricePair == null) || (singles > 0 && lens.unitPriceSingle == null)
}
