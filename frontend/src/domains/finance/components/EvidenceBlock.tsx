import { useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { FileThumbnails } from '@/components/common/FileThumbnails'
import { ReasonBlock } from '@/components/common/DetailLayout'
import { showFeedback } from '@/services/feedbackStore'
import type { PaymentEvidence } from '@/types/finance'
import { formatDate, formatDateTime } from '@/utils/format'
import { DateTime } from '@/components/common/DateTime'

/** A URL the browser can load; anything else (empty, a storage path of the server) is not. */
const canLoad = (url: string) => /^(blob:|data:|https?:\/\/)/.test(url)

/** One evidence submission: who / when, transfer date, bank reference, note, files; the rejection for earlier ones (the current one is in the status line). */
export function EvidenceBlock({ evidence, showRejection = true }: { evidence: PaymentEvidence; showRejection?: boolean }) {
  const { t } = useTranslation('finance')
  // The BE sends its storage path ("payment-evidence/…") and has no download endpoint yet (be-missing, Blocker), the mock has no
  // stored file: such a file shows an icon and answers MSG-SL-23, instead of opening a wrong page. It shows as a picture as soon
  // as `url` is loadable.
  const clicks = useRef(0)
  const open = (url: string) => {
    clicks.current += 1
    if (canLoad(url)) window.open(url, '_blank', 'noopener')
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
          <FileThumbnails onOpen={index => open(evidence.files[index].url)} items={evidence.files.map(file => ({
            key: String(file.id), name: file.name, kind: file.type === 'PDF' ? 'file' as const : 'image' as const, src: canLoad(file.url) ? file.url : null,
          }))} />
        </DetailRow>
      </DetailRows>
    </div>
    {showRejection && evidence.rejectReason && <ReasonBlock empty="-" author={t('evidence.rejected', { by: evidence.rejectedBy ?? '-', at: formatDateTime(evidence.rejectedAt) })}>{evidence.rejectReason}</ReasonBlock>}
  </div>
}
