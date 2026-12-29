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
/** Field mắt của request → khoá EYE_FIELDS của form. */
const EYE: Record<string, keyof typeof EYE_FIELDS> = {
  quantity: 'quantity', sph: 'sph', cyl: 'cyl', axis: 'axis', addPower: 'addPower', pdFar: 'pdFar', pdNear: 'pdNear', decentration: 'decentration',
  base: 'base', dia: 'dia', prism: 'prism', prismBaseIn: 'prismBaseIn', prismBaseOut: 'prismBaseOut', prismBaseUp: 'prismBaseUp', prismBaseDown: 'prismBaseDown',
  // Kiểm tra @AssertTrue của OrderEyeRequest (BE báo theo tên thuộc tính): gắn vào ô người dùng cần sửa.
  powerStepValid: 'sph', // SPH, CYL, ADD theo bước 0.25: câu báo nêu cả ba, hiện ở ô SPH.
  axisValid: 'axis', // AXIS bắt buộc khi CYL khác 0 (và để trống khi CYL = 0).
  pdStepValid: 'pdFar', // PD theo bước 0.5: hiện ở ô PD xa.
  prismBaseEntered: 'prismBaseIn', // Có Prism thì phải nhập ít nhất một cột đáy: hiện ở cột đáy đầu tiên.
  prismEntered: 'prism', // Có cột đáy thì phải nhập Prism.
  opposingPrismBaseValid: 'prismBaseIn', // Không nhập cùng lúc In/Out hoặc Up/Down.
}

/**
 * `eyeSides[i]`: các mắt của request item i theo thứ tự đã gửi (orderMapper.sentItemEyes). Bỏ trống thì coi như gửi R rồi L.
 */
export function mapServerOrderErrors(errors: FieldViolation[], itemIndexes: number[], eyeSides?: ('R' | 'L')[][]): ServerOrderErrors {
  const result: ServerOrderErrors = { header: {}, items: {}, other: [] }
  const put = (line: number, key: string, message: string) => { (result.items[line] ??= {})[key] ??= message }
  for (const { field, message } of errors) {
    if (field === 'branchId') { result.branch ??= message; continue }
    if (HEADER[field]) { result.header[HEADER[field]] ??= message; continue }
    const eye = /^items\[(\d+)]\.eyes\[(\d+)]\.(\w+)$/.exec(field)
    const item = /^items\[(\d+)]\.(\w+)$/.exec(field)
    const line = eye ?? item ? itemIndexes[Number((eye ?? item)![1])] : undefined
    // Mắt lấy theo side đã gửi: đơn chỉ có mắt trái thì eyes[0] là mắt L.
    const side = eye ? (eyeSides?.[Number(eye[1])] ?? ['R', 'L'])[Number(eye[2])] : undefined
    if (eye && line !== undefined && side && EYE[eye[3]]) { put(line, `${side.toLowerCase()}_${EYE_FIELDS[EYE[eye[3]]]}`, message); continue }
    if (item && line !== undefined && ITEM[item[2]]) { put(line, ITEM[item[2]], message); continue }
    result.other.push(message)
  }
  return result
}
