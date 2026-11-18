import { Button, Tooltip } from '@heroui/react'
import { Download } from 'lucide-react'
import { useTranslation } from 'react-i18next'

/** Export Payment Requests (AC-11 bản 15) is Đợt 2: the button is shown disabled with the tooltip "Đợt 2" (no exceljs yet). */
export function ExportLaterButton() {
  const { t } = useTranslation('finance')
  return <Tooltip delay={200}>
    <Tooltip.Trigger><span tabIndex={0} className="inline-flex" aria-label={`${t('reconcile.export')} (${t('reconcile.exportLater')})`}>
      <Button size="sm" variant="outline" isDisabled><Download className="size-4" aria-hidden="true" />{t('reconcile.export')}</Button>
    </span></Tooltip.Trigger>
    <Tooltip.Content>{t('reconcile.exportLater')}</Tooltip.Content>
  </Tooltip>
}
