import { Skeleton } from '@heroui/react'
import { useTranslation } from 'react-i18next'

export function AccountLoadingState() {
  const { t } = useTranslation('profile')
  return <div role="status" aria-label={t('loading')} className="space-y-8">
    <span className="sr-only">{t('loading')}</span>
    <div className="flex items-center gap-5" aria-hidden="true"><Skeleton className="size-20 rounded-md" /><div className="space-y-3"><Skeleton className="h-4 w-32 rounded-md" /><Skeleton className="h-3 w-44 rounded-md" /></div></div>
    <div className="grid gap-6 sm:grid-cols-2" aria-hidden="true">{[0, 1, 2, 3].map(key => <div key={key} className="space-y-3"><Skeleton className="h-3 w-24 rounded-md" /><Skeleton className="h-10 w-full rounded-md" /></div>)}</div>
  </div>
}
