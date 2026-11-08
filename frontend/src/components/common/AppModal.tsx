import { Modal } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { ReactNode } from 'react'
import { MotionSurface } from './MotionSurface'

/** size "lg" is for detail views with a form, e.g. a defect decision. */
export function AppModal({ open, onClose, title, children, size = 'md' }: {
  open: boolean; onClose: () => void; title: string; children: ReactNode; size?: 'md' | 'lg'
}) {
  const { t } = useTranslation()
  return <Modal.Backdrop isOpen={open} onOpenChange={value => { if (!value) onClose() }} isDismissable>
    <Modal.Container placement="center">
      <Modal.Dialog className={`w-full ${size === 'lg' ? 'max-w-[760px]' : 'max-w-[460px]'} rounded-lg border border-border bg-overlay p-6 sm:p-8`}>
        <Modal.CloseTrigger aria-label={t('close')} />
        <Modal.Header className="mb-6 pr-8"><Modal.Heading className="text-xl font-semibold">{title}</Modal.Heading></Modal.Header>
        <Modal.Body><MotionSurface><div className="min-w-0">{children}</div></MotionSurface></Modal.Body>
      </Modal.Dialog>
    </Modal.Container>
  </Modal.Backdrop>
}
