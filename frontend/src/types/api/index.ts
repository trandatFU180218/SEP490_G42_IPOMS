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
