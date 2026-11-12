/**
 * A lazy screen fails to load when the browser still runs an older build: after a deploy, or after the dev server
 * renamed / moved a file. Reloading the page fetches the current build. Reload at most once per minute so a real
 * outage does not loop.
 */
const KEY = 'ipoms.staleModuleReloadAt'
const PATTERN = /dynamically imported module|Importing a module script failed|error loading dynamically imported module|Unable to preload CSS|Failed to fetch module/i

export function isStaleModuleError(error: unknown): boolean {
  return error instanceof Error && PATTERN.test(error.message)
}

/** Returns true when a reload was started. */
export function reloadOnceForStaleModule(): boolean {
  try {
    const last = Number(sessionStorage.getItem(KEY) ?? 0)
    if (Date.now() - last < 60_000) return false
    sessionStorage.setItem(KEY, String(Date.now()))
  } catch {
    return false
  }
  window.location.reload()
  return true
}

/** Vite fires this when a preloaded chunk fails; reload before the screen even renders the error. */
export function listenForStaleModules() {
  window.addEventListener('vite:preloadError', event => { if (reloadOnceForStaleModule()) event.preventDefault() })
}
