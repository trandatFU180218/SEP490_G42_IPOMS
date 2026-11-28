import { Button } from '@heroui/react'
import { FileText, ImageIcon } from 'lucide-react'
import { useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { ReasonBlock } from '@/components/common/DetailLayout'
import { showFeedback } from '@/services/feedbackStore'
import type { PaymentEvidence } from '@/types/finance'
import { formatDate, formatDateTime } from '@/utils/format'
import { DateTime } from '@/components/common/DateTime'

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
  // User 19/11: two columns of label / value rows (transfer | files and note); a rejection as a quote with who rejected it.
  return <div className="grid gap-4">
    <div className="detail-groups" data-columns="2">
      <DetailRows>
        <DetailRow label={t('evidence.submittedBy')}>{evidence.submittedBy}<span className="block tabular-nums text-muted-foreground"><DateTime value={evidence.submittedAt} /></span></DetailRow>
        <DetailRow label={t('evidence.transferDate')} numeric>{formatDate(evidence.transferDate)}</DetailRow>
        <DetailRow label={t('evidence.bankReference')}><span className="font-semibold tabular-nums">{evidence.bankReference}</span></DetailRow>
        <DetailRow label={t('evidence.note')}>{evidence.note}</DetailRow>
      </DetailRows>
      {/* Files alone in their block: a row of buttons next to a text value would not line up with it (user 26/11). */}
      <DetailRows>
        <DetailRow label={t('evidence.files')}>
          <ul className="flex flex-wrap gap-2">{evidence.files.map(file => <li key={file.id}>
            <Button size="sm" variant="outline" onPress={() => open(file.url)}>{file.type === 'PDF' ? <FileText size={14} aria-hidden="true" /> : <ImageIcon size={14} aria-hidden="true" />}{file.name}</Button>
          </li>)}</ul>
        </DetailRow>
      </DetailRows>
    </div>
    {showRejection && evidence.rejectReason && <ReasonBlock empty="-" author={t('evidence.rejected', { by: evidence.rejectedBy ?? '-', at: formatDateTime(evidence.rejectedAt) })}>{evidence.rejectReason}</ReasonBlock>}
  </div>
}
