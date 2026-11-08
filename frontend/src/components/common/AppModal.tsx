import { Modal } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { ReactNode } from 'react'
import { MotionSurface } from './MotionSurface'

export function AppModal({ open, onClose, title, children }: {
  open: boolean; onClose: () => void; title: string; children: ReactNode
}) {
  const { t } = useTranslation()
  return <Modal.Backdrop isOpen={open} onOpenChange={value => { if (!value) onClose() }} isDismissable>
    <Modal.Container placement="center">
      <Modal.Dialog className="w-full max-w-[460px] rounded-lg border border-border bg-overlay p-6 sm:p-8">
        <Modal.CloseTrigger aria-label={t('close')} />
        <Modal.Header className="mb-6 pr-8"><Modal.Heading className="text-xl font-semibold">{title}</Modal.Heading></Modal.Header>
        <Modal.Body><MotionSurface><div className="min-w-0">{children}</div></MotionSurface></Modal.Body>
      </Modal.Dialog>
    </Modal.Container>
  </Modal.Backdrop>
}
