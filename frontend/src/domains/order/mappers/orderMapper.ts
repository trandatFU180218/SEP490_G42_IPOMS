import { DISPATCH_STATUSES, SENDABLE_ITEM_STATES } from '@/constants/orderRules'
import type { CannotProduceResponse } from '@/types/production'
import type {
  CannotProduceReportDto, DeliveryDto, OrderEyeDto, OrderEyeRequestDto, OrderItemDto, OrderItemRequestDto, OrderServiceDto, OrderStatusHistoryDto, RecallRequestDto,
  RxOrderDetailDto, RxOrderSummaryDto,
  SaveRxOrderRequestDto, SubmitRxOrderRequestDto, SubmitRxOrderResponseDto,
} from '@/types/api/order'
import type {
  ItemDeliveryState, OrderAdditionalServiceResponse, OrderDeliveryResponse, OrderEye, OrderFrame, OrderHistoryEntry, OrderItemProgress, OrderItemResponse, OrderStatus, RecallRequestResponse, RxOrderResponse, RxOrderSummaryResponse, SaveRxOrderRequest,
  SubmitOrderResult, SubmitRxOrderRequest,
} from '@/types/order'

/**
 * RX order: view types of the screens ↔ backend DTOs (RxOrderController, develop 17/11; docs/api-wiring-guide.md). The
 * screens and hooks keep the view shape; only this file knows the backend names.
 */

// ---------------------------------------------------------------- request: form → backend

/**
 * One eye of the form → OrderEyeRequest. An eye that is not ordered (quantity 0) is left out; so is an eye without SPH /
 * CYL in a draft (the backend requires both on every eye it receives, a draft may still be incomplete).
 */
function toEyeDto(eye: OrderEye, frame: OrderFrame | null): OrderEyeRequestDto | null {
  if (!eye.quantity || eye.sph == null || eye.cyl == null) return null
  return {
    side: eye.side, quantity: eye.quantity, sph: eye.sph, cyl: eye.cyl, axis: eye.axis, addPower: eye.addPower,
    pdFar: eye.pdFar, pdNear: eye.pdNear, decentration: eye.decentration,
    // The fitting height is entered with the frame (FH R / FH L) but stored per eye (order_eye.fitting_height).
    fittingHeight: (eye.side === 'R' ? frame?.fhR : frame?.fhL) ?? null,
    prism: eye.prism, base: eye.base, dia: eye.dia,
    // The four base columns of the form (BE 5266d7f stores them all).
    prismBaseIn: eye.prismBaseIn ?? null, prismBaseOut: eye.prismBaseOut ?? null, prismBaseUp: eye.prismBaseUp ?? null, prismBaseDown: eye.prismBaseDown ?? null,
  }
}

/**
 * Các dòng và mắt thực sự nằm trong request, theo đúng thứ tự items[] / eyes[] mà BE dùng trong đường dẫn lỗi
 * (items[i].eyes[j].field). Mắt không đặt (số lượng 0) và dòng không còn mắt nào không được gửi, nên eyes[0] có thể là
 * mắt L. `bodyIndex`: vị trí dòng trong body.items.
 */
export function sentItemEyes(body: SaveRxOrderRequest): { bodyIndex: number; sides: OrderEye['side'][] }[] {
  return body.items.flatMap((item, bodyIndex) => {
    const sides = item.eyes.filter(eye => toEyeDto(eye, item.frame)).map(eye => eye.side)
    return sides.length ? [{ bodyIndex, sides }] : []
  })
}

/** Form content → SaveRxOrderRequest. Services of the order go on its line (one line per order, user 16/11). */
export function toSaveRequestDto(body: SaveRxOrderRequest): SaveRxOrderRequestDto {
  const items: OrderItemRequestDto[] = body.items.flatMap(item => {
    const eyes = item.eyes.map(eye => toEyeDto(eye, item.frame)).filter((eye): eye is OrderEyeRequestDto => !!eye)
    if (!eyes.length) return []
    const corridor = (item.corridor ?? '').trim()
    return [{
      lensProductId: item.lensId, eyes, serviceIds: body.additionalServiceIds,
      corridorMm: corridor ? Number(corridor) : null,
      tintType: item.tint?.type ?? null, tintColor: item.tint?.color || null, tintDensity: item.tint?.density ?? null,
      frameType: item.frame?.frameType ?? null, frameShape: item.frame?.lensShape ?? null,
      frameA: item.frame?.a ?? null, frameB: item.frame?.b ?? null, frameC: item.frame?.c ?? null, frameD: item.frame?.d ?? null,
      bvd: item.frame?.bvd ?? null, pantoscopicTilt: item.frame?.pantoscopicTilt ?? null, zTilt: item.frame?.zTilt ?? null,
      // The backend reads the mirror colour of the line first (one line per order: the order's colour).
      mirrorColor: body.mirrorColor?.trim() || null,
    }]
  })
  // GBR-CM-15: PERCENT → discountPct; AMOUNT → totalAmount; GIFT ("hàng tặng") = AMOUNT with total 0.
  const mode = body.businessPriceMode
  const discount: Partial<SaveRxOrderRequestDto> = !mode ? {}
    : mode === 'PERCENT' ? { discountInput: 'PERCENT', discountPct: body.discountPercent ?? null }
      : { discountInput: 'AMOUNT', totalAmount: mode === 'GIFT' ? 0 : body.netAmount ?? null }
  return {
    dealerId: body.dealerId ?? null, branchId: body.branchId,
    // Dealer / Branch accounts attach the Sales in charge of /dealers/me (GBR-CM-11); a Sales is attached by the server.
    salesEmployeeCode: body.salesEmployeeCode || null, contactAddress: body.contactAddress?.trim() || null, mirrorColor: body.mirrorColor?.trim() || null,
    storeStaffName: body.storeStaffName || null, customerName: body.customerName || null,
    customerPhone: body.contactPhone?.trim() || null, urgent: !!body.isUrgent, requestedDate: body.expectedDate || null,
    note: body.note || null, items, ...discount,
    // FE keeps (BE THIẾU FIELD): ignored by the backend.
    taxCode: body.taxCode, serviceCode: body.serviceCode, photoNames: body.photoNames,
  }
}

/** Content + the dialog answers → SubmitRxOrderRequest. */
export function toSubmitRequestDto(body: SaveRxOrderRequest, submit: SubmitRxOrderRequest): SubmitRxOrderRequestDto {
  return {
    ...toSaveRequestDto(body), orderServiceIds: body.orderServiceIds ?? [], overLimitConfirmed: !!submit.overLimitConfirmed,
    discountApprovalReason: submit.discountApprovalReason?.trim() || null, creditApprovalConfirmed: submit.creditApprovalConfirmed,
  }
}

/** SubmitRxOrderResponse → what the form needs after saving / submitting. */
export function toSubmitResult(dto: SubmitRxOrderResponseDto): SubmitOrderResult {
  return {
    id: dto.id, orderCode: dto.orderCode ?? null, statusId: dto.statusId ?? null, retailTotal: dto.retailTotal ?? null,
    total: dto.totalAmount ?? null, holdDiscount: !!dto.holdDiscount, holdCredit: !!dto.holdCredit, warningCodes: dto.warningCodes ?? [],
  }
}

// ---------------------------------------------------------------- response: backend → screens

/** GET /rx-orders row → list row. Hold flags apart are FE keeps; the backend only sends onHold. */
export function fromSummaryDto(dto: RxOrderSummaryDto): RxOrderSummaryResponse {
  return {
    ...(dto as unknown as RxOrderSummaryResponse),
    customerName: dto.customerName ?? null, lensNames: dto.lensNames ?? [], retailTotal: dto.retailTotal ?? 0, total: dto.total ?? null,
    holdDiscount: dto.holdDiscount ?? false, holdCredit: dto.holdCredit ?? false, deliveredDate: dto.deliveredDate ?? null,
    onHold: dto.onHold ?? (dto.holdDiscount || dto.holdCredit) ?? false, dueDate: dto.dueDate ?? null,
    itemCount: dto.itemCount ?? undefined, expectedBlankDate: dto.expectedBlankDate ?? null, waitingBlankNote: dto.waitingBlankNote ?? null,
    // CS list (develop 6e8de22): flags only. A reported "cannot produce" without its details is enough for the list badge.
    ...(dto.recallPending !== undefined && { recallStatus: dto.recallPending ? 'PENDING' as const : null }),
    ...(dto.cannotProduceReported !== undefined
      && { cannotProduce: dto.cannotProduceReported ? { reasonCategory: null, reason: '', reportedBy: '', reportedAt: '' } : null }),
  }
}

function toEye(dto: OrderEyeDto): OrderEye {
  return {
    side: dto.side, sph: dto.sph, cyl: dto.cyl, axis: dto.axis, addPower: dto.addPower, pdFar: dto.pdFar, pdNear: dto.pdNear,
    decentration: dto.decentration, base: dto.base, dia: dto.dia, prism: dto.prism, prismBase: null,
    // The four base columns: the backend keeps one base direction with the prism value; FE keeps the four numbers (mock).
    prismBaseIn: dto.prismBaseIn ?? null, prismBaseOut: dto.prismBaseOut ?? null,
    prismBaseUp: dto.prismBaseUp ?? null, prismBaseDown: dto.prismBaseDown ?? null,
    quantity: dto.quantity ?? 0,
  }
}

const service = (dto: OrderServiceDto): OrderAdditionalServiceResponse => ({
  additionalServiceId: dto.additionalServiceId, serviceCode: dto.serviceCode, serviceName: dto.serviceName, unitPrice: dto.unitPrice ?? 0,
  quantity: dto.quantity, lineTotal: dto.lineTotal ?? (dto.unitPrice != null && dto.quantity ? dto.unitPrice * dto.quantity : undefined),
})

/** One item: both eyes always present on the screen (an eye not ordered has quantity 0); frame and tint as the form had them. */
function toItem(dto: OrderItemDto): OrderItemResponse {
  const eyes = (['R', 'L'] as const).map(side => {
    const eye = dto.eyes.find(entry => entry.side === side)
    return eye ? toEye(eye) : { side, sph: null, cyl: null, axis: null, addPower: null, pdFar: null, pdNear: null, decentration: null, base: null, dia: null, prism: null, prismBase: null, quantity: 0 }
  })
  const fh = (side: 'R' | 'L') => dto.eyes.find(eye => eye.side === side)?.fittingHeight ?? null
  const frameValues = [dto.frameA, dto.frameB, dto.frameC, dto.frameD, dto.bvd, dto.pantoscopicTilt, dto.zTilt, fh('R'), fh('L')]
  const hasFrame = !!dto.frameType || !!dto.frameShape || frameValues.some(value => value != null)
  return {
    id: dto.id, lensId: dto.lensId, lensName: dto.lensName, unitPrice: dto.lineTotal ?? dto.unitPrice ?? 0, pairType: dto.pairType, lwCode: dto.lwCode ?? null, daisyCode: dto.daisyCode ?? null,
    eyes, corridor: dto.corridorMm != null ? String(dto.corridorMm) : undefined,
    frame: hasFrame ? {
      frameType: dto.frameType ?? null, lensShape: dto.frameShape ?? null, a: dto.frameA ?? null, b: dto.frameB ?? null, c: dto.frameC ?? null,
      d: dto.frameD ?? null, fhR: fh('R'), fhL: fh('L'), bvd: dto.bvd ?? null, pantoscopicTilt: dto.pantoscopicTilt ?? null, zTilt: dto.zTilt ?? null,
    } : null,
    tint: dto.tintType ? { type: dto.tintType, color: dto.tintColor ?? '', density: dto.tintDensity ?? null } : null,
  }
}

/**
 * GET /rx-orders/{id} → order detail / draft content. Extensions of other flows (deliveries, recall requests, return,
 * CS history…) come through unchanged; the backend leaves them out until those endpoints exist.
 */
export function fromDetailDto(dto: RxOrderDetailDto): RxOrderResponse {
  // additionalServices holds the ORDER services only (develop 090af1ce); per pair / piece services stay on the lines.
  // Both are the order's services on the form, once each.
  const services = [...new Map([...(dto.additionalServices ?? []), ...dto.items.flatMap(item => item.services ?? [])]
    .map(entry => [entry.additionalServiceId, entry])).values()]
  return {
    ...(dto as unknown as RxOrderResponse),
    customerName: dto.customerName ?? '', storeStaffName: dto.storeStaffName ?? '', note: dto.note ?? '',
    isUrgent: dto.urgent ?? false, expectedDate: dto.requestedDate ?? dto.expectedDate ?? null, contactPhone: dto.customerPhone ?? '',
    contactAddress: (dto.contactAddress as string | null | undefined) ?? '',
    mirrorColor: (dto.mirrorColor as string | null | undefined) ?? dto.items.find(item => item.mirrorColor)?.mirrorColor ?? '',
    items: dto.items.map(toItem), additionalServices: services.map(service),
    retailTotal: dto.retailTotal ?? 0, warningCodes: dto.warningCodes ?? [],
    // Cách Sales nhập giá: mở lại đơn bị trả về đúng dạng % hoặc số tiền đã nhập.
    businessPriceMode: dto.discountInput ?? null, netAmount: dto.netAmount ?? null,
    photos: dto.photos ?? [],
    photoNames: dto.photos?.map(photo => photo.fileName) ?? (dto.photoNames as string[] | undefined) ?? [],
    ...csExtras(dto),
  }
}

// ---- CS view of the order (develop 6e8de22): deliveries, Lab report, progress of each pair. The mock sends the FE shapes.

/** BE DeliveryResponse → the delivery the screens show (UC-DE-02 / UC-CS-03, 08). */
export function toOrderDelivery(dto: DeliveryDto | OrderDeliveryResponse): OrderDeliveryResponse {
  if (!('shipmentNo' in dto)) return dto
  const proof = dto.proofPhotos?.map(photo => photo.fileName) ?? []
  return {
    id: dto.id, deliveryCode: dto.shipmentNo, method: dto.deliveryMethod === 'SALES' ? 'SALES' : 'SHIPPER',
    carrier: dto.shipperName, trackingCode: dto.waybillNo, status: dto.status, deliveredAt: dto.deliveredAt, failReason: dto.failReason,
    proofImageName: proof[0] ?? null, proofImageNames: proof, proofPhotos: dto.proofPhotos ?? [], itemIds: dto.items?.map(item => item.orderItemId) ?? [],
    // BE THIẾU FIELD: salesName (the Sales who delivered in person; POST /deliveries has no salesEmployeeId).
    salesName: null, dispatchedAt: dto.shippedAt, dispatchedBy: dto.dispatchedByName ?? null, recordedBy: dto.recordedByName ?? null,
  }
}

/** BE CannotProduceReportResponse → the Lab report the CS reads (reporter name since develop 892b7ce). */
const toCannotProduce = (dto: CannotProduceReportDto | CannotProduceResponse): CannotProduceResponse => ('explanation' in dto
  ? { reasonCategory: dto.reasonCategoryName, reason: dto.explanation, reportedBy: dto.createdByName ?? '', reportedAt: dto.createdAt } : dto)

/** Latest delivery of a pair → whether it is not sent yet, on its way, delivered or failed (UC-CS-08, DR-13). */
function deliveryStateOf(itemId: number, deliveries: OrderDeliveryResponse[]): ItemDeliveryState {
  const last = [...deliveries].reverse().find(delivery => delivery.itemIds?.includes(itemId))
  if (!last) return 'NOT_SENT'
  return last.status === 'ON_DELIVERING' ? 'SENT' : last.status === 'SUCCESS' ? 'DELIVERED' : 'FAILED'
}

/**
 * Fields only the CS receives. The BE sends the JOB and stage on each pair instead of itemProgress: the progress is built from
 * them and the deliveries (a pair can be sent while the order is Ready to delivery / On delivering and the pair is not sent yet).
 */
function csExtras(dto: RxOrderDetailDto): Partial<RxOrderResponse> {
  if (!Array.isArray(dto.deliveries)) return {}
  const deliveries = [...dto.deliveries].map(toOrderDelivery).sort((a, b) => (a.dispatchedAt ?? '').localeCompare(b.dispatchedAt ?? ''))
  const dispatchable = DISPATCH_STATUSES.includes(dto.status as OrderStatus)
  // UC-CS-08: pairs still to send = quantity − pairs in deliveries on the way or delivered (a failed delivery's pairs go again).
  const sentPairs = (itemId: number) => dto.deliveries!.filter(delivery => 'shipmentNo' in delivery && delivery.status !== 'FAILED')
    .flatMap(delivery => ('items' in delivery ? delivery.items ?? [] : []))
    .filter(row => row.orderItemId === itemId).reduce((sum, row) => sum + (row.pairQty ?? 1), 0)
  const progress = dto.itemProgress as OrderItemProgress[] | undefined ?? dto.items.map(item => {
    const state = deliveryStateOf(item.id, deliveries)
    const remainingPairs = Math.max((item.quantity || 1) - sentPairs(item.id), 0)
    const sendable = (SENDABLE_ITEM_STATES as readonly string[]).includes(state) || (state === 'SENT' && remainingPairs > 0)
    return { itemId: item.id, jobs: item.jobNo ? [{ jobNumber: item.jobNo, stageName: item.stageName ?? null, status: item.jobStatus ?? item.stageStatus ?? '' }] : [],
      deliveryState: state, readyToSend: dispatchable && sendable && remainingPairs > 0, remainingPairs }
  })
  return { deliveries, itemProgress: progress, ...(dto.cannotProduce && { cannotProduce: toCannotProduce(dto.cannotProduce) }) }
}

/**
 * RecallRequestResponse → recall request of the screens. BE THIẾU FIELD: names of the requester / decider (only their ids)
 * and the decision note; the screens show "-" for them.
 */
export function fromRecallDto(dto: RecallRequestDto): RecallRequestResponse {
  // Names are the user names (develop 20d264d: requestedByName / decidedByName = username).
  return { id: dto.id, status: dto.status, reason: dto.reason, requestedBy: dto.requestedByName ?? '', requestedAt: dto.requestedAt,
    decidedBy: dto.decidedByName ?? null, decidedAt: dto.decidedAt, decisionNote: dto.decisionNote ?? null }
}

/** Status history row → the history list of the order detail (status reached, who, when, reason). */
export function fromHistoryDto(dto: OrderStatusHistoryDto): OrderHistoryEntry {
  return { status: (dto.toStatusCode ?? '') as OrderStatus, by: dto.changedByName ?? '', at: dto.changedAt, note: dto.reason }
}
