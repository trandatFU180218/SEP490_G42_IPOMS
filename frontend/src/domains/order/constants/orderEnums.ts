/**
 * Enums of the order domain (one file per domain, docs/api-wiring-guide.md § Enum). Values are the backend enum names
 * (vn.ipoms.entity.enums) = DB V11 CHECK values; labels come from locales/<lang>/*.json, never from these codes.
 */
import type { FrameType, OrderReturnSource, PrismBase, TintType } from '@/types/order'

export { ORDER_STATUS, type OrderStatus } from '@/types/order'
export { ORDER_STATUS_ID, orderStatusIds, BUSINESS_PRICE_MODES } from '@/constants/orderRules'

/** order_item.frame_type (DB V11 CHECK, backend FrameType). */
export const FRAME_TYPES = ['FULL_RIM', 'NYLON', 'DRILLED', 'SPORT'] as const satisfies readonly FrameType[]
/** order_eye.prism_base (backend PrismBase). */
export const PRISM_BASES = ['BI', 'BO', 'BU', 'BD'] as const satisfies readonly PrismBase[]
/** order_item.tint_type (backend TintType). */
export const TINT_TYPES = ['SOLID', 'GRADIENT', 'SAMPLE', 'PHOTO'] as const satisfies readonly TintType[]
/** rx_order.order_source (backend OrderSource). */
export const ORDER_SOURCES = ['DEALER', 'BRANCH', 'SALES'] as const
/** rx_order.discount_input (backend DiscountInput). GIFT of BUSINESS_PRICE_MODES has no DB value: TODO(CHECK). */
export const DISCOUNT_INPUTS = ['PERCENT', 'AMOUNT'] as const
/** order_item.pair_type (backend PairType). */
export const PAIR_TYPES = ['PAIR', 'SINGLE'] as const
/** delivery.status (backend DeliveryStatus). */
export const DELIVERY_STATUSES = ['ON_DELIVERING', 'SUCCESS', 'FAILED'] as const
/** FE only (UC-DE-13): why an order came back to the dealer. TODO(BE-V11): no DB column (gap B2). */
export const ORDER_RETURN_SOURCES = ['CS_RETURN', 'RECALL_ACCEPTED', 'DISCOUNT_REJECTED'] as const satisfies readonly OrderReturnSource[]
/** recall_request.status (backend RecallRequestStatus). */
export const RECALL_REQUEST_STATUSES = ['PENDING', 'APPROVED', 'DECLINED'] as const
