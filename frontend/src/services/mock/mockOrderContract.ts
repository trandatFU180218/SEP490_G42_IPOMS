import type {
  OrderItemDto, RxOrderDetailDto, SubmitRxOrderRequestDto, SubmitRxOrderResponseDto,
} from '@/types/api/order'
import type { BusinessPriceMode, OrderEye, OrderItemResponse, RxOrderResponse, SaveRxOrderRequest, SubmitRxOrderRequest } from '@/types/order'
import { ORDER_STATUS_ID, pairTypeOf } from '@/constants/orderRules'

/**
 * Wire contract of the RX order mock (dev:mock only): the browser talks the backend shape (RxOrderController, develop 17/11)
 * while mockRxOrder / mockProduction keep their internal shape. mockAdapter converts on the way in and out:
 * - request bodies of POST /rx-orders, PUT /rx-orders/{id}, POST /rx-orders/submit, POST /rx-orders/{id}/submit;
 * - responses of those calls (SubmitRxOrderResponse) and of GET /rx-orders/{id} (RxOrderResponse + FE keeps).
 */

const emptyEye = (side: 'R' | 'L'): OrderEye => ({
  side, sph: null, cyl: null, axis: null, addPower: null, pdFar: null, pdNear: null, decentration: null, base: null, dia: null,
  prism: null, prismBase: null, quantity: 0,
})

/** SaveRxOrderRequest / SubmitRxOrderRequest (backend) → the mock's internal request. */
export function fromBeOrderRequest(dto: SubmitRxOrderRequestDto): SaveRxOrderRequest & SubmitRxOrderRequest {
  const mode: BusinessPriceMode | undefined = !dto.discountInput ? undefined
    : dto.discountInput === 'PERCENT' ? 'PERCENT' : dto.totalAmount === 0 ? 'GIFT' : 'AMOUNT'
  const items = (dto.items ?? []).map(item => {
    const eyes = (['R', 'L'] as const).map(side => {
      const eye = item.eyes.find(entry => entry.side === side)
      return eye ? {
        side, sph: eye.sph, cyl: eye.cyl, axis: eye.axis ?? null, addPower: eye.addPower ?? null, pdFar: eye.pdFar ?? null, pdNear: eye.pdNear ?? null,
        decentration: eye.decentration ?? null, base: eye.base ?? null, dia: eye.dia ?? null, prism: eye.prism ?? null, prismBase: null,
        prismBaseIn: eye.prismBaseIn ?? null, prismBaseOut: eye.prismBaseOut ?? null, prismBaseUp: eye.prismBaseUp ?? null, prismBaseDown: eye.prismBaseDown ?? null,
        quantity: eye.quantity,
      } : emptyEye(side)
    })
    const fh = (side: 'R' | 'L') => item.eyes.find(eye => eye.side === side)?.fittingHeight ?? null
    const values = [item.frameA, item.frameB, item.frameC, item.frameD, item.bvd, item.pantoscopicTilt, item.zTilt, fh('R'), fh('L')]
    const hasFrame = !!item.frameType || !!item.frameShape || values.some(value => value != null)
    return {
      lensId: item.lensProductId, pairType: pairTypeOf(eyes[0].quantity, eyes[1].quantity), eyes,
      corridor: item.corridorMm != null ? String(item.corridorMm) : undefined,
      frame: hasFrame ? {
        frameType: item.frameType ?? null, lensShape: item.frameShape ?? null, a: item.frameA ?? null, b: item.frameB ?? null, c: item.frameC ?? null,
        d: item.frameD ?? null, fhR: fh('R'), fhL: fh('L'), bvd: item.bvd ?? null, pantoscopicTilt: item.pantoscopicTilt ?? null, zTilt: item.zTilt ?? null,
      } : null,
      tint: item.tintType ? { type: item.tintType, color: item.tintColor ?? '', density: item.tintDensity ?? null } : null,
    }
  })
  return {
    dealerId: dto.dealerId ?? undefined, branchId: dto.branchId ?? null, customerName: dto.customerName ?? '', storeStaffName: dto.storeStaffName ?? '',
    isUrgent: !!dto.urgent, expectedDate: dto.requestedDate ?? null, note: dto.note ?? '', contactPhone: dto.customerPhone ?? '',
    businessPriceMode: mode, discountPercent: mode === 'PERCENT' ? dto.discountPct ?? undefined : undefined,
    netAmount: mode === 'AMOUNT' ? dto.totalAmount ?? undefined : undefined,
    items, additionalServiceIds: dto.items?.[0]?.serviceIds ?? [], photoNames: dto.photoNames ?? [],
    taxCode: dto.taxCode, contactAddress: dto.contactAddress ?? undefined, serviceCode: dto.serviceCode, mirrorColor: dto.mirrorColor ?? dto.items?.[0]?.mirrorColor ?? undefined,
    overLimitConfirmed: !!dto.overLimitConfirmed, discountApprovalReason: dto.discountApprovalReason ?? undefined,
    creditApprovalConfirmed: !!dto.creditApprovalConfirmed,
  }
}

/** Mock order → SubmitRxOrderResponse. */
export function toBeSubmitResponse(order: RxOrderResponse): SubmitRxOrderResponseDto {
  return {
    id: order.id, orderCode: order.orderCode, statusId: ORDER_STATUS_ID[order.status] ?? null, statusName: order.status,
    retailTotal: order.retailTotal, discountPct: order.discountPercent, discountAmount: order.discountAmount, totalAmount: order.total,
    submittedAt: order.submittedAt, holdDiscount: order.holdDiscount, holdCredit: order.holdCredit, warningCodes: order.warningCodes ?? [],
  }
}

/**
 * Mock order → RxOrderResponse in the backend shape. The fields the backend does not return yet (frame, tint, corridor,
 * requested date…) are added under their backend names as "FE keeps"; the rest of the mock order passes through.
 */
export function toBeOrderDetail(order: RxOrderResponse): RxOrderDetailDto {
  const items: OrderItemDto[] = order.items.map((item: OrderItemResponse) => ({
    ...(item as unknown as OrderItemDto),
    lineTotal: item.unitPrice, quantity: 1, pairType: item.pairType ?? pairTypeOf(item.eyes.find(eye => eye.side === 'R')?.quantity ?? 0, item.eyes.find(eye => eye.side === 'L')?.quantity ?? 0),
    eyes: item.eyes.map(eye => ({ ...eye, fittingHeight: (eye.side === 'R' ? item.frame?.fhR : item.frame?.fhL) ?? null })),
    services: order.additionalServices,
    corridorMm: item.corridor && /^\d+$/.test(item.corridor.trim()) ? Number(item.corridor) : null,
    tintType: item.tint?.type ?? null, tintColor: item.tint?.color || null, tintDensity: item.tint?.density ?? null,
    frameType: item.frame?.frameType ?? null, frameShape: item.frame?.lensShape ?? null,
    frameA: item.frame?.a ?? null, frameB: item.frame?.b ?? null, frameC: item.frame?.c ?? null, frameD: item.frame?.d ?? null,
    bvd: item.frame?.bvd ?? null, pantoscopicTilt: item.frame?.pantoscopicTilt ?? null, zTilt: item.frame?.zTilt ?? null,
  }))
  return {
    ...(order as unknown as RxOrderDetailDto),
    statusId: ORDER_STATUS_ID[order.status] ?? 0, statusName: order.status,
    items, requestedDate: order.expectedDate, urgent: order.isUrgent, customerPhone: order.contactPhone ?? null,
  }
}

/** Bodies in the BE shape (BE 3abe8a3): POST /rx-orders/submit (multipart part "order") and POST /rx-orders/{id}/resubmit (JSON). */
export const ORDER_WRITE_PATH = /^\/rx-orders(\/submit|\/\d+\/resubmit)$/
/** Answers with SubmitRxOrderResponse; the resubmission answers with the order itself (RxOrderResponse). */
export const ORDER_SUBMIT_PATH = /^\/rx-orders\/submit$/
export const ORDER_DETAIL_PATH = /^\/rx-orders\/\d+$/
