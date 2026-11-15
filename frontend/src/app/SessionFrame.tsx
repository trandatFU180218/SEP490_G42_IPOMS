import { Button } from '@heroui/react'
import { Outlet, useLocation, useNavigate } from 'react-router'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { useAuth } from '@/hooks/useAuth'
import { ROUTES } from '@/constants/routes'
import { useSystemParams } from '@/domains/production/hooks/useSystemParams'

/** Persists above route changes so an expired session can be explained after login redirect. */
export function SessionFrame() {
  const { sessionExpired, dismissSessionExpired, user } = useAuth()
  // DB V11 system_parameter values for the rules (MAX_DISCOUNT_PERCENT, CREDIT_WARNING_PERCENT...).
  useSystemParams(!!user)
  const { t } = useTranslation(); const navigate = useNavigate(); const location = useLocation()
  function returnToLogin() {
    dismissSessionExpired()
    navigate(ROUTES.LOGIN, { replace: true, state: location.pathname === ROUTES.LOGIN ? location.state : { from: location.pathname + location.search } })
  }
  return <><Outlet /><AppModal open={sessionExpired} onClose={returnToLogin} title={t('sessionExpiredTitle')}>
    <p className="text-sm leading-6 text-muted-foreground">{t('sessionExpiredDescription')}</p>
    <div className="mt-7 flex justify-end"><Button variant="primary" autoFocus onPress={returnToLogin}>{t('signInAgain')}</Button></div>
  </AppModal></>
}
