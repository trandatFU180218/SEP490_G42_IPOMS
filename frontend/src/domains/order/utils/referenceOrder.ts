import type { AdditionalServiceResponse, DealerContextResponse, LensCatalogItem } from '@/types/order'
import { getOrderFieldErrors } from '@/utils/zenoptic/orderValidation.mjs'
import { getVietnamToday } from '@/utils/zenoptic/dateOnly.mjs'
import { analyzeTechnicalLimits } from '@/utils/zenoptic/technicalLimits.mjs'
import { analyzeSmartThinMcomp } from '@/utils/zenoptic/smartThinMcomp.mjs'
import type { FormState, ItemState } from '../components/rxOrderFormState'
import { resolveLens } from '../constants/rxOrderRules'

export const EYE_FIELDS = { sph:'sph', cyl:'cyl', axis:'axis', addPower:'add', pdFar:'pd_far', pdNear:'pd_near', decentration:'decentration', base:'base_curve', dia:'dia', quantity:'qty', prism:'prism', prismBaseIn:'bi', prismBaseOut:'bo', prismBaseUp:'bu', prismBaseDown:'bd' } as const
export const FRAME_KEYS = { a:'frame_a', b:'frame_b', c:'frame_c', d:'frame_d', fhR:'fh_r', fhL:'fh_l', bvd:'bvd', pantoscopicTilt:'panto', zTilt:'ztilt' } as const
export const photochromic = (lens: Pick<LensCatalogItem,'polarxName'> | undefined) => /light adapt|a-spin|active spin|trans|photochromic/i.test(lens?.polarxName ?? '')
export const singleVision = (lens: LensCatalogItem | undefined) => /^(đơn tròng|single vision|sv)$/i.test(lens?.lensTypeName ?? '')
export const TINT_NAMES: Record<string,string> = { SOLID:'1 Màu (Solid)', GRADIENT:'2 Màu (Gradient)', SAMPLE:'Theo mẫu màu gửi về nhà máy', PHOTO:'Theo ảnh chụp qua nhóm đặt hàng' }

export function referenceData(form: FormState, item: ItemState, lens: LensCatalogItem | undefined, services: AdditionalServiceResponse[], dealer: DealerContextResponse): Record<string,unknown> {
  const branch = dealer.branches.find(branch => String(branch.id) === form.branchId)
  const data: Record<string,unknown> = {
    catalog_mode:true, catalog_snapshot: lens ? {retail_pair_price:lens.unitPricePair, retail_unit_price:lens.unitPriceSingle} : null,
    catalog_error:'Vui lòng chọn đủ cấu hình tròng hợp lệ trong bảng giá.',
    // Giá kinh doanh của Sales theo Report 3 (GBR-CM-15/19), đã kiểm tra trong form; bộ kiểm tra giữ giá trị mặc định trung lập.
    business_price_mode:'percent', discount_percent:60, customer_name:form.customerName,
    store_name:branch?.nameBranch ?? dealer.dealerName, agent_code:dealer.dealerCode, tax_code:dealer.taxCode,
    customer_address:form.contactAddress, customer_phone:form.contactPhone, business_staff:dealer.salesName ?? '', sales_staff:form.storeStaffName,
    order_date:getVietnamToday(), delivery_date:form.expectedDate, lens_type:lens?.lensTypeName ?? item.choice.lensTypeName ?? '',
    lens_design:lens?.designName ?? '', index_value:lens?.refractiveIndexLabel ?? String(lens?.refractiveIndex ?? ''),
    material:lens?.materialName ?? '', coating:lens?.coatingName ?? '', polar_x:lens?.polarxName ?? '',
    photochromic_feature:photochromic({polarxName:lens?.polarxName??item.choice.polarxName??null}) ? lens?.polarxName??item.choice.polarxName : '', photochromic_color:lens?.colorName ?? '',
    corridor:item.corridor, priority_vision_zone:lens?.visualPriorityName ?? '',
    additional_services:services.filter(service => form.serviceIds.includes(service.id)).map(service => service.referenceName ?? service.serviceName),
    tinting_type:TINT_NAMES[item.tintType] ?? '', tinting_density:item.tintDensity, tinting_color_code:item.tintColor,
    mirror_coating_color:form.mirrorColor, service_code:form.serviceCode,
  }
  for(const side of ['R','L'] as const) for(const [key,field] of Object.entries(EYE_FIELDS)) data[`${side.toLowerCase()}_${field}`] = item.eyes[side][key as keyof typeof EYE_FIELDS]
  for(const [key,field] of Object.entries(FRAME_KEYS)) data[field]=item.frame[key as keyof typeof FRAME_KEYS]
  return data
}

/**
 * Kiểm tra một dòng tròng theo bản tham chiếu (Zenoptic). Bỏ hai luật chỉ Zenoptic có (user 26/11: không có trong Report 3,
 * BE không kiểm tra): bắt buộc tên NV cửa hàng với tài khoản riêng của đại lý 41001, và mã dịch vụ Daisy của dịch vụ cắt kính.
 */
export function validateReference(data: Record<string,unknown>, _dealer?: DealerContextResponse) {
  const { service_code: _edgingCode, ...errors } = getOrderFieldErrors(data,{requireSalesStaff:false}) as Record<string,string>
  return errors
}

export function serviceAnalysis(form: FormState, lenses: LensCatalogItem[], services: AdditionalServiceResponse[], dealer: DealerContextResponse) {
  const rows = form.items.map(item => {
    const lens=resolveLens(lenses,item.choice).lens
    const data=referenceData(form,item,lens,services,dealer)
    return {lens,photo:photochromic({polarxName:lens?.polarxName??item.choice.polarxName??null}),data,technical:analyzeTechnicalLimits(data),smart:analyzeSmartThinMcomp(data)}
  })
  const overCount=rows.reduce((n,row)=>n+row.technical.count,0)
  const smartCount=rows.reduce((n,row)=>n+row.smart.count,0)
  const quantity=form.items.reduce((n,item)=>n+['R','L'].reduce((sum,side)=>sum+Number(item.eyes[side as 'R'|'L'].quantity || 1),0),0)
  const normalizedIds=form.serviceIds.filter(id=>{
    const service=services.find(s=>s.id===id)
    if(!service)return false
    if(service.tinting && rows.some(r=>r.photo))return false
    if(service.serviceCode==='BLUE_RELAX' && rows.some(r=>!r.photo))return false
    if(isOverLimitService(service) && !overCount)return false
    if(service.serviceCode==='SMART_MCOMP' && !smartCount)return false
    return true
  })
  if(smartCount) for(const code of ['SMART_MCOMP','OVER_LIMIT']) {
    const service=services.find(s=>code==='OVER_LIMIT'?isOverLimitService(s):s.serviceCode===code)
    if(service&&!normalizedIds.includes(service.id))normalizedIds.push(service.id)
  }
  const lines=services.filter(service=>normalizedIds.includes(service.id)).map(service=>{
    const count=isOverLimitService(service)?overCount:service.serviceCode==='SMART_MCOMP'?smartCount:service.chargeBasis==='eye'?quantity:1
    return {service,quantity:count,amount:service.retailPrice*count}
  })
  return {rows,overCount,smartCount,normalizedIds,lines,total:lines.reduce((sum,line)=>sum+line.amount,0)}
}

/** Thông báo lỗi gốc giữ nguyên câu tiếng Việt; bản tiếng Anh giữ cùng trường và cùng ràng buộc. */
export function referenceMessage(message: string | undefined, language: string): string | undefined {
  if(!message || language.startsWith('vi'))return message
  const replacements: [RegExp,string][]=[
    [/^(.+) phải trong khoảng (.+)–(.+)\.$/,'$1 must be between $2 and $3.'],
    [/^(.+) phải là số hợp lệ\.$/,'$1 must be a valid number.'],[/^(.+) phải là số nguyên\.$/,'$1 must be an integer.'],
    [/^(.+) tối đa (\d+) ký tự\.$/,'$1: maximum $2 characters.'],
    [/^SPH nhập.+$/,'SPH: enter 0/0.00, or a signed number with two decimals (e.g. -2.00).'],
    [/^CYL nhập.+$/,'CYL: enter 0/0.00, or a signed number with two decimals (e.g. -1.00).'],
    [/^ADD là bắt buộc.+$/,'ADD is required (greater than 0) for bifocal and progressive lenses.'],
    [/^ADD nhập.+$/,'ADD: enter 0/0.00 or a positive number with + and two decimals.'],
    [/^Số lượng chỉ.+$/,'Quantity must be 0, 1, 2 or 3.'],[/^Cần đặt ít nhất.+$/,'Order at least one right or left lens.'],
    [/^Điện thoại phải.+$/,'Phone: 8–20 characters, using digits, spaces, + ( ) . or -.'],
    [/^Vui lòng nhập tên NV.+$/,'Enter the name of the ordering staff member.'],
    [/^Vui lòng chọn đủ cấu hình.+$/,'Complete a valid lens configuration from the catalogue.'],
    [/^Ngày hẹn trả là.+$/,'Delivery date is required.'],[/^Ngày hẹn trả không hợp lệ.+$/,'Invalid delivery date.'],
    [/^Ngày hẹn trả không được.+$/,'Delivery date cannot be earlier than today or the order date.'],
    [/^Vui lòng nhập độ đậm.+$/,'Enter tint density for Solid or Gradient.'],[/^Vui lòng chọn màu.+$/,'Enter the tint colour for Solid or Gradient.'],
    [/^Vui lòng ghi màu tráng gương.+$/,'Enter the mirror coating colour.'],[/^Vui lòng nhập mã dịch vụ Daisy.+$/,'Enter the Daisy code for edging.'],
    [/^Đổi màu không thể.+$/,'Photochromic lenses cannot be combined with tinting.'],
    [/^Smart Thin chỉ.+$/,'Smart Thin is only available for single vision lenses.'],[/^Phủ Blue Relax chỉ.+$/,'Blue Relax coating requires photochromic lenses.'],
    [/^Có (\d+) mắt vượt giới hạn.+$/,'$1 eye(s) exceed technical limits; select the over-limit service.'],
    [/^Có (\d+) mắt vượt dải Mcomp.+$/,'$1 eye(s) exceed the Smart Thin Mcomp range; select the surcharge.'],
    [/^Chỉ được chọn dịch vụ Đánh vượt.+$/,'The over-limit service requires an eye exceeding technical limits.'],
    [/^Chỉ chọn phụ phí SMART THIN.+$/,'The Smart Thin surcharge requires Smart Thin and an out-of-range eye.'],
    [/^Mã số thuế là.+$/,'Tax code is required.'],[/^Vui lòng chọn hoặc nhập tên cửa hàng.+$/,'Select a store or branch.'],
  ]
  for(const [pattern,result] of replacements)if(pattern.test(message))return message.replace(pattern,result)
  return 'Check this value against the required format and the selected lens configuration.'
}

/** Dịch vụ đánh vượt giới hạn (GBR-CM-02, MSG-CM-06): theo cờ mandatoryOverLimit của BE; dữ liệu cũ vẫn dùng mã chữ OVER_LIMIT. */
export const isOverLimitService=(service:Pick<AdditionalServiceResponse,'serviceCode'|'mandatoryOverLimit'>)=>!!service.mandatoryOverLimit||service.serviceCode==='OVER_LIMIT'
