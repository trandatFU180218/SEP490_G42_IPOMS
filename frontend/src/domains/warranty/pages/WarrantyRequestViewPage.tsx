import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, Link, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { WarrantyRequestDetail } from '@/types/warranty'
import { formatDate, formatDateTime } from '@/utils/format'
import { OldLensBadge, ProcessingStatusBadge, RequestStatusBadge } from '../components/WarrantyStatusBadges'
import { useCancelWarrantyRequest, useWarrantyRequest } from '../hooks/useWarrantyRequests'

/**
 * Warranty request detail for the requester (UC-SL-16), Sales / Dealer / Branch, opened from the Warranty section of the
 * order detail. Request code, status, requested by / date; order, item, eyes, warranty valid until; defect group,
 * description, photos / videos (open full size); old lens. By status (GBR-SL-35): rejected by CS = reason, reviewed by /
 * at; accepted = ticket code, QC result (factory fault or not), final result set by QC with the eyes to rework or the
 * rejection reason, production status (Lab Leader approves production; nhóm chốt 10/11); cancelled. Internal QC
 * measurements are never shown. The account that submitted it can cancel while Submitted (GBR-SL-36): MSG-SL-52 →
 * MSG-SL-53, already handled by CS → MSG-SL-54 and reload.
 */
export function WarrantyRequestViewPage() {
  const { t } = useTranslation('warranty'); const { user } = useAuth()
  const params = useParams()
  const orderId = Number(params.orderId), requestId = Number(params.requestId)
  const { data: request, isLoading, error, refetch } = useWarrantyRequest(requestId)
  const cancel = useCancelWarrantyRequest()
  const [confirm, setConfirm] = useState(false)
  const back = { to: generatePath(ROUTES.ORDER_DETAIL, { orderId: String(orderId) }), label: t('requester.backToOrder') }

  if (isLoading) return <PageHeader title={t('requester.loading')} back={back} />
  if (error || !request || request.orderId !== orderId) return <><PageHeader title={t('requester.detailTitle')} back={back} /><EmptyState title={t('requester.notFound')} /></>
  const canCancel = request.requestStatus === 'SUBMITTED' && request.submittedBy === user?.fullName

  const doCancel = () => cancel.mutate({ requestId }, {
    onSuccess: () => { setConfirm(false); showFeedback({ key: `warranty-cancel:${requestId}`, status: 'success', message: t('requester.cancelled', { code: request.requestCode }) }) },
    onError: failure => {
      setConfirm(false)
      const locked = failure instanceof ApiError && failure.code === 'WARRANTY_REQUEST_LOCKED'
      showFeedback({ key: `warranty-cancel-fail:${requestId}:${failure.message}`, status: 'danger',
        message: locked ? t('requester.cannotCancel', { code: request.requestCode, status: t(`requestStatus.${failure.message}`, { defaultValue: failure.message }) }) : failure.message })
      void refetch()
    },
  })

  return <>
    <PageHeader title={t('requester.titleCode', { code: request.requestCode })} back={back}
      meta={<><RequestStatusBadge status={request.requestStatus} />{request.requestStatus === 'ACCEPTED' && <ProcessingStatusBadge status={request.processingStatus} />}</>}
      actions={canCancel ? <Button variant="danger-soft" onPress={() => setConfirm(true)}>{t('requester.cancelRequest')}</Button> : undefined} />
    <Outcome request={request} />
    <Section title={t('requester.info')}>
      <DescriptionList columns={4}>
        <DescriptionItem label={t('requester.columns.code')}><span className="font-semibold tabular-nums text-foreground">{request.requestCode}</span></DescriptionItem>
        <DescriptionItem label={t('requester.requestedBy')}>{request.submittedBy}<span className="block tabular-nums text-muted-foreground">{formatDateTime(request.submittedAt)}</span></DescriptionItem>
        <DescriptionItem label={t('requester.order')}><Link className="order-code order-code--link tabular-nums hover:underline" to={back.to}>{request.orderCode}</Link></DescriptionItem>
        <DescriptionItem label={t('requester.validUntilLabel')}><span className="tabular-nums">{formatDate(request.warrantyValidUntil)}</span></DescriptionItem>
        <DescriptionItem label={t('requester.item')}>{request.itemLabel}</DescriptionItem>
        <DescriptionItem label={t('requester.eyes')}>{request.defectEyes.map(eye => t(`requester.eye.${eye}`)).join(' + ')}</DescriptionItem>
        <DescriptionItem label={t('summary.defectGroup')}>{t(`defectGroups.${request.defectGroup}`, { defaultValue: request.defectGroup || '-' })}</DescriptionItem>
        <DescriptionItem label={t('requester.oldLens')}><OldLensBadge status={request.oldLensStatus} /></DescriptionItem>
        <DescriptionItem label={t('requester.description')} wide>{request.description}</DescriptionItem>
      </DescriptionList>
    </Section>
    <Section title={t('requester.media')}>
      {request.media.length ? <ul className="flex flex-wrap gap-3">{request.media.map(file => <li key={file.id}>
        <a href={file.url} target="_blank" rel="noopener noreferrer" className="block overflow-hidden rounded-md border border-border" aria-label={t('requester.openMedia')}>
          {file.type === 'VIDEO' ? <video src={file.url} className="h-28 w-40 object-cover" muted /> : <img src={file.url} alt="" className="h-28 w-40 object-cover" />}
        </a></li>)}</ul> : <p className="text-muted-foreground">-</p>}
    </Section>
    <ConfirmDialog open={confirm} title={t('requester.cancelTitle')} tone="danger" busy={cancel.isPending} message={t('requester.cancelConfirm', { code: request.requestCode })}
      confirmLabel={t('requester.cancelRequest')} cancelLabel={t('requester.back')} onConfirm={doCancel} onClose={() => setConfirm(false)} />
  </>
}

/** Result of the request so far, by status (GBR-SL-35). */
function Outcome({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  if (request.requestStatus === 'SUBMITTED') return <div className="mb-5"><Alert status="accent"><Alert.Indicator /><Alert.Content>
    <Alert.Description>{t('requester.waitingCs')}</Alert.Description></Alert.Content></Alert></div>
  if (request.requestStatus === 'CANCELLED') return <div className="mb-5"><Alert status="default"><Alert.Indicator /><Alert.Content>
    <Alert.Description>{t('requester.cancelledNote')}</Alert.Description></Alert.Content></Alert></div>
  if (request.requestStatus === 'REJECTED_BY_CS') return <div className="mb-5"><Alert status="danger"><Alert.Indicator /><Alert.Content>
    <Alert.Title>{t('requester.rejectedBy', { by: request.csReview?.reviewedBy ?? '-', at: formatDateTime(request.csReview?.reviewedAt) })}</Alert.Title>
    <Alert.Description>{request.csReview?.reason ?? '-'}</Alert.Description></Alert.Content></Alert></div>
  // Accepted (flow of the group, 10/11): QC sets the final result (free / chargeable / rejected) and the eyes to rework;
  // the Lab Leader then approves production (IN_PRODUCTION); closed after delivery or when the dealer declines the price.
  const result = request.qcResult
  return <Section title={t('requester.progress')}>
    <DescriptionList columns={3}>
      <DescriptionItem label={t('requester.ticket')}><span className="tabular-nums">{request.ticketCode}</span></DescriptionItem>
      <DescriptionItem label={t('requester.qcResult')}>{request.faultAttribution ? t(`requester.fault.${request.faultAttribution}`) : t('requester.qcPending')}</DescriptionItem>
      <DescriptionItem label={t('requester.decision')}>{result
        ? <>{t(`result.${result}`)}<span className="block tabular-nums text-muted-foreground">{formatDateTime(request.qcVerifiedAt)}</span></>
        : t('requester.decisionPending')}</DescriptionItem>
      {result && result !== 'REJECTED' && <DescriptionItem label={t('requester.reworkEyes')}>{(request.eyesToRework ?? []).map(eye => t(`requester.eye.${eye}`)).join(' + ') || '-'}</DescriptionItem>}
      <DescriptionItem label={t('requester.processing')}><ProcessingStatusBadge status={request.processingStatus} />
        {request.closure && <span className="block text-muted-foreground">{t(`closureShort.${request.closure.outcome}`)}</span>}</DescriptionItem>
      {result === 'REJECTED' && request.qc?.rejectReason && <DescriptionItem label={t('requester.decisionNote')} wide>{request.qc.rejectReason}</DescriptionItem>}
      {result === 'CHARGEABLE' && <DescriptionItem label={t('requester.decisionNote')} wide><span className="text-muted-foreground">{t('requester.chargeableNote')}</span></DescriptionItem>}
    </DescriptionList>
  </Section>
}
