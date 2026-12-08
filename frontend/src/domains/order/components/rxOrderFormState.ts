import type { AdditionalServiceResponse, EyeSide, FrameType, LensCatalogItem, OrderEye, PrismBase, RxOrderResponse, SaveRxOrderRequest, BusinessPriceMode, TintType } from '@/types/order'
import { choiceOf, emptyEye, type EyeInput, type LensChoice } from '../constants/rxOrderRules'
import { GIFT_ORDER_ENABLED, pairTypeOf } from '@/constants/orderRules'

/** Frame inputs as typed (PENDING BE: see OrderFrame). */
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
  /** rx_order.is_urgent. */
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
  /** Sales only (GBR-CM-15): price mode, discount % (PERCENT) or order total after discount (AMOUNT). */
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
    // BE stores one base direction: the first base column with a number (B.I, B.O, B.U, B.D).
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

/** Form → request body. Items without a decided lens are left out (a draft may be incomplete). */
/** `salesDealerId`: order placed by a Sales for that dealer; adds the dealer and the business discount (UC-DE-01 flow 1.1). */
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

/** Draft → form (UC-DE-01 flow 10.1: the user continues a saved draft). */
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
    netAmount: order.businessPriceMode === 'AMOUNT' && order.total != null ? String(order.total) : '',
  }
}

/** A draft kept from when gift orders were offered: the same price 0 as a net amount, so the price field is never empty. */
export const withoutHiddenGift = (form: FormState): FormState =>
  form.businessMode === 'GIFT' && !GIFT_ORDER_ENABLED ? { ...form, businessMode: 'AMOUNT', netAmount: '0' } : form

/**
 * Services of the form split by where the submission carries them (BE develop 090af1ce): price unit ORDER (charged once per
 * order, e.g. urgent fee) → orderServiceIds; PAIR / PIECE → the lens line. An id missing from the catalogue stays on the line,
 * where the server answers as before.
 */
export function splitServiceIds(ids: readonly number[], services: readonly Pick<AdditionalServiceResponse, 'id' | 'priceUnit'>[]) {
  const orderLevel = new Set(services.filter(service => service.priceUnit === 'ORDER').map(service => service.id))
  return { lineServiceIds: ids.filter(id => !orderLevel.has(id)), orderServiceIds: ids.filter(id => orderLevel.has(id)) }
}

/** Lens count of one eye as the server reads it: empty = 1 (same rule as the request). */
const eyeCount = (quantity: string) => (quantity.trim() === '' ? 1 : Number(quantity) || 0)

/**
 * Retail lens amount of one form line, priced like the server (RxOrderServiceImpl.buildItems / priceItem, DR-06): as many
 * pairs as min(R, L) at the pair price, the extra lenses of one eye at the piece price.
 */
export function lensRetailAmount(lens: Pick<LensCatalogItem, 'unitPricePair' | 'unitPriceSingle'> | undefined, quantities: { R: string; L: string }): number {
  if (!lens) return 0
  const right = eyeCount(quantities.R), left = eyeCount(quantities.L)
  const pairs = Math.min(right, left)
  return pairs * (lens.unitPricePair ?? 0) + (right + left - 2 * pairs) * (lens.unitPriceSingle ?? 0)
}
