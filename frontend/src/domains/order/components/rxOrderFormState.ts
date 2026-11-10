import type { EyeSide, FrameType, LensCatalogItem, OrderEye, PrismBase, RxOrderResponse, SaveRxOrderRequest } from '@/types/order'
import { choiceOf, emptyEye, OVER_SPEC_NOTE, type EyeInput, type LensChoice } from '../constants/rxOrderRules'

/** Frame inputs as typed (PENDING BE: see OrderFrame). */
export const FRAME_FIELDS = ['a', 'b', 'c', 'd', 'fhR', 'fhL', 'bvd', 'pantoscopicTilt', 'zTilt'] as const
export type FrameField = (typeof FRAME_FIELDS)[number]

export interface ItemState {
  key: number
  choice: LensChoice
  eyes: Record<EyeSide, EyeInput>
  frameType: FrameType | ''
  frame: Record<FrameField, string>
  tintColor: string
  tintDensity: string
}

export interface FormState {
  branchId: string
  customerName: string
  storeStaffName: string
  priorityId: string
  expectedDate: string
  note: string
  items: ItemState[]
  serviceIds: number[]
  photoNames: string[]
}

let nextKey = 1
const emptyFrame = () => Object.fromEntries(FRAME_FIELDS.map(field => [field, ''])) as Record<FrameField, string>
export const emptyItem = (): ItemState => ({ key: nextKey++, choice: {}, eyes: { R: emptyEye(), L: emptyEye() }, frameType: '', frame: emptyFrame(), tintColor: '', tintDensity: '' })

export function emptyForm(branchId: number | null): FormState {
  return { branchId: branchId == null ? '' : String(branchId), customerName: '', storeStaffName: '', priorityId: '', expectedDate: '', note: '', items: [emptyItem()], serviceIds: [], photoNames: [] }
}

const num = (text: string) => text.trim() === '' ? null : Number(text)
const text = (value: number | null | undefined, signed = false) => value == null ? '' : signed && value !== 0 ? `${value > 0 ? '+' : ''}${value.toFixed(2)}` : String(value)

function eyeRequest(side: EyeSide, eye: EyeInput): OrderEye {
  return {
    side, sph: num(eye.sph), cyl: num(eye.cyl), axis: num(eye.axis), addPower: num(eye.addPower), pdFar: num(eye.pdFar), pdNear: num(eye.pdNear),
    decentration: num(eye.decentration), base: num(eye.base), dia: num(eye.dia), prism: num(eye.prism),
    prismBase: (eye.prismBase || null) as PrismBase | null, quantity: Number(eye.quantity || 0),
  }
}

function eyeInput(eye: OrderEye | undefined): EyeInput {
  if (!eye) return { ...emptyEye(), quantity: '0' }
  return {
    sph: text(eye.sph, true), cyl: text(eye.cyl, true), axis: text(eye.axis), addPower: text(eye.addPower, true), pdFar: text(eye.pdFar),
    pdNear: text(eye.pdNear), decentration: text(eye.decentration), base: text(eye.base), dia: text(eye.dia), prism: text(eye.prism),
    prismBase: eye.prismBase ?? '', quantity: String(eye.quantity),
  }
}

/** Form → request body. Items without a decided lens are left out (a draft may be incomplete). */
export function toRequest(form: FormState, lensOf: (item: ItemState) => LensCatalogItem | undefined, overSpec: boolean): SaveRxOrderRequest {
  const note = overSpec && !form.note.includes(OVER_SPEC_NOTE) ? [OVER_SPEC_NOTE, form.note.trim()].filter(Boolean).join('\n') : form.note.trim()
  return {
    branchId: form.branchId ? Number(form.branchId) : null,
    customerName: form.customerName.trim(), storeStaffName: form.storeStaffName.trim(),
    priorityId: form.priorityId ? Number(form.priorityId) : null, expectedDate: form.expectedDate || null, note,
    items: form.items.flatMap(item => {
      const lens = lensOf(item)
      if (!lens) return []
      const frameValues = FRAME_FIELDS.map(field => num(item.frame[field]))
      const hasFrame = !!item.frameType || frameValues.some(value => value != null)
      return [{
        lensId: lens.id, eyes: [eyeRequest('R', item.eyes.R), eyeRequest('L', item.eyes.L)],
        frame: hasFrame ? { frameType: item.frameType || null, ...Object.fromEntries(FRAME_FIELDS.map((field, index) => [field, frameValues[index]])) } as SaveRxOrderRequest['items'][number]['frame'] : null,
        tint: item.tintColor && !lens.polarxName ? { color: item.tintColor, density: num(item.tintDensity) } : null,
      }]
    }),
    additionalServiceIds: form.serviceIds, photoNames: form.photoNames,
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
      frameType: frame?.frameType ?? '',
      frame: Object.fromEntries(FRAME_FIELDS.map(field => [field, frame?.[field] == null ? '' : String(frame[field])])) as Record<FrameField, string>,
      tintColor: item.tint?.color ?? '', tintDensity: item.tint?.density == null ? '' : String(item.tint.density),
    }
  })
  return {
    branchId: order.branchId == null ? '' : String(order.branchId), customerName: order.customerName, storeStaffName: order.storeStaffName,
    priorityId: order.priorityId == null ? '' : String(order.priorityId), expectedDate: order.expectedDate ?? '',
    note: order.note.replace(OVER_SPEC_NOTE, '').trim(), items: items.length ? items : [emptyItem()],
    serviceIds: order.additionalServices.map(service => service.additionalServiceId), photoNames: order.photoNames,
  }
}
