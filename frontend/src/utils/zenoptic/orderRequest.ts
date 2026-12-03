import type { AdditionalServiceResponse, LensCatalogItem, OrderItemRequest, SaveRxOrderRequest } from '@/types/order'
import { getVietnamToday } from './dateOnly.mjs'

/** Map the existing IPOMS DTO to the reference form; this adds no HTTP endpoint. */
export function requestReference(
  body: SaveRxOrderRequest,
  item: OrderItemRequest,
  lens: LensCatalogItem | undefined,
  services: AdditionalServiceResponse[],
  context: { dealerName: string; taxCode: string | null; dealerCode: string; salesName?: string | null },
): Record<string, unknown> {
  const power = (n: number | null) => (n == null ? '' : n === 0 ? '0' : `${n > 0 ? '+' : ''}${n.toFixed(2)}`)
  const tintNames: Record<string, string> = {
    SOLID: '1 Màu (Solid)',
    GRADIENT: '2 Màu (Gradient)',
    SAMPLE: 'Theo mẫu màu gửi về nhà máy',
    PHOTO: 'Theo ảnh chụp qua nhóm đặt hàng',
  }
  const data: Record<string, unknown> = {
    catalog_mode: true,
    catalog_snapshot: lens ? { retail_pair_price: lens.unitPricePair, retail_unit_price: lens.unitPriceSingle } : null,
    business_price_mode: 'percent',
    discount_percent: 60,
    store_name: context.dealerName,
    customer_name: body.customerName,
    customer_phone: body.contactPhone,
    tax_code: context.taxCode,
    agent_code: context.dealerCode,
    business_staff: context.salesName ?? '',
    sales_staff: body.storeStaffName,
    order_date: getVietnamToday(),
    delivery_date: body.expectedDate,
    lens_type: lens?.lensTypeName ?? '',
    lens_design: lens?.designName ?? '',
    index_value: lens?.refractiveIndexLabel ?? String(lens?.refractiveIndex ?? ''),
    material: lens?.materialName ?? '',
    photochromic_feature: /light adapt|a-spin|active spin|trans|photochromic/i.test(lens?.polarxName ?? '') ? lens?.polarxName : '',
    additional_services: services
      .filter(service => body.additionalServiceIds.includes(service.id))
      .map(service => service.referenceName ?? service.serviceName),
    tinting_type: tintNames[item.tint?.type ?? ''] ?? '',
    tinting_density: item.tint?.density ?? '',
    tinting_color_code: item.tint?.color ?? '',
    mirror_coating_color: body.mirrorColor ?? '',
    service_code: body.serviceCode ?? '',
  }
  for (const side of ['R', 'L'] as const) {
    const eye = item.eyes.find(eye => eye.side === side)
    const prefix = side.toLowerCase()
    const fields = {
      sph: eye ? power(eye.sph) : '',
      cyl: eye ? power(eye.cyl) : '',
      axis: eye?.axis ?? '',
      add: eye ? power(eye.addPower) : '',
      pd_far: eye?.pdFar ?? '',
      pd_near: eye?.pdNear ?? '',
      decentration: eye?.decentration ?? '',
      base_curve: eye?.base ?? '',
      dia: eye?.dia ?? '',
      qty: eye?.quantity ?? 0,
      prism: eye?.prism ?? '',
      bi: eye?.prismBaseIn ?? '',
      bo: eye?.prismBaseOut ?? '',
      bu: eye?.prismBaseUp ?? '',
      bd: eye?.prismBaseDown ?? '',
    }
    for (const [key, value] of Object.entries(fields)) data[`${prefix}_${key}`] = value
  }
  const frame = item.frame
  Object.assign(data, {
    frame_a: frame?.a ?? '',
    frame_b: frame?.b ?? '',
    frame_c: frame?.c ?? '',
    frame_d: frame?.d ?? '',
    fh_r: frame?.fhR ?? '',
    fh_l: frame?.fhL ?? '',
    bvd: frame?.bvd ?? '',
    panto: frame?.pantoscopicTilt ?? '',
    ztilt: frame?.zTilt ?? '',
  })
  return data
}
