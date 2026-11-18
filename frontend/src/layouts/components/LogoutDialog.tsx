import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { hasInternalSidebar } from '../navigation'
import { rememberLoginMode } from '@/services/loginPreference'

export function LogoutDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { t } = useTranslation(); const { user, logout } = useAuth(); const navigate = useNavigate()
  const employeeLogin = hasInternalSidebar(user?.roles)
  return <AppModal open={open} onClose={onClose} title={t('logoutTitle')}>
    <p className="text-sm leading-6 text-muted-foreground">{t('logoutDescription')}</p>
    <div className="mt-7 flex justify-end gap-3"><Button variant="outline" autoFocus onPress={onClose}>{t('cancel')}</Button><Button className="border-destructive bg-destructive text-white hover:border-destructive/90 hover:bg-destructive/90" onPress={() => { rememberLoginMode(employeeLogin); onClose(); logout(); navigate(ROUTES.LOGIN, { replace: true, state: { employeeLogin } }) }}>{t('signOut')}</Button></div>
  </AppModal>
}
