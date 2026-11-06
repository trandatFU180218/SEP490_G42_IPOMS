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

export function Pagination({ page, totalPages, totalElements, onPageChange }: PaginationProps) {
  const { t } = useTranslation()
  if (totalPages <= 1 && totalElements === 0) return null

  return (
    <div className="mt-4 flex flex-wrap items-center justify-between gap-4 tabular-nums text-sm text-muted-foreground">
      <span>{t('totalRecords', { count: totalElements, formattedCount: formatNumber(totalElements) })}</span>
      <div className="flex items-center gap-2">
        <Button
          variant="outline"
          isIconOnly size="sm"
          isDisabled={page <= 0}
          onPress={() => onPageChange(page - 1)}
          aria-label={t('previousPage')}
        >
          <ChevronLeft />
        </Button>
        <span>
          {t('page', { page: page + 1, total: Math.max(totalPages, 1) })}
        </span>
        <Button
          variant="outline"
          isIconOnly size="sm"
          isDisabled={page + 1 >= totalPages}
          onPress={() => onPageChange(page + 1)}
          aria-label={t('nextPage')}
        >
          <ChevronRight />
        </Button>
      </div>
    </div>
  )
}
