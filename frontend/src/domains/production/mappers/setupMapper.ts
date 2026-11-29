import type {
  LabReasonRequest,
  ProductionSetupItemDraft,
  ProductionSetupItemResponse,
  ProductionSetupResponse,
  ReasonCategoryResponse,
  RecallInfoResponse,
} from '@/types/production'

/** One line of GET /rx-orders/{id}/production-setup as the BE sends it (`hasArCoat` + legacy `skipArCoat` fallback). */
type SetupItemDto = Omit<ProductionSetupItemResponse, 'hasArCoat'> & { hasArCoat?: boolean | null; skipArCoat?: boolean | null }

/** Saved draft JSON from rx_order.setup_draft (stageIds, items, savedAt, savedBy). */
type SetupDraftDto = { stageIds?: number[] | null; items?: ProductionSetupItemDraft[] | null; savedAt?: string | null; savedBy?: string | null }

/** GET /rx-orders/{id}/production-setup response DTO from BE. */
export type ProductionSetupDto = Omit<ProductionSetupResponse, 'items' | 'recall' | 'draft'> & {
  items: SetupItemDto[]
  recall?: RecallInfoResponse | null
  changeRequest?: unknown
  draft?: SetupDraftDto | null
}

/** BE → FE mapper for Order Setup (UC-LL-01). */
export function toProductionSetup(dto: ProductionSetupDto): ProductionSetupResponse {
  const { changeRequest: _changeRequest, items, draft, recall, ...rest } = dto
  return {
    ...rest,
    recall: recall ?? null,
    // GBR-CM-01: R always above L, as on the order detail; the BE sends the eyes unsorted.
    items: items.map(({ skipArCoat, hasArCoat, ...item }) => ({
      ...item, hasArCoat: hasArCoat ?? !skipArCoat,
      eyes: [...item.eyes].sort((a, b) => Number(b.eye === 'R') - Number(a.eye === 'R')),
    })),
    draft: draft ? { stageIds: draft.stageIds ?? [], items: draft.items ?? [], savedAt: draft.savedAt ?? '', savedBy: draft.savedBy ?? '' } : null,
  }
}

/** POST /rx-orders/{id}/cannot-produce body of the BE (CannotProduceRequest): category by id, the reason as `explanation`. */
export interface CannotProduceRequestDto {
  orderItemId: number | null
  reasonCategoryId: number | null
  explanation: string
  suggestion: string | null
}

/** Category code chosen on screen → id the BE expects (GET /catalog/reason-categories also returns the id). */
export function toCannotProduceRequest(body: LabReasonRequest, categories: (ReasonCategoryResponse & { id?: number })[]): CannotProduceRequestDto {
  const category = categories.find(row => row.code === body.reasonCategory)
  return { orderItemId: null, reasonCategoryId: category?.id ?? null, explanation: body.reason, suggestion: null }
}
