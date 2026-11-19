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
  /** The action is running: confirm shows a spinner and is disabled, closing is blocked. */
  busy?: boolean
  /** danger = discarding data or an action that cannot be undone. */
  tone?: 'primary' | 'danger' | 'success'
  /** Extra content under the message, e.g. a mandatory reason: the dialog then behaves as a form (no backdrop close). */
  children?: ReactNode
}

/** Confirmation before saving or discarding (MSG "Confirmation dialog" of the use cases). Buttons sit in the fixed footer. */
export function ConfirmDialog({ open, title, message, confirmLabel, cancelLabel, onConfirm, onClose, busy, tone = 'primary', children }: ConfirmDialogProps) {
  return <AppModal open={open} onClose={() => { if (!busy) onClose() }} title={title} busy={busy} form={!!children}
    footer={<>
      <Button variant="outline" isDisabled={busy} onPress={onClose}>{cancelLabel}</Button>
      <Button variant={tone === 'danger' ? 'danger' : 'primary'} className={tone === 'success' ? 'button--success' : undefined} isPending={busy} isDisabled={busy} onPress={onConfirm}>{confirmLabel}</Button>
    </>}>
    <div className="text-sm leading-relaxed">{message}</div>
    {children && <div className="mt-4">{children}</div>}
  </AppModal>
}
