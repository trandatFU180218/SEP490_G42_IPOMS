import { Button, Separator } from '@heroui/react'
import { CircleHelp, IdCard } from 'lucide-react'
import { useEffect, useRef, useState, type MouseEvent, type KeyboardEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Navigate, useLocation, useNavigate } from 'react-router'
import { hasPermission, type Permission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { AuthSupportDialog, type AuthSupportKind } from '../components/AuthSupportDialog'
import { EmployeeLoginForm } from '../components/EmployeeLoginForm'
import { AuthBrand } from '@/components/common/AuthBrand'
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
  const previousFace = useRef(employeeOpen)
  useEffect(() => {
    if (previousFace.current === employeeOpen) return
    previousFace.current = employeeOpen
    const delay = window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 560
    const timer = window.setTimeout(() => document.getElementById(employeeOpen ? 'employee-code' : 'username')?.focus(), delay)
    return () => window.clearTimeout(timer)
  }, [employeeOpen])
  function showDealer() {
    setEmployeeOpen(false)
    if ((location.state as { employeeLogin?: boolean } | null)?.employeeLogin) navigate(ROUTES.LOGIN, { replace: true, state: { from: requestedFrom } })
  }
  function flipCard() { if (employeeOpen) showDealer(); else setEmployeeOpen(true) }
  function flipFromCard(event: MouseEvent<HTMLElement>) {
    const target = event.target
    if (!(target instanceof Element) || target.closest('form, input, button, a, label, textarea, select, [role="button"], [role="checkbox"], [contenteditable="true"]')) return
    if (window.getSelection()?.toString().trim()) return
    flipCard()
  }
  function flipFromKeyboard(event: KeyboardEvent<HTMLElement>) {
    if (event.target !== event.currentTarget || !['Enter', ' '].includes(event.key)) return
    event.preventDefault(); flipCard()
  }
  const permission = destinations[requestedFrom]
  const from = permission && hasPermission(user?.roles, permission) ? requestedFrom : ROUTES.HOME
  if (isAuthenticated) return <Navigate to={from} replace />

  return <>
    <span id="login-flip-hint" className="sr-only">{t('flipCardHint')}</span>
    <div className="auth-flip-scene">
      <div className="auth-flipper" data-face={employeeOpen ? 'employee' : 'dealer'}>
        <section className="auth-glass-card auth-flip-face auth-flip-front cursor-pointer outline-none focus-visible:ring-2 focus-visible:ring-brand focus-visible:ring-offset-2" tabIndex={0} onClick={flipFromCard} onKeyDown={flipFromKeyboard} aria-describedby="login-flip-hint" inert={employeeOpen} aria-hidden={employeeOpen} aria-labelledby="dealer-signin-title">
          <div className="mb-6 flex justify-center"><AuthBrand compact /></div>
          <h1 id="dealer-signin-title" className="text-[28px] font-semibold leading-tight tracking-tight">{t('title')}</h1>
          <p className="mt-3 text-sm leading-6 text-muted-foreground">{t('description')}</p>
          <LoginForm onSuccess={() => navigate(from, { replace: true })} onForgot={() => navigate(ROUTES.FORGOT_PASSWORD, { state: location.state })} />
          <div className="my-5 flex items-center gap-4"><Separator className="flex-1" /><span className="text-xs uppercase tracking-[0.15em] text-muted-foreground">{t('or')}</span><Separator className="flex-1" /></div>
          <Button size="lg" variant="outline" fullWidth onPress={() => setEmployeeOpen(true)}><IdCard size={18} aria-hidden="true" />{t('employeeLogin')}</Button>
          <p className="mt-2.5 text-center text-xs leading-5 text-muted-foreground">{t('employeeHint')}</p>
          <div className="mt-4 flex justify-center"><Button variant="ghost" size="sm" onPress={() => setSupport('support')} className="auth-text-action h-auto max-w-full whitespace-normal py-2 text-xs text-muted-foreground"><CircleHelp size={14} aria-hidden="true" />{t('assistance')}</Button></div>
        </section>
        <section className="auth-glass-card auth-flip-face auth-flip-back cursor-pointer outline-none focus-visible:ring-2 focus-visible:ring-brand focus-visible:ring-offset-2" tabIndex={0} onClick={flipFromCard} onKeyDown={flipFromKeyboard} aria-describedby="login-flip-hint" inert={!employeeOpen} aria-hidden={!employeeOpen} aria-labelledby="employee-signin-title">
          <div className="mb-6 flex justify-center"><AuthBrand compact /></div>
          <h1 id="employee-signin-title" className="mb-4 text-[28px] font-semibold leading-tight tracking-tight">{t('employeeLogin')}</h1>
          <EmployeeLoginForm onClose={showDealer} />
        </section>
      </div>
    </div>
    <AuthSupportDialog kind={support} onClose={() => setSupport(null)} />
  </>
}
