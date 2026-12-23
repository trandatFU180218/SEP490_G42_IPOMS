import { Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, generatePath } from 'react-router'
import { ROUTES } from '@/constants/routes'
import { ORDER_STATUS } from '@/types/order'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { isConflictError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { WarrantyHistory, WarrantyRequestSummary } from '@/domains/warranty/components/WarrantyRequestSummary'
import {
  canAcceptOrReject,
  canProcessChargeable,
  canUpdateRequestInfo,
  oldLensNextStatuses,
} from '@/domains/warranty/constants/warrantyPolicy'
import {
  useAcceptWarrantyRequest,
  useDeclineChargeable,
  useRejectWarrantyRequest,
  useWarrantyRequest,
} from '@/domains/warranty/hooks/useWarrantyRequests'
import { ChargeableReworkDialog } from './ChargeableReworkDialog'
import { ReasonDialog } from './ReasonDialog'
import { UpdateWarrantyRequestDialog } from '@/domains/warranty/components/UpdateWarrantyRequestDialog'
import { OldLensDialog } from './WarrantyRequestDialogs'

type Dialog = 'reject' | 'update' | 'oldLens' | 'warrantyOrder' | 'decline' | null

/**
 * One request inside Ticket Detail (UC-CS-05 step 7): claim, CS / QC / Lab Leader results, price and history, with
 * the actions allowed for its status: Accept / Reject (UC-CS-11), Update information / old lens (UC-CS-06),
 * Process Chargeable Remake (UC-CS-14: create the "-BH" warranty order, or record that the dealer declined).
 */
export function WarrantyRequestPanel({ requestId }: { requestId: number }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const detail = useWarrantyRequest(requestId)
  const accept = useAcceptWarrantyRequest()
  const reject = useRejectWarrantyRequest()
  const decline = useDeclineChargeable()
  const [dialog, setDialog] = useState<Dialog>(null)
  const request = detail.data
  const close = () => setDialog(null)
  const onConflict = (error: Error) => {
    if (isConflictError(error)) showFeedback({ key: `warranty-conflict-${Date.now()}`, status: 'danger', message: errorMessage(error) })
  }

  if (detail.isLoading) return <p className="text-sm text-muted-foreground">{t('loading')}</p>
  if (detail.error) return <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} />
  if (!request) return null

  const reviewable = canAcceptOrReject(request)
  return (
    <section className="grid gap-5 section-panel p-4 sm:p-5" aria-label={request.requestCode}>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="text-lg font-semibold">{request.requestCode}</h2>
        <div className="flex flex-wrap gap-2">
          {canUpdateRequestInfo(request, 'CS') && (
            <Button size="sm" variant="outline" onPress={() => setDialog('update')}>
              {t('actions.addCsNote')}
            </Button>
          )}
          {oldLensNextStatuses(request).length > 0 && (
            <Button size="sm" variant="outline" onPress={() => setDialog('oldLens')}>
              {t('actions.updateOldLens')}
            </Button>
          )}
          {canProcessChargeable(request) && (
            <>
              <Button size="sm" variant="outline" onPress={() => setDialog('decline')}>
                {t('chargeable.decline')}
              </Button>
              <Button size="sm" variant="primary" onPress={() => setDialog('warrantyOrder')}>
                {t('chargeable.create')}
              </Button>
            </>
          )}
          {reviewable && (
            <>
              <Button size="sm" variant="danger" onPress={() => setDialog('reject')} isDisabled={accept.isPending}>
                {t('actions.reject')}
              </Button>
              <Button
                size="sm"
                variant="primary"
                className="button--success"
                isPending={accept.isPending}
                onPress={() =>
                  accept.mutate(
                    { requestId: request.id },
                    {
                      onSuccess: () =>
                        showFeedback({ key: `warranty-accepted-${request.id}-${Date.now()}`, status: 'success', message: t('saved') }),
                      onError: onConflict,
                    },
                  )
                }
              >
                {t('actions.accept')}
              </Button>
            </>
          )}
        </div>
      </div>
      {accept.error && !isConflictError(accept.error) && (
        <FeedbackNotice status="danger" message={errorMessage(accept.error)} eventKey={accept.failureCount} />
      )}
      {reviewable && <p className="text-xs text-muted-foreground">{t('request.reviewHint')}</p>}

      <WarrantyRequestSummary request={request} />

      {canProcessChargeable(request) && <p className="text-xs text-muted-foreground">{t('chargeable.hint')}</p>}
      {request.warrantyOrder && (
        <p className="rounded-md border border-border p-3 text-sm">
          {t('chargeable.linkedOrder', { code: request.warrantyOrder.orderCode })}
          {/* UC-CS-14 step 8.1: the order detail shows why it was returned and lets CS withdraw it. */}
          {request.warrantyOrder.status === ORDER_STATUS.RETURNED && <>
            {' · '}{t('chargeable.linkedOrderReturned')}{' '}
            <Link className="order-code--link hover:underline" to={generatePath(ROUTES.ORDER_DETAIL, { orderId: String(request.warrantyOrder.id) })}>
              {t('chargeable.openOrder')}
            </Link>
          </>}
        </p>
      )}
      {request.release && (
        <p className="text-sm text-muted-foreground">
          {t('request.reworkOrder', { order: request.release.orderCode, job: request.release.jobNumber })}
        </p>
      )}

      <WarrantyHistory entries={request.history} />

      {/* TODO(BE-V11): no notification table in DB V11; the text "the requester is notified" depends on the BE (gap B21). */}
      <ReasonDialog
        open={dialog === 'reject'}
        onClose={close}
        title={t('reject.title')}
        description={t('reject.description', { code: request.requestCode })}
        reasonLabel={t('reject.reason')}
        confirmLabel={t('actions.reject')}
        isPending={reject.isPending}
        error={reject.error && !isConflictError(reject.error) ? reject.error : null}
        failureCount={reject.failureCount}
        onSubmit={reason =>
          reject.mutate(
            { requestId: request.id, reason },
            {
              onSuccess: () => {
                showFeedback({ key: `warranty-rejected-${request.id}-${Date.now()}`, status: 'success', message: t('saved') })
                close()
              },
              onError: error => {
                onConflict(error)
                if (isConflictError(error)) close()
              },
            },
          )
        }
      />
      <UpdateWarrantyRequestDialog request={request} editor="CS" open={dialog === 'update'} onClose={close} />
      <OldLensDialog request={request} open={dialog === 'oldLens'} onClose={close} />
      <ChargeableReworkDialog request={request} open={dialog === 'warrantyOrder'} onClose={close} />
      <ReasonDialog
        open={dialog === 'decline'}
        onClose={close}
        title={t('chargeable.declineTitle')}
        description={t('chargeable.declineDescription', { code: request.requestCode })}
        reasonLabel={t('chargeable.declineReason')}
        confirmLabel={t('chargeable.decline')}
        isPending={decline.isPending}
        error={decline.error && !isConflictError(decline.error) ? decline.error : null}
        failureCount={decline.failureCount}
        onSubmit={reason =>
          decline.mutate(
            { requestId: request.id, version: request.version ?? 0, reason },
            {
              onSuccess: () => {
                showFeedback({ key: `warranty-declined-${request.id}-${Date.now()}`, status: 'success', message: t('saved') })
                close()
              },
              onError: error => {
                onConflict(error)
                if (isConflictError(error)) close()
              },
            },
          )
        }
      />
    </section>
  )
}
