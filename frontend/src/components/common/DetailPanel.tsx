import type { ReactNode } from 'react'
import { DialogFrame, type DialogSize } from './DialogFrame'

/**
 * Popup for list → detail flows with long content or forms. Centered modal (DialogFrame): lg ≤ 1080px (default), md ≤ 720px,
 * sm ≤ 480px; full screen on phones. `form` = it holds inputs (backdrop does not close, unsaved changes are confirmed).
 */
export function DetailPanel({ open, onClose, title, subtitle, children, size = 'lg', footer, form, busy, dirty }: {
  open: boolean
  onClose: () => void
  title: ReactNode
  subtitle?: ReactNode
  children: ReactNode
  size?: DialogSize
  footer?: ReactNode
  form?: boolean
  busy?: boolean
  dirty?: boolean
}) {
  return <DialogFrame open={open} onClose={onClose} title={title} subtitle={subtitle} size={size} footer={footer} form={form} busy={busy} dirty={dirty}>
    {children}
  </DialogFrame>
}
