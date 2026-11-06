import { useSyncExternalStore } from 'react'
import { getPalette, setPalette, subscribePalette } from '@/services/palettePreference'

export function usePalette() {
  const palette = useSyncExternalStore(subscribePalette, getPalette, getPalette)
  return { palette, setPalette }
}
