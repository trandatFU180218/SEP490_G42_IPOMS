import { Button, Separator } from '@heroui/react'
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
      <p className="mb-4 flex items-center gap-2 text-[10px] font-semibold tracking-[0.12em] text-link">
        <span className="size-1.5 bg-brand" aria-hidden="true" />{t('workspace')}
      </p>
      <h1 className="text-[30px] font-semibold leading-tight tracking-[-0.035em] text-foreground sm:text-[32px]">{t('title')}</h1>
      <p className="mt-3 max-w-[360px] text-sm leading-6 text-muted-foreground">{t('description')}</p>
      <LoginForm onSuccess={() => navigate(from, { replace: true })} onForgot={() => navigate(ROUTES.FORGOT_PASSWORD, { state: location.state })} />
      <div className="my-6 flex items-center gap-4"><Separator className="flex-1" /><span className="text-[10px] uppercase tracking-[0.15em] text-muted-foreground">{t('or')}</span><Separator className="flex-1" /></div>
      <Button size="lg" variant="outline" fullWidth onPress={() => setEmployeeOpen(true)}>
        <IdCard size={18} aria-hidden="true" />{t('employeeLogin')}
      </Button>
      <p className="mt-2.5 text-center text-xs leading-5 text-muted-foreground">{t('employeeHint')}</p>
      <div className="mt-5 flex justify-center">
        <Button variant="ghost" size="sm" onPress={() => setSupport('support')}
          className="h-auto max-w-full whitespace-normal py-2 text-xs text-muted-foreground">
          <CircleHelp size={14} aria-hidden="true" />{t('assistance')}
        </Button>
      </div>
      <EmployeeLoginDialog open={employeeOpen} onClose={() => { setEmployeeOpen(false); if ((location.state as { employeeLogin?: boolean } | null)?.employeeLogin) navigate(ROUTES.LOGIN, { replace: true, state: { from } }) }} />
      <AuthSupportDialog kind={support} onClose={() => setSupport(null)} />
    </>
  )
}
