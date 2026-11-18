import { Alert, Skeleton } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { DashboardMeta } from '@/types/dashboard'
import { formatDate } from '@/utils/format'

export function TabLoading() {
  return <div className="grid gap-4" aria-busy="true">
    <Skeleton className="h-24 rounded-[9px]" />
    <div className="grid gap-4 xl:grid-cols-2"><Skeleton className="h-72 rounded-[9px]" /><Skeleton className="h-72 rounded-[9px]" /></div>
  </div>
}

/** Inline banner (info: MSG-DR-01 / MSG-DR-02; danger: MSG-CM-40 data cannot be loaded). */
export function Banner({ status, message }: { status: 'accent' | 'danger'; message: string }) {
  return <Alert status={status}><Alert.Indicator /><Alert.Content><Alert.Description>{message}</Alert.Description></Alert.Content></Alert>
}

/** MSG-DR-01: no data in the comparison period, the % change is not shown. */
export function ComparisonBanner({ meta }: { meta: DashboardMeta }) {
  const { t } = useTranslation('reports')
  if (meta.comparisonHasData) return null
  return <Banner status="accent" message={t('dashboard.msgDr01', { period: `${formatDate(meta.comparison.from)} – ${formatDate(meta.comparison.to)}` })} />
}

/** MSG-CM-40 inside the tab; the user reloads with the button. */
export function LoadError({ onRetry }: { onRetry: () => void }) {
  const { t } = useTranslation('reports')
  return <div className="grid gap-3">
    <Banner status="danger" message={t('dashboard.loadError')} />
    <button type="button" className="order-code--link w-fit text-sm" onClick={onRetry}>{t('dashboard.retry')}</button>
  </div>
}
