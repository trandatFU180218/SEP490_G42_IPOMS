/**
 * API contract of the FE (docs/api-wiring-guide.md). `common` mirrors the backend wrappers; `<domain>.ts` holds the DTOs
 * written to the backend shape (develop) or to DB V11 where the backend has no endpoint yet. The older per-domain type
 * files (types/<domain>.ts) stay where they are and are re-exported here, so `@/types/api` reaches every DTO.
 */
export type * from './common'
export type * from '../account'
export type * from '../auth'
export type * from '../catalog'
export type * from '../dealer'
export type * from '../finance'
export type * from '../order'
export type * from '../production'
export type * from '../profile'
export type * from '../quality'
export type * from '../report'
export type * from '../warranty'
/** Same 'R' | 'L' in order.ts and production.ts (DB V11 eye CHECK). */
export type { EyeSide } from '../production'
// DTOs written to the backend shape (develop). Same names as some older FE view types: the backend DTO wins here.
export type * from './catalog'
export type * from './dealer'
/** RX order DTOs in the backend shape (suffix Dto); the screens use the view types of types/order.ts. */
export type * from './order'
export type { AdditionalServiceResponse, LensProductResponse, TechnicalLimitResponse } from './catalog'
/** types/warranty.ts DealerResponse (the dealer answer to a quote) stays reachable from @/types/warranty. */
export type { DealerResponse } from './dealer'
