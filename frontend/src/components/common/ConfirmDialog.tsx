import { Button } from '@heroui/react'
import type { ReactNode } from 'react'
import { AppModal } from './AppModal'

interface ConfirmDialogProps {
  open: boolean
  title: string
  /** The question (the MSG text of the use case). */
  message: ReactNode
  confirmLabel: string
  cancelLabel: string
  onConfirm: () => void
  onClose: () => void
  /** The action is running: confirm shows a spinner, closing is blocked. */
  busy?: boolean
  /** danger = discarding data or an action that cannot be undone. */
  tone?: 'primary' | 'danger'
  /** Extra content under the message, e.g. a mandatory reason. */
  children?: ReactNode
}

/** Confirmation before saving or discarding (MSG "Confirmation dialog" of the use cases). */
export function ConfirmDialog({ open, title, message, confirmLabel, cancelLabel, onConfirm, onClose, busy, tone = 'primary', children }: ConfirmDialogProps) {
  return <AppModal open={open} onClose={() => { if (!busy) onClose() }} title={title}>
    <div className="text-sm leading-relaxed">{message}</div>
    {children && <div className="mt-4">{children}</div>}
    <div className="mt-6 flex flex-wrap justify-end gap-3">
      <Button variant="outline" isDisabled={busy} onPress={onClose}>{cancelLabel}</Button>
      <Button variant={tone === 'danger' ? 'danger' : 'primary'} isPending={busy} onPress={onConfirm}>{confirmLabel}</Button>
    </div>
  </AppModal>
}
