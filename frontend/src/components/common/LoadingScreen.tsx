import { useTranslation } from 'react-i18next'
import { Spinner } from '@/components/ui/spinner'

export function LoadingScreen({ message }: { message?: string }) {
  const { t } = useTranslation()
  return (
    <div className="flex min-h-[50vh] flex-1 items-center justify-center gap-3 text-muted-foreground">
      <Spinner className="size-5" />
      <span>{message ?? t('loading')}</span>
    </div>
  )
}
