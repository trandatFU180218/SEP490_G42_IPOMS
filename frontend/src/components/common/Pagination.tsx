import { useTranslation } from 'react-i18next'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from '@heroui/react'
import { formatNumber } from '@/utils/format'

interface PaginationProps {
  /** 0-based */
  page: number
  totalPages: number
  totalElements: number
  onPageChange: (page: number) => void
}

/** Total on the left, previous / page / next on the right; icon buttons keep a 40px target with labels. */
export function Pagination({ page, totalPages, totalElements, onPageChange }: PaginationProps) {
  const { t } = useTranslation()
  if (totalPages <= 1 && totalElements === 0) return null

  return (
    <nav aria-label={t('pagination')} className="table-footer mt-4 flex flex-wrap items-center justify-between gap-4 text-sm tabular-nums text-muted-foreground">
      <span aria-live="polite">{t('totalRecords', { count: totalElements, formattedCount: formatNumber(totalElements) })}</span>
      <div className="ml-auto flex items-center gap-1 rounded-lg border border-border bg-card p-1">
        <Button variant="ghost" isIconOnly size="sm" className="size-9 min-w-9" isDisabled={page <= 0} onPress={() => onPageChange(page - 1)} aria-label={t('previousPage')}>
          <ChevronLeft size={18} aria-hidden="true" />
        </Button>
        <span aria-live="polite" className="min-w-20 px-2 text-center text-foreground">{t('page', { page: page + 1, total: Math.max(totalPages, 1) })}</span>
        <Button variant="ghost" isIconOnly size="sm" className="size-9 min-w-9" isDisabled={page + 1 >= totalPages} onPress={() => onPageChange(page + 1)} aria-label={t('nextPage')}>
          <ChevronRight size={18} aria-hidden="true" />
        </Button>
      </div>
    </nav>
  )
}
