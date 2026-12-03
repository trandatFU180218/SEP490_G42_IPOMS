import { Button } from '@heroui/react'
import { ArrowLeft } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { isRouteErrorResponse, useNavigate, useRouteError } from 'react-router'
import { ROUTES } from '@/constants/routes'
import { isStaleModuleError, reloadOnceForStaleModule } from '../staleModule'

interface StatusPageProps {
  code: string
  title: string
  description: string
  /** Buttons under the text; defaults to "Về trang chủ". */
  actions?: ReactNode
  /** Technical detail, shown in development only. */
  detail?: string
}

/** Full-page message for 403 / 404 / unexpected errors; one look for all of them. */
export function StatusPage({ code, title, description, actions, detail }: StatusPageProps) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  return (
    <main className="app-shell relative isolate flex min-h-svh flex-col items-center justify-center overflow-hidden bg-background px-6 py-12 text-center">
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
      <div className="mt-7 flex flex-wrap justify-center gap-3">
        {actions ?? <Button variant="primary" onPress={() => navigate(ROUTES.HOME, { replace: true })}>{t('home')}</Button>}
      </div>
      {detail && import.meta.env.DEV && <pre className="mt-8 max-w-2xl overflow-x-auto whitespace-pre-wrap rounded-md border border-border bg-surface px-4 py-3 text-left text-xs text-muted-foreground">{detail}</pre>}
    </main>
  )
}

export function ForbiddenPage() {
  const { t } = useTranslation()
  return <StatusPage code="403" title={t('forbiddenTitle')} description={t('forbiddenDescription')} />
}

/** Unknown URL: home, or back to the previous page when there is one in this tab. */
export function NotFoundPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const back = () => { if (Number(window.history.state?.idx) > 0) navigate(-1); else navigate(ROUTES.HOME, { replace: true }) }
  return <StatusPage code="404" title={t('notFoundTitle')} description={t('notFoundDescription')} actions={<>
    <Button variant="primary" onPress={() => navigate(ROUTES.HOME, { replace: true })}>{t('home')}</Button>
    <Button variant="outline" onPress={back}><ArrowLeft size={17} aria-hidden="true" />{t('goBack')}</Button>
  </>} />
}

/**
 * Error boundary of the router. A 404 / 403 thrown by a route gets its own page. A screen whose code can no longer be
 * loaded (the app was updated or the dev server rebuilt it) reloads the page once by itself; otherwise the user can
 * reload or go home. In development the error message is shown under the text.
 */
export function RouteErrorPage() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const error = useRouteError()
  if (isRouteErrorResponse(error) && error.status === 404) return <NotFoundPage />
  if (isRouteErrorResponse(error) && error.status === 403) return <ForbiddenPage />
  const stale = isStaleModuleError(error)
  if (stale) reloadOnceForStaleModule()
  if (import.meta.env.DEV) console.error(error)
  const detail = error instanceof Error ? `${error.name}: ${error.message}` : isRouteErrorResponse(error) ? `${error.status} ${error.statusText}` : String(error)
  return <StatusPage code={t('errorCode')} title={stale ? t('staleTitle') : t('errorTitle')} description={stale ? t('staleDescription') : t('errorDescription')} detail={detail}
    actions={<>
      <Button variant="primary" onPress={() => window.location.reload()}>{t('reloadPage')}</Button>
      <Button variant="outline" onPress={() => navigate(ROUTES.HOME, { replace: true })}>{t('home')}</Button>
    </>} />
}
