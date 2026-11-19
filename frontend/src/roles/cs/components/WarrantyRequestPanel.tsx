import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { formatCurrency } from '@/utils/format'
import { WarrantyHistory, WarrantyRequestSummary } from '@/domains/warranty/components/WarrantyRequestSummary'
import { canAcceptOrReject, canQuote, canUpdateRequestInfo, oldLensNextStatuses } from '@/domains/warranty/constants/warrantyPolicy'
import { useAcceptWarrantyRequest, useRejectWarrantyRequest, useWarrantyRequest } from '@/domains/warranty/hooks/useWarrantyRequests'
import { ChargeableReworkDialog } from './ChargeableReworkDialog'
import { ReasonDialog } from './ReasonDialog'
import { OldLensDialog, UpdateRequestDialog } from './WarrantyRequestDialogs'

type Dialog = 'reject' | 'update' | 'oldLens' | 'quote' | null
const conflict = (error: unknown) => error instanceof ApiError && error.status === 409

/**
 * One request inside Ticket Detail (UC-CS-05 step 7): claim, CS / QC / Lab Leader results, price and history, with
 * the actions allowed for its status: Accept / Reject (UC-CS-11), Update information / old lens (UC-CS-06),
 * Process Chargeable Rework (UC-CS-14).
 */
export function WarrantyRequestPanel({ requestId }: { requestId: number }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const detail = useWarrantyRequest(requestId)
  const accept = useAcceptWarrantyRequest()
  const reject = useRejectWarrantyRequest()
  const [dialog, setDialog] = useState<Dialog>(null)
  const request = detail.data
  const close = () => setDialog(null)
  const onConflict = (error: Error) => { if (conflict(error)) showFeedback({ key: `warranty-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) }) }

  if (detail.isLoading) return <p className="text-sm text-muted-foreground">{t('loading')}</p>
  if (detail.error) return <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} />
  if (!request) return null

  const reviewable = canAcceptOrReject(request)
  const pricing = request.pricing
  return <section className="grid gap-5 section-panel p-4 sm:p-5" aria-label={request.requestCode}>
    <div className="flex flex-wrap items-center justify-between gap-3">
      <h2 className="text-lg font-semibold">{request.requestCode}</h2>
      <div className="flex flex-wrap gap-2">
        {canUpdateRequestInfo(request) && <Button size="sm" variant="outline" onPress={() => setDialog('update')}>{t('actions.updateInfo')}</Button>}
        {oldLensNextStatuses(request).length > 0 && <Button size="sm" variant="outline" onPress={() => setDialog('oldLens')}>{t('actions.updateOldLens')}</Button>}
        {canQuote(request) && <Button size="sm" variant="primary" onPress={() => setDialog('quote')}>{t('actions.processChargeable')}</Button>}
        {reviewable && <>
          <Button size="sm" variant="danger" onPress={() => setDialog('reject')} isDisabled={accept.isPending}>{t('actions.reject')}</Button>
          <Button size="sm" variant="primary" className="button--success" isPending={accept.isPending} onPress={() => accept.mutate({ requestId: request.id }, {
            onSuccess: () => showFeedback({ key: `warranty-accepted-${request.id}-${Date.now()}`, status: 'success', message: t('saved') }),
            onError: onConflict,
          })}>{t('actions.accept')}</Button>
        </>}
      </div>
    </div>
    {accept.error && !conflict(accept.error) && <FeedbackNotice status="danger" message={errorMessage(accept.error)} eventKey={accept.failureCount} />}
    {reviewable && <p className="text-xs text-muted-foreground">{t('request.reviewHint')}</p>}

    <WarrantyRequestSummary request={request} />

    {pricing && <section className="grid gap-2 rounded-md border border-border p-3 text-sm" aria-label={t('quote.title')}>
      <p className="font-medium">{t('quote.title')}</p>
      <p>{t(`pricing.${pricing.type}`)} · <span className="tabular-nums">{request.finalAmount === null ? t('quote.notFinal') : formatCurrency(request.finalAmount)}</span>
        {pricing.preferentialApproval && ` · ${t(`preferential.${pricing.preferentialApproval}`)}`}
        {request.dealerResponse && ` · ${t('release.dealer')}: ${t(`dealerResponse.${request.dealerResponse}`)}`}</p>
      {request.release && <p className="text-muted-foreground">{t('request.reworkOrder', { order: request.release.orderCode, job: request.release.jobNumber })}</p>}
    </section>}

    <WarrantyHistory entries={request.history} />

    {/* TODO(BE-V11): no notification table in DB V11; the text "the requester is notified" depends on the BE (gap B21). */}
    <ReasonDialog open={dialog === 'reject'} onClose={close} title={t('reject.title')} description={t('reject.description', { code: request.requestCode })}
      reasonLabel={t('reject.reason')} confirmLabel={t('actions.reject')} isPending={reject.isPending}
      error={reject.error && !conflict(reject.error) ? reject.error : null} failureCount={reject.failureCount}
      onSubmit={reason => reject.mutate({ requestId: request.id, reason }, {
        onSuccess: () => { showFeedback({ key: `warranty-rejected-${request.id}-${Date.now()}`, status: 'success', message: t('saved') }); close() },
        onError: error => { onConflict(error); if (conflict(error)) close() },
      })} />
    <UpdateRequestDialog request={request} open={dialog === 'update'} onClose={close} />
    <OldLensDialog request={request} open={dialog === 'oldLens'} onClose={close} />
    <ChargeableReworkDialog request={request} open={dialog === 'quote'} onClose={close} />
  </section>
}
