import { Button, Divider } from 'antd'
import { CircleHelp, IdCard } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Navigate, useLocation, useNavigate } from 'react-router'
import { hasPermission, type Permission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { AuthSupportDialog, type AuthSupportKind } from '../components/AuthSupportDialog'
import { EmployeeLoginDialog } from '../components/EmployeeLoginDialog'
import { LoginForm } from '../components/LoginForm'

export function LoginPage() {
  const { t } = useTranslation('auth')
  const { isAuthenticated, user } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [employeeOpen, setEmployeeOpen] = useState(Boolean((location.state as { employeeLogin?: boolean } | null)?.employeeLogin))
  const [support, setSupport] = useState<AuthSupportKind | null>(null)
  const requestedFrom = (location.state as { from?: string } | null)?.from ?? ROUTES.HOME
  const destinations: Partial<Record<string, Permission>> = {
    [ROUTES.ORDERS]: 'ORDER_VIEW', [ROUTES.DEALERS]: 'DEALER_VIEW', [ROUTES.PRODUCTION]: 'PRODUCTION_VIEW',
    [ROUTES.QC]: 'QC_VIEW', [ROUTES.SHIPPING]: 'SHIPPING_VIEW', [ROUTES.KPI_REPORTS]: 'REPORT_VIEW',
    [ROUTES.USERS]: 'USER_MANAGE', [ROUTES.STATION_PRODUCTION]: 'PRODUCTION_STATION', [ROUTES.STATION_QC]: 'QC_STATION',
  }
  const permission = destinations[requestedFrom]
  const from = permission && hasPermission(user?.roles, permission) ? requestedFrom : ROUTES.HOME
  if (isAuthenticated) return <Navigate to={from} replace />

  return (
    <>
      <p className="mb-3 text-[11px] font-medium tracking-[0.12em] text-[#527b70]">{t('workspace')}</p>
      <h1 className="text-[28px] font-semibold leading-tight tracking-[-0.025em] text-foreground sm:text-[30px]">{t('title')}</h1>
      <p className="mt-3 text-sm leading-6 text-muted-foreground">{t('description')}</p>
      <LoginForm onSuccess={() => navigate(from, { replace: true })} onForgot={() => navigate(ROUTES.FORGOT_PASSWORD, { state: location.state })} />
      <Divider plain className="my-6! text-[10px]! uppercase tracking-[0.15em] text-muted-foreground!">{t('or')}</Divider>
      <Button size="large" block icon={<IdCard size={18} className="text-primary" aria-hidden="true" />}
        onClick={() => setEmployeeOpen(true)} className="h-12! font-medium!">{t('employeeLogin')}</Button>
      <p className="mt-2.5 text-center text-xs leading-5 text-muted-foreground">{t('employeeHint')}</p>
      <button type="button" onClick={() => setSupport('support')}
        className="mx-auto mt-8 flex max-w-full cursor-pointer items-center justify-center gap-2 text-center text-xs leading-5 text-muted-foreground transition hover:text-primary focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-primary">
        <CircleHelp size={14} className="shrink-0" aria-hidden="true" />{t('assistance')}
      </button>
      <EmployeeLoginDialog open={employeeOpen} onClose={() => { setEmployeeOpen(false); if ((location.state as { employeeLogin?: boolean } | null)?.employeeLogin) navigate(ROUTES.LOGIN, { replace: true, state: { from } }) }} />
      <AuthSupportDialog kind={support} onClose={() => setSupport(null)} />
    </>
  )
}
