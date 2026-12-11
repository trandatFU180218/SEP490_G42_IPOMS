import type { ReactNode } from 'react'
import { DialogFrame } from './DialogFrame'
import { MotionSurface } from './MotionSurface'

/**
 * Short dialog: confirmation or small form. Sizes keep the old API: "md" (default) = sm frame ≤ 480px, "lg" = md frame
 * ≤ 720px (a form with several fields); "sm" is accepted too. Phones: sm is a bottom sheet, lg full screen.
 */
export function AppModal({ open, onClose, title, children, size = 'md', footer, form, busy, dirty, dismissible, discardMessage }: {
  open: boolean; onClose: () => void; title: string; children: ReactNode; size?: 'sm' | 'md' | 'lg'
  footer?: ReactNode; form?: boolean; busy?: boolean; dirty?: boolean; dismissible?: boolean; discardMessage?: ReactNode
}) {
  return <DialogFrame open={open} onClose={onClose} title={title} size={size === 'lg' ? 'md' : 'sm'} footer={footer} form={form} busy={busy} dirty={dirty}
    dismissible={dismissible} discardMessage={discardMessage}>
    <MotionSurface><div className="min-w-0">{children}</div></MotionSurface>
  </DialogFrame>
}
