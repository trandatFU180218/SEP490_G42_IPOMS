import { Button } from '@heroui/react'
import { CircleHelp } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'

export type AuthSupportKind = 'support'
export function AuthSupportDialog({ kind, onClose }: { kind: AuthSupportKind | null; onClose: () => void }) {
  const { t } = useTranslation('auth')
  return <AppModal open={kind !== null} onClose={onClose} title={t('supportTitle')}>
    <span className="mb-5 inline-flex size-11 items-center justify-center rounded-lg bg-secondary text-primary"><CircleHelp size={23} aria-hidden="true" /></span>
    <p className="mb-7 text-sm leading-7 text-muted-foreground">{t('supportDescription')}</p>
    <Button fullWidth onPress={onClose}>{t('backToLogin')}</Button>
  </AppModal>
}
