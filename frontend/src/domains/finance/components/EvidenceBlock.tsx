import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { FileThumbnails } from '@/components/common/FileThumbnails'
import { ReasonBlock } from '@/components/common/DetailLayout'
import { showFeedback } from '@/services/feedbackStore'
import type { EvidenceFile, PaymentEvidence } from '@/types/finance'
import { formatDate, formatDateTime } from '@/utils/format'
import { DateTime } from '@/components/common/DateTime'
import { paymentApi } from '../api/paymentApi'

/** A URL the browser can load; anything else (empty, a path that needs the bearer token) is not. */
const canLoad = (url: string) => /^(blob:|data:|https?:\/\/)/.test(url)
/** Download path the server gives for a receipt (GET /payment-requests/{id}/evidence/{fileId}, UC-AC-09). */
const EVIDENCE_PATH = /\/payment-requests\/(\d+)\/evidence\/(\d+)$/

/**
 * Receipts of one submission, read through the API with the token and shown from local object URLs (revoked on unmount).
 * A file that cannot be read keeps no URL: its icon answers MSG-SL-23 when clicked. `files` comes from the query cache, so
 * it keeps its identity until the request is reloaded.
 */
function useEvidenceUrls(files: EvidenceFile[]) {
  const [urls, setUrls] = useState<Record<number, string>>({})
  useEffect(() => {
    let alive = true
    const created: string[] = []
    void Promise.all(files.map(async file => {
      if (canLoad(file.url)) return [file.id, file.url] as const
      const match = EVIDENCE_PATH.exec(file.url)
      if (!match) return null
      try {
        const url = URL.createObjectURL(await paymentApi.getEvidenceFile(Number(match[1]), Number(match[2])))
        created.push(url)
        return [file.id, url] as const
      } catch {
        return null
      }
    })).then(entries => {
      if (alive) setUrls(Object.fromEntries(entries.filter(entry => entry !== null)))
    })
    return () => {
      alive = false
      created.forEach(url => URL.revokeObjectURL(url))
    }
  }, [files])
  return urls
}

/** One evidence submission: who / when, transfer date, bank reference, note, files; the rejection for earlier ones (the current one is in the status line). */
export function EvidenceBlock({ evidence, showRejection = true }: { evidence: PaymentEvidence; showRejection?: boolean }) {
  const { t } = useTranslation('finance')
  const urls = useEvidenceUrls(evidence.files)
  const clicks = useRef(0)
  const open = (url: string | undefined) => {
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
          <FileThumbnails onOpen={index => open(urls[evidence.files[index].id])} items={evidence.files.map(file => ({
            key: String(file.id), name: file.name, kind: file.type === 'PDF' ? 'file' as const : 'image' as const, src: urls[file.id] ?? null,
          }))} />
        </DetailRow>
      </DetailRows>
    </div>
    {showRejection && evidence.rejectReason && <ReasonBlock empty="-" author={t('evidence.rejected', { by: evidence.rejectedBy ?? '-', at: formatDateTime(evidence.rejectedAt) })}>{evidence.rejectReason}</ReasonBlock>}
  </div>
}
