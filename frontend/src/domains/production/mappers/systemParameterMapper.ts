import type { SystemParameterResponse } from '@/types/production'

/**
 * SystemParameterResponse of the BE (UC-SA-13). updatedBy is the user id; updatedByUser carries the username of the
 * last editor (null when the parameter was never changed). Roles that only read values get key + value.
 */
export type SystemParameterDto = Omit<SystemParameterResponse, 'updatedBy'> & {
  updatedBy?: number | null
  updatedByUser?: { id: number; username: string } | null
}

/** BE → FE: the screens show the editor's username ("Người sửa", UC-SA-13 step 2), never the id. */
export function toSystemParameter(dto: SystemParameterDto): SystemParameterResponse {
  const { updatedBy: _updatedBy, updatedByUser, ...rest } = dto
  return { ...rest, updatedBy: updatedByUser?.username ?? null }
}
