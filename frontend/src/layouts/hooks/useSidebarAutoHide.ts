import { useCallback, useEffect, useRef, useState, type FocusEvent, type PointerEvent } from 'react'

/** Transient desktop interaction only; pin and touch-screen preferences are managed by AppShell. */
export function useSidebarAutoHide() {
  const sidebarRef = useRef<HTMLDivElement>(null)
  const [expanded, setExpanded] = useState(false)
  const pointerInside = useRef(false)
  const keyboardInside = useRef(false)
  const waitForEntry = useRef(false)
  const openTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const closeTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const cancelTimers = useCallback(() => {
    if (openTimer.current !== null) clearTimeout(openTimer.current)
    if (closeTimer.current !== null) clearTimeout(closeTimer.current)
    openTimer.current = null; closeTimer.current = null
  }, [])
  const collapseNow = useCallback(() => {
    cancelTimers(); pointerInside.current = false; keyboardInside.current = false; setExpanded(false)
  }, [cancelTimers])
  const collapseIfOutside = useCallback(() => {
    cancelTimers()
    if (pointerInside.current || keyboardInside.current) return
    closeTimer.current = setTimeout(() => {
      closeTimer.current = null
      if (!pointerInside.current && !keyboardInside.current) setExpanded(false)
    }, 180)
  }, [cancelTimers])

  useEffect(() => {
    const suspend = () => { waitForEntry.current = true; collapseNow() }
    const visibility = () => { if (document.visibilityState === 'hidden') suspend() }
    const pointerMoved = (event: globalThis.PointerEvent) => {
      // Returning to this tab with the mouse already over the rail is not an intentional entry.
      // A move outside it arms the next real entry; keyboard navigation can resume immediately.
      if (waitForEntry.current && document.hasFocus() && event.target instanceof Node && !sidebarRef.current?.contains(event.target)) waitForEntry.current = false
    }
    const keyDown = (event: KeyboardEvent) => {
      if (!['Tab', 'ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight', 'Enter', ' '].includes(event.key)) return
      waitForEntry.current = false
      if (sidebarRef.current?.contains(document.activeElement)) {
        cancelTimers(); keyboardInside.current = true; setExpanded(true)
      }
    }
    const viewport = window.matchMedia('(min-width: 1024px)')
    const hover = window.matchMedia('(hover: none)')
    viewport.addEventListener('change', collapseNow)
    hover.addEventListener('change', collapseNow)
    window.addEventListener('blur', suspend)
    document.addEventListener('visibilitychange', visibility)
    document.addEventListener('pointermove', pointerMoved, true)
    document.addEventListener('keydown', keyDown, true)
    return () => {
      cancelTimers()
      viewport.removeEventListener('change', collapseNow)
      hover.removeEventListener('change', collapseNow)
      window.removeEventListener('blur', suspend)
      document.removeEventListener('visibilitychange', visibility)
      document.removeEventListener('pointermove', pointerMoved, true)
      document.removeEventListener('keydown', keyDown, true)
    }
  }, [cancelTimers, collapseNow])

  const onPointerEnter = (event: PointerEvent<HTMLDivElement>) => {
    if (event.pointerType !== 'mouse' || waitForEntry.current || document.visibilityState === 'hidden' || !document.hasFocus()) return
    cancelTimers(); pointerInside.current = true
    // Ignore a quick pass across the rail on the way to the browser's tab bar.
    openTimer.current = setTimeout(() => {
      openTimer.current = null
      if (pointerInside.current && !waitForEntry.current && document.hasFocus()) setExpanded(true)
    }, 140)
  }
  const onPointerLeave = (event: PointerEvent<HTMLDivElement>) => {
    if (event.pointerType !== 'mouse') return
    pointerInside.current = false
    if (document.hasFocus() && document.visibilityState === 'visible') waitForEntry.current = false
    collapseIfOutside()
  }
  const onFocus = (event: FocusEvent<HTMLDivElement>) => {
    if (waitForEntry.current || !document.hasFocus() || !(event.target instanceof Element) || !event.target.matches(':focus-visible')) return
    cancelTimers(); keyboardInside.current = true; setExpanded(true)
  }
  const onBlur = (event: FocusEvent<HTMLDivElement>) => {
    if (!event.currentTarget.contains(event.relatedTarget)) { keyboardInside.current = false; collapseIfOutside() }
  }

  return { sidebarRef, expanded, collapseNow, onPointerEnter, onPointerLeave, onFocus, onBlur }
}
