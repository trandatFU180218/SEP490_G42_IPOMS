import { useEffect } from 'react'

const callbacks = new Set<() => void>()

/**
 * A station screen registers what to clear when the idle sign-out fires (StationIdleGuard in layouts/AppShell, station layout),
 * e.g. the Worker station empties its scanned JOB list (UC-WK-01 step 5.4).
 */
export function useStationTimeout(callback: () => void) {
  useEffect(() => {
    callbacks.add(callback)
    return () => { callbacks.delete(callback) }
  }, [callback])
}

/** Called by StationIdleGuard just before signing the worker out. */
export function runStationTimeouts() {
  callbacks.forEach(callback => callback())
}
