import { DEFAULT_PALETTE, isPaletteId, paletteTokens, type PaletteId } from '@/styles/palettes'

const STORAGE_KEY = 'ipoms.ui.palette'
let current: PaletteId = DEFAULT_PALETTE
const listeners = new Set<() => void>()
function read(): PaletteId {
  try { const value = localStorage.getItem(STORAGE_KEY); return isPaletteId(value) ? value : DEFAULT_PALETTE }
  catch { return current }
}
function apply(id: PaletteId) {
  current = id
  const root = document.documentElement
  root.dataset.palette = id
  Object.entries(paletteTokens(id)).forEach(([key, value]) => root.style.setProperty(`--${key}`, value))
  listeners.forEach(listener => listener())
}
export function initializePalette() {
  apply(read())
  window.addEventListener('storage', event => {
    if (event.key === STORAGE_KEY || event.key === null) apply(read())
  })
}
export function setPalette(id: PaletteId) {
  if (!isPaletteId(id)) return
  try { localStorage.setItem(STORAGE_KEY, id) } catch { /* Continue for this tab when storage is unavailable. */ }
  apply(id)
}
export const getPalette = () => current
export function subscribePalette(listener: () => void) {
  listeners.add(listener)
  return () => { listeners.delete(listener) }
}
