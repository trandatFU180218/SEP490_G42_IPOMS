import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { OrderCodeLabel } from '@/components/common/OrderCodeLabel'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { WarrantyRequestDetail } from '@/types/warranty'
import { formatDateTime } from '@/utils/format'
import { WarrantyRequestSummary } from '@/domains/warranty/components/WarrantyRequestSummary'
import { canApproveProduction, releaseBlockReason } from '@/domains/warranty/constants/warrantyPolicy'
import { useReleaseWarranty, useWarrantyRequest } from '@/domains/warranty/hooks/useWarrantyRequests'

/**
 * Warranty production (UC-LL-12, file 00 §5 update 03/12/2026): every Free and Chargeable claim runs on its own "-BH" order.
 * QC's Free result makes the 0 VND "-BH" order at RECEIVED; the Lab Leader opens it and sets it up and releases it on
 * Order Setup like any order (JOB, blank, stages pre-filled from the original order). No price or dealer name (GBR-CM-05).
 */
export function WarrantyReleaseDialog({ requestId, onClose }: { requestId: number | null; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const detail = useWarrantyRequest(requestId)
  const request = detail.data
  return <DetailPanel size="lg" open={requestId !== null} onClose={onClose} title={t('release.title')}>
    <div className="grid gap-6">
      {detail.isLoading && <p className="text-sm text-muted-foreground">{t('loading')}</p>}
      {detail.error && <FeedbackNotice status="danger" message={errorMessage(detail.error)} eventKey={detail.errorUpdatedAt} />}
      {request && <>
        <WarrantyRequestSummary request={request} hideParties />
        <ReleaseFacts request={request} />
        <WarrantyOrderAction key={request.id} request={request} onClose={onClose} />
      </>}
    </div>
  </DetailPanel>
}

/** QC result and eyes to rework (read-only). */
function ReleaseFacts({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  return <DescriptionList columns={3}>
    <DescriptionItem label={t('release.result')}>{request.qcResult ? t(`result.${request.qcResult}`) : '-'}</DescriptionItem>
    <DescriptionItem label={t('release.eyes')}>{(request.eyesToRework ?? []).map(eye => t(`eyes.${eye}`)).join(', ') || '-'}</DescriptionItem>
    <DescriptionItem label={t('release.order')}>{request.warrantyOrder ? <OrderCodeLabel size="sm" code={request.warrantyOrder.orderCode} /> : '-'}</DescriptionItem>
  </DescriptionList>
}

/** Open the "-BH" order on Order Setup, or make it when the QC step did not (POST /release, no body, idempotent). */
function WarrantyOrderAction({ request, onClose }: { request: WarrantyRequestDetail; onClose: () => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const navigate = useNavigate()
  const errorMessage = useApiErrorMessage()
  const create = useReleaseWarranty()
  const openSetup = (orderId: number) => navigate(generatePath(ROUTES.PRODUCTION_ORDER_SETUP, { orderId: String(orderId) }))
  const order = request.warrantyOrder
  const block = releaseBlockReason(request)

  const createOrder = () => {
    create.mutateAsync({ requestId: request.id }).then(
      updated => { if (updated.warrantyOrder) openSetup(updated.warrantyOrder.id); else onClose() },
      () => undefined,
    )
  }

  if (request.release) {
    return <p className="rounded-md border border-border p-3 text-sm">
      {t('release.releasedText', { by: request.release.releasedBy, at: formatDateTime(request.release.releasedAt), order: request.release.orderCode, job: request.release.jobNumber })}
    </p>
  }

  return <div className="grid gap-4 border-t border-border pt-5">
    {create.error && <FeedbackNotice status="danger" message={errorMessage(create.error)} eventKey={create.failureCount} />}
    <p className="text-sm text-muted-foreground">
      {order ? t('release.orderReady', { code: order.orderCode }) : canApproveProduction(request) ? t('release.orderMissing') : t(block ?? 'release.blocked.notApproved')}
    </p>
    <div className="dialog-actions flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={create.isPending}>{tc('close')}</Button>
      {order && <Button variant="primary" onPress={() => openSetup(order.id)}>{t('release.openSetup')}</Button>}
      {!order && canApproveProduction(request) && <Button variant="primary" isPending={create.isPending} onPress={createOrder}>{t('release.createOrder')}</Button>}
    </div>
  </div>
}
