import { useEffect, useState } from 'react'

const KEY = 'ipoms.auth.backgroundIndex'
const IMAGES = ['/Image/login1.jpg', '/Image/login2.jpg', '/Image/login3.jpg'] as const
function nextIndex() {
  try {
    const stored = sessionStorage.getItem(KEY)
    const previous = stored === null ? -1 : Number(stored)
    return Number.isInteger(previous) && previous >= 0 && previous < IMAGES.length ? (previous + 1) % IMAGES.length : 0
  } catch { return 0 }
}

/** One photograph per authentication visit. Internal form navigation keeps the same image. */
export function useAuthBackground() {
  const [index] = useState(nextIndex)
  useEffect(() => {
    try { sessionStorage.setItem(KEY, String(index)) } catch { /* The photograph is optional. */ }
  }, [index])
  return IMAGES[index]
}
