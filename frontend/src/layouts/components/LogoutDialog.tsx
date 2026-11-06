import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'

export function LogoutDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation(); const { logout } = useAuth(); const navigate = useNavigate()
  return <AppModal open={open} onClose={onClose} title={t('logoutTitle')}>
    <p className="text-sm leading-6 text-muted-foreground">{t('logoutDescription')}</p>
    <div className="mt-7 flex justify-end gap-3"><Button variant="outline" autoFocus onPress={onClose}>{t('cancel')}</Button><Button className="bg-destructive text-white hover:bg-destructive/90" onPress={() => { onClose(); logout(); navigate(ROUTES.LOGIN, { replace: true }) }}>{t('signOut')}</Button></div>
  </AppModal>
}
