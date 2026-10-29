import { useTranslation } from 'react-i18next'
import { LoaderCircle } from 'lucide-react'
import type { ComponentProps } from 'react'
import { cn } from '@/utils/cn'

export function Spinner({ className, ...props }: ComponentProps<'svg'>) {
  const { t } = useTranslation()
  return <LoaderCircle role="status" aria-label={t('loading')} className={cn('size-4 animate-spin', className)} {...props} />
}
