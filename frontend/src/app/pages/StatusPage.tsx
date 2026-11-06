import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { ArrowLeft, ArrowRight, Home } from 'lucide-react'
import { BrandLogo } from '@/components/common/BrandLogo'
import { Button } from '@heroui/react'
import { ROUTES } from '@/constants/routes'

interface StatusPageProps {
  code: string
  title: string
  description: string
}

/** Full-page message for 403 / 404 / unexpected errors. */
export function StatusPage({ code, title, description }: StatusPageProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  return (
    <div className="flex min-h-svh flex-col items-center justify-center gap-3 px-4 text-center">
      <p className="text-5xl font-heading font-semibold text-primary">{code}</p>
      <h1 className="text-xl font-semibold">{title}</h1>
      <p className="max-w-md text-muted-foreground">{description}</p>
      <Button className="mt-4" onPress={() => navigate(ROUTES.HOME)}>{t('home')}</Button>
    </div>
  )
}

export function ForbiddenPage() {
  const { t } = useTranslation()
  return <StatusPage code="403" title={t('forbiddenTitle')} description={t('forbiddenDescription')} />
}

export function NotFoundPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  function back() { if (Number(window.history.state?.idx) > 0) navigate(-1); else navigate(ROUTES.HOME, { replace: true }) }
  return <div className="flex min-h-svh flex-col bg-background text-foreground">
    <header className="flex h-20 shrink-0 items-center justify-between px-6 sm:px-10 lg:px-16">
      <Link to={ROUTES.HOME} aria-label={t('home')} className="rounded-md outline-none focus-visible:ring-2 focus-visible:ring-primary"><BrandLogo brand="zenoptic" className="w-24" /></Link>
      <Link to={ROUTES.HOME} className="flex items-center gap-2 text-sm font-medium text-link">{t('home')}<ArrowRight size={16} aria-hidden="true" /></Link>
    </header>
    <main className="mx-auto grid w-full max-w-7xl flex-1 items-center gap-8 px-6 py-8 sm:px-10 lg:grid-cols-2 lg:gap-16 lg:px-16 lg:py-12">
      <div className="order-2 pb-6 lg:order-1">
        <p className="mb-5 flex items-center gap-2 text-[11px] font-semibold uppercase tracking-[0.16em] text-muted-foreground"><span className="h-px w-8 bg-info" aria-hidden="true" />{t('notFoundEyebrow')}</p>
        <h1 className="max-w-lg text-3xl font-semibold leading-tight tracking-tight sm:text-4xl lg:text-[42px]">{t('notFoundTitle')}</h1>
        <p className="mt-5 max-w-md text-sm leading-7 text-muted-foreground sm:text-base">{t('notFoundDescription')}</p>
        <div className="mt-8 flex flex-wrap gap-3"><Button variant="primary" onPress={() => navigate(ROUTES.HOME, { replace: true })}><Home size={17} aria-hidden="true" />{t('home')}</Button><Button variant="outline" onPress={back}><ArrowLeft size={17} aria-hidden="true" />{t('goBack')}</Button></div>
        <p className="mt-7 text-xs leading-6 text-muted-foreground">{t('notFoundHint')}</p>
      </div>
      <div className="order-1 flex min-w-0 justify-center lg:order-2">
        <svg viewBox="0 0 560 360" className="w-full max-w-[480px] text-primary" fill="none" role="img" aria-label={t('notFoundGraphic')}>
          <circle cx="280" cy="180" r="150" fill="var(--ice)" />
          <circle cx="280" cy="180" r="118" stroke="currentColor" strokeOpacity=".12" strokeDasharray="3 8" />
          <path d="M20 180H540M280 14V346" stroke="currentColor" strokeOpacity=".1" strokeDasharray="4 6" />
          <text x="38" y="240" fontSize="174" fontWeight="600" fontFamily="var(--font-heading)" fill="currentColor">4</text>
          <text x="362" y="240" fontSize="174" fontWeight="600" fontFamily="var(--font-heading)" fill="currentColor">4</text>
          <ellipse cx="280" cy="180" rx="69" ry="85" fill="var(--background)" stroke="currentColor" strokeWidth="3" />
          <ellipse cx="287" cy="180" rx="69" ry="85" stroke="currentColor" strokeOpacity=".25" />
          <path d="M245 136Q253 115 276 111" stroke="var(--steel)" strokeWidth="3" strokeLinecap="round" />
          <path d="M23 137H166L280 180L397 223H536M23 223H166L280 180L397 137H536" stroke="var(--highlight)" strokeWidth="2" />
          <circle cx="280" cy="180" r="6" fill="var(--highlight)" />
          <path d="M495 59V77M486 68H504M75 283V297M68 290H82" stroke="var(--info)" strokeOpacity=".5" strokeWidth="2" />
        </svg>
      </div>
    </main>
    <footer className="px-6 py-5 text-center text-[10px] uppercase tracking-[0.2em] text-muted-foreground">IPOMS · 404</footer>
  </div>
}

export function RouteErrorPage() {
  const { t } = useTranslation()
  return <StatusPage code={t('errorCode')} title={t('errorTitle')} description={t('errorDescription')} />
}
