import type { LensCatalogItem } from '@/types/order'

/** Chọn cấu hình tròng theo tầng. Phần kiểm tra dùng chung với utils/zenoptic/orderValidation.mjs. */

export type RxField = 'sph' | 'cyl' | 'axis' | 'addPower' | 'pdFar' | 'pdNear' | 'decentration' | 'base' | 'dia' | 'prism' | 'quantity' | 'prismBaseIn' | 'prismBaseOut' | 'prismBaseUp' | 'prismBaseDown'
/** Thông số mắt giữ dạng chuỗi như người dùng gõ, để phân biệt "-2.25" với "-2.2" (GBR-CM-13). */
export type EyeInput = Record<RxField, string> & { prismBase: string }
export const emptyEye = (): EyeInput => ({ sph: '', cyl: '', axis: '', addPower: '', pdFar: '', pdNear: '', decentration: '', base: '', dia: '', prism: '', prismBase: '', prismBaseIn: '', prismBaseOut: '', prismBaseUp: '', prismBaseDown: '', quantity: '1' })

// ---- Chọn tròng theo tầng (GBR-CM-14): mỗi tầng chỉ hiện giá trị hợp lệ với các lựa chọn ở tầng trước ----------------

export type LensLevel = 'materialName' | 'refractiveIndex' | 'lensTypeName' | 'designName' | 'visualPriorityName' | 'coatingName' | 'polarxName' | 'colorName'
export const LENS_LEVELS: readonly LensLevel[] = ['lensTypeName', 'designName', 'visualPriorityName', 'refractiveIndex', 'materialName', 'coatingName', 'polarxName', 'colorName']
/** Giá trị đã chọn ở từng tầng; "" nghĩa là "không có" (vd không có tính năng đổi màu). */
export type LensChoice = Partial<Record<LensLevel, string>>
const valueOf = (lens: LensCatalogItem, level: LensLevel) => level === 'refractiveIndex' ? lens.refractiveIndexLabel ?? String(lens.refractiveIndex) : lens[level] == null ? '' : String(lens[level])

/** Các tròng khớp lựa chọn của mọi tầng trước `upTo` (bỏ trống = xét tất cả các tầng). */
export function matchingLenses(lenses: LensCatalogItem[], choice: LensChoice, upTo = LENS_LEVELS.length): LensCatalogItem[] {
  return lenses.filter(lens => LENS_LEVELS.slice(0, upTo).every(level => choice[level] === undefined || valueOf(lens, level) === choice[level]))
}

/** Các lựa chọn của một tầng, dựa trên lựa chọn ở các tầng trước. Tầng chỉ có lựa chọn "không có" thì form bỏ qua. */
export function levelOptions(lenses: LensCatalogItem[], choice: LensChoice, level: LensLevel): string[] {
  const index = LENS_LEVELS.indexOf(level)
  return [...new Set(matchingLenses(lenses, choice, index).map(lens => valueOf(lens, level)))]
}

/**
 * Bỏ các lựa chọn không còn hợp lệ khi một tầng trước bị đổi, và tự điền tầng chỉ có một lựa chọn.
 * Trả về lựa chọn đã làm sạch, kèm tròng tìm được khi mọi tầng đã chọn xong.
 */
export function resolveLens(lenses: LensCatalogItem[], input: LensChoice): { choice: LensChoice; lens: LensCatalogItem | undefined } {
  const choice: LensChoice = {}
  for (const level of LENS_LEVELS) {
    const options = levelOptions(lenses, choice, level)
    const wanted = input[level]
    if (Object.hasOwn(input, level) && wanted === undefined) { choice[level] = undefined; break }
    if (wanted !== undefined && options.includes(wanted)) choice[level] = wanted
    else if (options.length === 1) choice[level] = options[0]
    else break
  }
  const decided = LENS_LEVELS.every(level => choice[level] !== undefined)
  const found = decided ? matchingLenses(lenses, choice) : []
  return { choice, lens: found.length === 1 ? found[0] : undefined }
}

/**
 * GBR-SA-01: tròng thành phẩm không có phôi trong bảng quy đổi hiện hành vẫn hiện trên form với nhãn "Mặt hàng này không
 * kinh doanh" và không gửi được. Cùng luật với server kiểm tra khi gửi đơn (NO_BLANK của GET /lens-products).
 */
export const lensNotAvailable = (lens: Pick<LensCatalogItem, 'notAvailable'> | undefined) => !!lens?.notAvailable
/** True khi có dòng tròng không có sẵn: chặn gửi đơn cho đến khi chọn tròng khác. */
export const anyLensNotAvailable = (lenses: LensCatalogItem[], items: readonly { choice: LensChoice }[]) =>
  items.some(item => lensNotAvailable(resolveLens(lenses, item.choice).lens))

/** Lựa chọn các tầng ứng đúng với tròng này (dùng khi mở lại đơn nháp). */
export const choiceOf = (lens: LensCatalogItem): LensChoice => Object.fromEntries(LENS_LEVELS.map(level => [level, valueOf(lens, level)]))

/** Chỉ tròng đa tròng (progressive) mới có corridor; nhận cả tên tiếng Việt trong danh mục. */
export const supportsCorridor = (lens: LensCatalogItem | undefined) => !!lens && /progressive|đa tròng/i.test(lens.lensTypeName)
