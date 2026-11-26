import type { FieldViolation } from '@/types/api'
import { EYE_FIELDS, FRAME_KEYS } from './referenceOrder'

/**
 * BE 400 VALIDATION_FAILED of an RX order (develop PR #22: errors[] with the Bean Validation path of each field) → the keys of
 * the form (the same keys the reference validator uses), so the message shows under the field it is about. `itemIndexes[i]` is
 * the form line of request item i (lines without a lens are not sent). Fields the form has no place for are returned apart.
 */
export interface ServerOrderErrors {
  header: Record<string, string>
  items: Record<number, Record<string, string>>
  branch?: string
  other: string[]
}

const HEADER: Record<string, string> = {
  requestedDate: 'delivery_date', customerName: 'customer_name', customerPhone: 'customer_phone', contactAddress: 'customer_address',
  storeStaffName: 'sales_staff', mirrorColor: 'mirror_coating_color', discountPct: 'discount_percent', totalAmount: 'discount_percent',
}
const ITEM: Record<string, string> = {
  tintType: 'tinting_type', tintColor: 'tinting_color_code', tintDensity: 'tinting_density', mirrorColor: 'mirror_coating_color',
  frameA: FRAME_KEYS.a, frameB: FRAME_KEYS.b, frameC: FRAME_KEYS.c, frameD: FRAME_KEYS.d, bvd: FRAME_KEYS.bvd,
  pantoscopicTilt: FRAME_KEYS.pantoscopicTilt, zTilt: FRAME_KEYS.zTilt,
}
/** Request eye fields → EYE_FIELDS keys (the request sends R then L). */
const EYE: Record<string, keyof typeof EYE_FIELDS> = {
  quantity: 'quantity', sph: 'sph', cyl: 'cyl', axis: 'axis', addPower: 'addPower', pdFar: 'pdFar', pdNear: 'pdNear', decentration: 'decentration',
  base: 'base', dia: 'dia', prism: 'prism', prismBaseIn: 'prismBaseIn', prismBaseOut: 'prismBaseOut', prismBaseUp: 'prismBaseUp', prismBaseDown: 'prismBaseDown',
}

export function mapServerOrderErrors(errors: FieldViolation[], itemIndexes: number[]): ServerOrderErrors {
  const result: ServerOrderErrors = { header: {}, items: {}, other: [] }
  const put = (line: number, key: string, message: string) => { (result.items[line] ??= {})[key] ??= message }
  for (const { field, message } of errors) {
    if (field === 'branchId') { result.branch ??= message; continue }
    if (HEADER[field]) { result.header[HEADER[field]] ??= message; continue }
    const eye = /^items\[(\d+)]\.eyes\[(\d+)]\.(\w+)$/.exec(field)
    const item = /^items\[(\d+)]\.(\w+)$/.exec(field)
    const line = eye ?? item ? itemIndexes[Number((eye ?? item)![1])] : undefined
    if (eye && line !== undefined && EYE[eye[3]]) { put(line, `${eye[2] === '0' ? 'r' : 'l'}_${EYE_FIELDS[EYE[eye[3]]]}`, message); continue }
    if (item && line !== undefined && ITEM[item[2]]) { put(line, ITEM[item[2]], message); continue }
    result.other.push(message)
  }
  return result
}
