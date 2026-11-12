import { Alert, Button } from '@heroui/react'
import { Copy } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { showFeedback } from '@/services/feedbackStore'
import type { FactoryBankAccount } from '@/types/finance'

interface Props {
  /** From the system settings (GBR-SL-14, GBR-DE-10); null = not set up (MSG-SL-21). */
  account: FactoryBankAccount | null
  transferContent: string
  /** MSG-DE-10 (dealer) or MSG-SL-22 (Sales). */
  copiedMessage: string
}

/**
 * Factory bank account + transfer content of a payment request, with "Copy transfer content": copies the content and the
 * account (UC-SL-09 step 4.1, UC-DE-10 step 3.5). The values come from the server and are never typed by a user.
 */
export function BankTransferInstructions({ account, transferContent, copiedMessage }: Props) {
  const { t } = useTranslation('finance')
  const copy = async () => {
    const text = [transferContent, account && `${account.bankName} - ${account.accountNumber} - ${account.accountHolder}`].filter(Boolean).join('\n')
    try {
      await navigator.clipboard.writeText(text)
      showFeedback({ key: `copy:${Date.now()}`, status: 'success', message: copiedMessage })
    } catch { showFeedback({ key: `copy-fail:${Date.now()}`, status: 'danger', message: t('detail.copyFailed') }) }
  }

  if (!account) return <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{t('noBankAccount')}</Alert.Description></Alert.Content></Alert>
  return <DescriptionList columns={3}>
    <DescriptionItem label={t('detail.bank')}>{account.bankName}</DescriptionItem>
    <DescriptionItem label={t('detail.accountNumber')}><span className="font-semibold tabular-nums text-foreground">{account.accountNumber}</span></DescriptionItem>
    <DescriptionItem label={t('detail.accountHolder')}>{account.accountHolder}</DescriptionItem>
    <DescriptionItem label={t('detail.transferContent')} wide>
      <span className="inline-flex flex-wrap items-center gap-2"><span className="font-semibold tabular-nums text-foreground">{transferContent}</span>
        <Button size="sm" variant="outline" onPress={() => void copy()}><Copy size={13} aria-hidden="true" />{t('detail.copy')}</Button></span>
    </DescriptionItem>
  </DescriptionList>
}
