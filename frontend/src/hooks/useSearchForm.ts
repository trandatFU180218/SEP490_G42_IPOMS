import { useState } from 'react'
import type { TableSort } from '@/components/common/DataTable'

/**
 * Filters of a list that apply only on "Search" (UC-AC-01 / 05 / 08 step 4–5, GBR-CM-21): the inputs edit `draft`, the
 * query reads `applied`; Search copies the draft and returns to page 1. Tiles apply at once (`applyNow`), Clear filters
 * goes back to the default view. Sorting a column applies at once and returns to page 1.
 */
export function useSearchForm<T extends object>(defaults: T, defaultSort: TableSort) {
  const [draft, setDraft] = useState(defaults)
  const [applied, setApplied] = useState(defaults)
  const [page, setPage] = useState(0)
  const [sort, setSortState] = useState(defaultSort)
  const set = <K extends keyof T>(key: K, value: T[K]) => setDraft(current => ({ ...current, [key]: value }))
  const search = () => { setApplied(draft); setPage(0) }
  const applyNow = (patch: Partial<T>) => { const next = { ...draft, ...patch }; setDraft(next); setApplied(next); setPage(0) }
  const clear = () => { setDraft(defaults); setApplied(defaults); setPage(0); setSortState(defaultSort) }
  const setSort = (next: TableSort) => { setSortState(next); setPage(0) }
  const changed = sameValues(draft, defaults) === false || sameValues(applied, defaults) === false
  return { draft, applied, set, search, applyNow, clear, page, setPage, sort, setSort, sortParam: toSortParam(sort), changed }
}

/** `sort` query parameter of Spring Data: `property,asc|desc`. */
export const toSortParam = (sort: TableSort) => `${sort.key},${sort.direction}`

const sameValues = <T extends object>(left: T, right: T) =>
  (Object.keys(right) as (keyof T)[]).every(key => left[key] === right[key])
