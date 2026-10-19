import { useCallback, useState } from 'react'
import { DEFAULT_PAGE, DEFAULT_PAGE_SIZE } from '@/constants/pagination'

/** 0-based page state matching the backend's PageResponse. */
export function usePagination(initialSize: number = DEFAULT_PAGE_SIZE) {
  const [page, setPage] = useState(DEFAULT_PAGE)
  const [size, setSizeState] = useState(initialSize)

  const setSize = useCallback((next: number) => {
    setSizeState(next)
    setPage(DEFAULT_PAGE)
  }, [])

  const reset = useCallback(() => setPage(DEFAULT_PAGE), [])

  return { page, size, setPage, setSize, reset }
}
