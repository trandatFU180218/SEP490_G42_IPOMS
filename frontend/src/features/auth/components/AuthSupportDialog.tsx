import { Button, Modal } from 'antd'
import { CircleHelp } from 'lucide-react'
import { useTranslation } from 'react-i18next'

export type AuthSupportKind = 'support'

/** Existing account support instructions; does not simulate a reset or station authentication. */
export function AuthSupportDialog({ kind, onClose }: { kind: AuthSupportKind | null; onClose: () => void }) {
  const { t } = useTranslation('auth')
  const active = kind ?? 'support'
  const Icon = CircleHelp
  return (
    <Modal open={kind !== null} onCancel={onClose} title={t(`${active}Title`)}
      footer={<Button type="primary" onClick={onClose}>{t('backToLogin')}</Button>}>
      <div className="py-5">
        <span className="mb-4 inline-flex size-12 items-center justify-center rounded-xl bg-slate-100 text-primary"><Icon size={24} aria-hidden="true" /></span>
        <p className="text-sm leading-7 text-muted-foreground">{t(`${active}Description`)}</p>
      </div>
    </Modal>
  )
}
