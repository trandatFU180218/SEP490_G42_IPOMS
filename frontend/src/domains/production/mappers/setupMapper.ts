import type {
  LabReasonRequest,
  ProductionSetupItemDraft,
  ProductionSetupItemResponse,
  ProductionSetupResponse,
  ReasonCategoryResponse,
  RecallInfoResponse,
} from '@/types/production'

/** One line of GET /rx-orders/{id}/production-setup as the BE sends it (develop 4ace2cb): `skipArCoat` instead of `hasArCoat`. */
type SetupItemDto = Omit<ProductionSetupItemResponse, 'hasArCoat'> & { hasArCoat?: boolean | null; skipArCoat?: boolean | null }

/** The saved draft is the raw JSON of the last PUT (rx_order.setup_draft): no savedAt / savedBy. */
type SetupDraftDto = { stageIds?: number[] | null; items?: ProductionSetupItemDraft[] | null; savedAt?: string | null; savedBy?: string | null }

/** GET /rx-orders/{id}/production-setup as the BE sends it: `changeRequest` (always null) instead of `recall`, raw draft. */
export type ProductionSetupDto = Omit<ProductionSetupResponse, 'items' | 'recall' | 'draft'> & {
  items: SetupItemDto[]
  recall?: RecallInfoResponse | null
  changeRequest?: unknown
  draft?: SetupDraftDto | null
}

/** BE → FE. TODO(BE THIẾU FIELD): recall of the order (UC-DE-03), savedAt / savedBy of the draft. */
export function toProductionSetup(dto: ProductionSetupDto): ProductionSetupResponse {
  const { changeRequest: _changeRequest, items, draft, recall, ...rest } = dto
  return {
    ...rest,
    recall: recall ?? null,
    items: items.map(({ skipArCoat, hasArCoat, ...item }) => ({ ...item, hasArCoat: hasArCoat ?? !skipArCoat })),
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
