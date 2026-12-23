import { Button, Modal } from '@heroui/react'
import { X } from 'lucide-react'
import { createContext, useContext, useEffect, useRef, useState, type ReactNode, type SyntheticEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { cn } from '@/utils/cn'

export type DialogSize = 'sm' | 'md' | 'lg'

export interface DialogFrameProps {
  open: boolean
  onClose: () => void
  title: ReactNode
  subtitle?: ReactNode
  children: ReactNode
  /** lg = detail view (≤ 1080px), md = form (≤ 720px), sm = short confirmation (≤ 480px). */
  size?: DialogSize
  /** Action buttons, kept visible under the scrolling body. */
  footer?: ReactNode
  /**
   * The dialog holds a form: a click on the backdrop does not close it, and Esc / the close button ask before discarding
   * changes. Without it (read-only views) the backdrop closes the dialog.
   */
  form?: boolean
  /** Saving: every way of closing is blocked. A pending button inside the dialog (data-pending) blocks it too. */
  busy?: boolean
  /** Changes not saved yet. When omitted, any input / selection made inside the dialog counts. */
  dirty?: boolean
  /**
   * Form dialog that a click on the backdrop may close: the click goes through the same Cancel path as the close button
   * and DialogCancelButton (asks before discarding changes).
   */
  dismissible?: boolean
  /** Text of the discard question (e.g. MSG-AC-08); the generic one otherwise. */
  discardMessage?: ReactNode
}

/** Cancel path of the dialog around (asks before discarding changes of a form); undefined outside a dialog. */
const DialogCloseContext = createContext<(() => void) | undefined>(undefined)

/** Footer "Close" / "Cancel" button that closes like the X button and Esc: one Cancel path for every way out. */
export function DialogCancelButton({ children, isDisabled }: { children: ReactNode; isDisabled?: boolean }) {
  const requestClose = useContext(DialogCloseContext)
  return <Button variant="outline" isDisabled={isDisabled} onPress={() => requestClose?.()}>{children}</Button>
}

/** Elements whose activation changes a value without an input / change event (react-aria Select, RadioGroup...). */
const VALUE_CONTROLS = '[role="option"],[role="radio"],[role="checkbox"],[role="switch"],[role="menuitemradio"],[role="menuitemcheckbox"]'
const FIELDS = 'input, textarea, select, [contenteditable="true"]'
/** Scan field of the Worker / QC stations: focus goes back to it when a dialog closes (barcode scanners type into it). */
const STATION_SCAN = '[data-station-scan]'
/** Longer than the exit animation, so it runs after react-aria has restored focus to the opening button. */
const FOCUS_AFTER_CLOSE_MS = 320

/**
 * Shared modal frame of every popup (DetailPanel, AppModal, ConfirmDialog). Centered with a dimmed backdrop; header and
 * footer stay put and only the body scrolls. Phones: lg / md full screen, sm a bottom sheet (globals.css `.app-dialog`).
 * react-aria (HeroUI Modal) gives Escape, focus trap, focus restore, aria-labelledby from the heading, scroll lock, and
 * stacking: a dialog opened from another one is on top and Escape closes the top one only.
 */
export function DialogFrame({ open, onClose, title, subtitle, children, size = 'lg', footer, form = false, busy = false, dirty, dismissible = false, discardMessage }: DialogFrameProps) {
  const { t } = useTranslation()
  const { t: tp } = useTranslation('profile')
  const dialogRef = useRef<HTMLDivElement>(null)
  const [touched, setTouched] = useState(false)
  const [discarding, setDiscarding] = useState(false)
  const wasOpen = useRef(open)
  // A new opening starts clean (state adjusted while rendering, not in an effect).
  const [openedFor, setOpenedFor] = useState(open)
  if (openedFor !== open) {
    setOpenedFor(open)
    if (open) { setTouched(false); setDiscarding(false) }
  }

  useEffect(() => {
    if (wasOpen.current && !open) {
      const timer = window.setTimeout(() => {
        if (document.querySelector('.app-dialog')) return
        document.querySelector<HTMLElement>(STATION_SCAN)?.focus()
      }, FOCUS_AFTER_CLOSE_MS)
      wasOpen.current = open
      return () => window.clearTimeout(timer)
    }
    wasOpen.current = open
  }, [open])

  // Phones: keep the focused field above the on-screen keyboard (the visual viewport shrinks, the body scrolls).
  useEffect(() => {
    if (!open || !window.visualViewport) return
    const viewport = window.visualViewport
    const reveal = () => {
      const active = document.activeElement
      if (active instanceof HTMLElement && dialogRef.current?.contains(active) && active.matches(FIELDS)) active.scrollIntoView({ block: 'center' })
    }
    viewport.addEventListener('resize', reveal)
    return () => viewport.removeEventListener('resize', reveal)
  }, [open])

  const isBusy = () => busy || !!dialogRef.current?.querySelector('[data-pending="true"]')
  const requestClose = () => {
    if (isBusy()) return
    if (form && (dirty ?? touched)) { setDiscarding(true); return }
    onClose()
  }
  const markTouched = () => { if (form && !touched) setTouched(true) }
  const onClickCapture = (event: SyntheticEvent) => {
    if (event.target instanceof Element && event.target.closest(VALUE_CONTROLS)) markTouched()
  }
  const onFocusCapture = (event: SyntheticEvent) => {
    const target = event.target
    if (!(target instanceof HTMLElement) || !target.matches(FIELDS) || !window.matchMedia('(max-width: 639px)').matches) return
    window.setTimeout(() => target.scrollIntoView({ block: 'center' }), 300)
  }

  return <>
    <Modal.Backdrop isOpen={open} onOpenChange={value => { if (!value) requestClose() }} isDismissable={(!form || dismissible) && !busy} isKeyboardDismissDisabled={busy}>
      <Modal.Container placement="center" className="app-dialog-container">
        <Modal.Dialog className={cn('app-dialog', `app-dialog--${size}`)}>
          <div ref={dialogRef} className="app-dialog__frame" onChangeCapture={markTouched} onInputCapture={markTouched} onClickCapture={onClickCapture} onFocusCapture={onFocusCapture}>
            <header className="app-dialog__header">
              <div className="min-w-0 flex-1">
                <Modal.Heading className="app-dialog__title">{title}</Modal.Heading>
                {subtitle && <p className="mt-1 text-sm text-muted-foreground">{subtitle}</p>}
              </div>
              <Modal.CloseTrigger className="app-dialog__close" aria-label={t('close')} isDisabled={busy}><X aria-hidden="true" size={20} /></Modal.CloseTrigger>
            </header>
            <DialogCloseContext.Provider value={requestClose}>
              <div className="app-dialog__body">{children}</div>
              {footer && <footer className="app-dialog__footer">{footer}</footer>}
            </DialogCloseContext.Provider>
          </div>
        </Modal.Dialog>
      </Modal.Container>
    </Modal.Backdrop>
    {form && <DialogFrame open={discarding} onClose={() => setDiscarding(false)} title={tp('discard')} size="sm"
      footer={<>
        <Button variant="outline" autoFocus onPress={() => setDiscarding(false)}>{tp('cancel')}</Button>
        <Button variant="danger" onPress={() => { setDiscarding(false); onClose() }}>{tp('discardConfirm')}</Button>
      </>}>
      <p className="text-sm text-muted-foreground">{discardMessage ?? tp('discardHelp')}</p>
    </DialogFrame>}
  </>
}
