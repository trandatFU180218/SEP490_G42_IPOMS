import { Button } from '@heroui/react'
import { FileText, ImageIcon } from 'lucide-react'
import { useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { showFeedback } from '@/services/feedbackStore'
import type { PaymentEvidence } from '@/types/finance'
import { formatDate, formatDateTime } from '@/utils/format'

/** One evidence submission: who / when, transfer date, bank reference, note, files; the rejection for earlier ones (the current one is in the status line). */
export function EvidenceBlock({ evidence, showRejection = true }: { evidence: PaymentEvidence; showRejection?: boolean }) {
  const { t } = useTranslation('finance')
  // The mock has no stored file; a missing URL answers MSG-SL-23 like a file that cannot be loaded.
  const clicks = useRef(0)
  const open = (url: string) => {
    clicks.current += 1
    if (url) window.open(url, '_blank', 'noopener')
    else showFeedback({ key: `file:${evidence.id}:${clicks.current}`, status: 'danger', message: t('evidence.fileError') })
  }
  return <DescriptionList columns={3}>
    <DescriptionItem label={t('evidence.submittedBy')}>{evidence.submittedBy}<span className="block tabular-nums text-muted-foreground">{formatDateTime(evidence.submittedAt)}</span></DescriptionItem>
    <DescriptionItem label={t('evidence.transferDate')}><span className="tabular-nums">{formatDate(evidence.transferDate)}</span></DescriptionItem>
    <DescriptionItem label={t('evidence.bankReference')}><span className="font-semibold tabular-nums text-foreground">{evidence.bankReference}</span></DescriptionItem>
    <DescriptionItem label={t('evidence.files')} wide>
      <ul className="flex flex-wrap gap-2">{evidence.files.map(file => <li key={file.id}>
        <Button size="sm" variant="outline" onPress={() => open(file.url)}>{file.type === 'PDF' ? <FileText size={14} aria-hidden="true" /> : <ImageIcon size={14} aria-hidden="true" />}{file.name}</Button>
      </li>)}</ul>
    </DescriptionItem>
    <DescriptionItem label={t('evidence.note')}>{evidence.note ?? '-'}</DescriptionItem>
    {showRejection && evidence.rejectReason && <DescriptionItem label={t('evidence.rejected', { by: evidence.rejectedBy ?? '-', at: formatDateTime(evidence.rejectedAt) })} wide>
      <span className="text-danger">{evidence.rejectReason}</span></DescriptionItem>}
  </DescriptionList>
}
