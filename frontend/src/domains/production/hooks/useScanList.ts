import { useCallback, useEffect, useState } from 'react'

const storageKey = (employeeId: number) => `ipoms.station.scanList.${employeeId}`

function load(employeeId: number | null | undefined): number[] {
  if (!employeeId) return []
  try {
    const saved = JSON.parse(localStorage.getItem(storageKey(employeeId)) ?? '[]') as unknown
    return Array.isArray(saved) ? saved.filter((id): id is number => Number.isInteger(id)) : []
  } catch {
    return []
  }
}

/**
 * UC-WK-04: the worker's own list of scanned JOB ids. It is only a working list on this device:
 * removing a JOB never changes its status or times on the server.
 */
export function useScanList(employeeId: number | null | undefined) {
  const [ids, setIds] = useState<number[]>(() => load(employeeId))

  useEffect(() => {
    if (!employeeId) return
    try { localStorage.setItem(storageKey(employeeId), JSON.stringify(ids)) } catch { /* list only lasts for this session */ }
  }, [employeeId, ids])

  const add = useCallback((id: number) => setIds(current => current.includes(id) ? current : [id, ...current]), [])
  const remove = useCallback((id: number) => setIds(current => current.filter(item => item !== id)), [])
  /** UC-WK-04 "Clear list", and the idle sign-out (UC-WK-01 step 5.4). Storage is cleared at once: the page may unmount right after. */
  const clear = useCallback(() => {
    setIds([])
    if (employeeId) try { localStorage.removeItem(storageKey(employeeId)) } catch { /* nothing stored */ }
  }, [employeeId])
  return { ids, add, remove, clear }
}
