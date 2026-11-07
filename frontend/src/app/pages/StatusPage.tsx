import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router'
import { ArrowLeft, Home } from 'lucide-react'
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
    <main className="workspace-shell relative isolate flex min-h-svh flex-col items-center justify-center overflow-hidden bg-background px-6 py-12 text-center">
      <svg viewBox="0 0 360 240" className="mb-4 w-full max-w-[320px] sm:max-w-[360px]" fill="none" aria-hidden="true">
        <ellipse cx="180" cy="219" rx="80" ry="9" fill="var(--highlight)" opacity=".08" />
        <circle cx="180" cy="116" r="104" stroke="var(--brand)" strokeOpacity=".12" strokeDasharray="3 9" />
        <path d="M20 116H65M295 116H340M180 2V14" stroke="var(--brand)" strokeOpacity=".22" />
        <circle cx="187" cy="116" r="81" fill="var(--highlight)" fillOpacity=".07" stroke="var(--highlight)" strokeOpacity=".25" />
        <circle cx="176" cy="111" r="81" fill="white" fillOpacity=".55" stroke="white" strokeWidth="2" />
        <circle cx="176" cy="111" r="73" stroke="var(--brand)" strokeOpacity=".12" />
        <path d="M123 79Q134 57 156 53" stroke="white" strokeWidth="5" strokeLinecap="round" />
        <path d="M146 94L155 97M197 97L206 94" stroke="var(--ink)" strokeOpacity=".7" strokeWidth="3" strokeLinecap="round" />
        <circle cx="151" cy="111" r="4" fill="var(--ink)" />
        <circle cx="201" cy="111" r="4" fill="var(--ink)" />
        <path d="M156 148Q176 128 196 148" stroke="var(--ink)" strokeWidth="3" strokeLinecap="round" />
        <path d="M210 122Q220 133 215 138Q210 141 207 137Q203 133 210 122Z" fill="var(--brand)" fillOpacity=".45" />
        <path d="M53 47V61M46 54H60M299 171V187M291 179H307" stroke="var(--highlight)" strokeOpacity=".55" strokeWidth="2" strokeLinecap="round" />
        <circle cx="286" cy="48" r="5" fill="var(--brand)" fillOpacity=".2" />
        <circle cx="61" cy="183" r="3" fill="var(--highlight)" fillOpacity=".35" />
      </svg>
      <p className="text-5xl font-heading font-semibold text-primary">{code}</p>
      <h1 className="mt-3 text-xl font-semibold sm:text-2xl">{title}</h1>
      <p className="mt-3 max-w-md leading-7 text-muted-foreground">{description}</p>
      <Button className="mt-7" onPress={() => navigate(ROUTES.HOME)}><Home size={17} aria-hidden="true" />{t('home')}</Button>
    </main>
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
  return <div className="workspace-shell relative isolate flex min-h-svh flex-col bg-background text-foreground">
    <header className="flex h-20 shrink-0 items-center justify-between px-6 sm:px-10 lg:px-16">
      <Link to={ROUTES.HOME} aria-label={t('home')} className="rounded-md outline-none focus-visible:ring-2 focus-visible:ring-primary"><BrandLogo brand="zenoptic" className="w-24" /></Link>
    </header>
    <main className="mx-auto grid w-full max-w-7xl flex-1 items-center gap-8 px-6 py-8 sm:px-10 lg:grid-cols-2 lg:gap-16 lg:px-16 lg:py-12">
      <div className="order-2 pb-6 lg:order-1">
        <h1 className="max-w-lg text-3xl font-semibold leading-tight tracking-tight sm:text-4xl lg:text-[42px]">{t('notFoundTitle')}</h1>
        <p className="mt-5 max-w-md text-sm leading-7 text-muted-foreground sm:text-base">{t('notFoundDescription')}</p>
        <div className="mt-8 flex flex-wrap gap-3"><Button variant="primary" onPress={() => navigate(ROUTES.HOME, { replace: true })}><Home size={17} aria-hidden="true" />{t('home')}</Button><Button variant="outline" onPress={back}><ArrowLeft size={17} aria-hidden="true" />{t('goBack')}</Button></div>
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
  </div>
}

export function RouteErrorPage() {
  const { t } = useTranslation()
  return <StatusPage code={t('errorCode')} title={t('errorTitle')} description={t('errorDescription')} />
}
