import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, Link, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { DetailAside, DetailLayout, DetailTimeline, ReasonBlock, SummaryRows, type TimelineStep } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { WarrantyRequestDetail } from '@/types/warranty'
import { formatDate, formatDateTime } from '@/utils/format'
import { UpdateWarrantyRequestDialog } from '../components/UpdateWarrantyRequestDialog'
import { OldLensBadge, ProcessingStatusBadge, RequestStatusBadge } from '../components/WarrantyStatusBadges'
import { canUpdateRequestInfo } from '../constants/warrantyPolicy'
import { useCancelWarrantyRequest, useWarrantyRequest } from '../hooks/useWarrantyRequests'
import { DateTime } from '@/components/common/DateTime'

/**
 * Warranty request detail for the requester (UC-SL-16), Sales / Dealer / Branch, opened from the Warranty section of the
 * order detail. Request code, status, requested by / date; order, item, eyes, warranty valid until; defect group,
 * description, photos / videos (open full size); old lens. By status (GBR-SL-35): rejected by CS = reason, reviewed by /
 * at; accepted = ticket code, QC result (factory fault or not), final result set by QC with the eyes to rework or the
 * rejection reason, production status (Lab Leader approves production; nhóm chốt 10/11); cancelled. Internal QC
 * measurements are never shown. The account that submitted it can cancel while Submitted (GBR-SL-36): MSG-SL-52 →
 * MSG-SL-53, already handled by CS → MSG-SL-54 and reload. UC-SL-18 (BE develop 3447217): the requester edits the request
 * while Submitted, or adds a note and photos while it waits for QC.
 */
export function WarrantyRequestViewPage() {
  const { t } = useTranslation('warranty'); const { user } = useAuth(); const errorMessage = useApiErrorMessage()
  const params = useParams()
  const orderId = Number(params.orderId), requestId = Number(params.requestId)
  const { data: request, isLoading, error, refetch } = useWarrantyRequest(requestId)
  const cancel = useCancelWarrantyRequest()
  const [confirm, setConfirm] = useState(false)
  const [editing, setEditing] = useState(false)
  const back = { to: `${generatePath(ROUTES.ORDER_DETAIL, { orderId: String(orderId) })}?tab=warranty`, label: t('requester.backToOrder') }

  if (isLoading) return <PageHeader title={t('requester.loading')} back={back} />
  if (error || !request || request.orderId !== orderId) return <><PageHeader title={t('requester.detailTitle')} back={back} /><EmptyState title={t('requester.notFound')} /></>
  const canCancel = request.requestStatus === 'SUBMITTED' && request.submittedBy === user?.fullName
  const canEdit = canUpdateRequestInfo(request, 'REQUESTER')

  const doCancel = () => cancel.mutate({ requestId }, {
    onSuccess: () => { setConfirm(false); showFeedback({ key: `warranty-cancel:${requestId}`, status: 'success', message: t('requester.cancelled', { code: request.requestCode }) }) },
    onError: failure => {
      setConfirm(false)
      const locked = failure instanceof ApiError && failure.code === 'WARRANTY_REQUEST_LOCKED'
      showFeedback({ key: `warranty-cancel-fail:${requestId}:${failure.message}`, status: 'danger',
        message: locked ? t('requester.cannotCancel', { code: request.requestCode }) : errorMessage(failure) })
      void refetch()
    },
  })

  return <>
    <PageHeader title={t('requester.titleCode', { code: request.requestCode })} back={back}
      meta={<><RequestStatusBadge status={request.requestStatus} />{request.requestStatus === 'ACCEPTED' && <ProcessingStatusBadge status={request.processingStatus} />}</>}
      actions={canEdit || canCancel ? <>
        {canEdit && <Button variant="outline" onPress={() => setEditing(true)}>{t('actions.updateInfo')}</Button>}
        {canCancel && <Button variant="danger-soft" onPress={() => setConfirm(true)}>{t('requester.cancelRequest')}</Button>}
      </> : undefined} />
    <Outcome request={request} />
    {/* User 19/11 redesign: facts on the left (request, order and lens, defect, description, media), progress timeline with the
        QC result on the right. */}
    <DetailLayout aside={<WarrantyProgress request={request} />}>
      <Section title={t('requester.info')}>
        <DetailGroups>
          <DetailGroup title={t('requester.groups.request')}>
            <DetailRow label={t('requester.columns.code')}><span className="font-semibold tabular-nums">{request.requestCode}</span></DetailRow>
            <DetailRow label={t('requester.requestedBy')}>{request.submittedBy}<span className="block tabular-nums text-muted-foreground"><DateTime value={request.submittedAt} /></span></DetailRow>
            <DetailRow label={t('requester.order')}><Link className="order-code order-code--link tabular-nums hover:underline" to={back.to}>{request.orderCode}</Link></DetailRow>
            <DetailRow label={t('requester.validUntilLabel')} numeric>{formatDate(request.warrantyValidUntil)}</DetailRow>
          </DetailGroup>
          <DetailGroup title={t('requester.groups.defect')}>
            <DetailRow label={t('requester.item')}>{request.itemLabel}</DetailRow>
            <DetailRow label={t('requester.eyes')}>{request.defectEyes.map(eye => t(`requester.eye.${eye}`)).join(' + ')}</DetailRow>
            <DetailRow label={t('summary.defectGroup')}>{t(`defectGroups.${request.defectGroup}`, { defaultValue: request.defectGroup || '-' })}</DetailRow>
            <DetailRow label={t('requester.oldLens')}><OldLensBadge status={request.oldLensStatus} /></DetailRow>
          </DetailGroup>
        </DetailGroups>
      </Section>
      <Section title={t('requester.description')}>
        <ReasonBlock empty="-" author={<>{request.submittedBy} · <DateTime value={request.submittedAt} /></>}>{request.description}</ReasonBlock>
      </Section>
      {request.qcResult === 'REJECTED' && request.qc?.rejectReason && <Section title={t('requester.decisionNote')}>
        <ReasonBlock empty="-" author={<DateTime value={request.qcVerifiedAt} />}>{request.qc.rejectReason}</ReasonBlock>
      </Section>}
      <Section title={t('requester.media')}>
        {request.media.length ? <ul className="flex flex-wrap gap-3">{request.media.map(file => <li key={file.id}>
          <a href={file.url} target="_blank" rel="noopener noreferrer" className="block overflow-hidden rounded-md border border-border" aria-label={t('requester.openMedia')}>
            {file.type === 'VIDEO' ? <video src={file.url} className="h-28 w-40 object-cover" muted /> : <img src={file.url} alt="" className="h-28 w-40 object-cover" />}
          </a></li>)}</ul> : <p className="text-muted-foreground">-</p>}
      </Section>
    </DetailLayout>
    <UpdateWarrantyRequestDialog request={request} editor="REQUESTER" open={editing} onClose={() => setEditing(false)} />
    <ConfirmDialog open={confirm} title={t('requester.cancelTitle')} tone="danger" busy={cancel.isPending} message={t('requester.cancelConfirm', { code: request.requestCode })}
      confirmLabel={t('requester.cancelRequest')} cancelLabel={t('requester.back')} onConfirm={doCancel} onClose={() => setConfirm(false)} />
  </>
}

/** Result of the request so far as a status line (GBR-SL-35): waiting for CS, cancelled, rejected by CS. Accepted → the progress card. */
function Outcome({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  if (request.requestStatus === 'SUBMITTED') return <div className="mb-5"><Alert status="accent"><Alert.Indicator /><Alert.Content>
    <Alert.Description>{t('requester.waitingCs')}</Alert.Description></Alert.Content></Alert></div>
  if (request.requestStatus === 'CANCELLED') return <div className="mb-5"><Alert status="default"><Alert.Indicator /><Alert.Content>
    <Alert.Description>{t('requester.cancelledNote')}</Alert.Description></Alert.Content></Alert></div>
  if (request.requestStatus === 'REJECTED_BY_CS') return <div className="mb-5"><Alert status="danger"><Alert.Indicator /><Alert.Content>
    <Alert.Title>{t('requester.rejectedBy', { by: request.csReview?.reviewedBy ?? '-', at: formatDateTime(request.csReview?.reviewedAt) })}</Alert.Title>
    <Alert.Description>{request.csReview?.reason ?? '-'}</Alert.Description></Alert.Content></Alert></div>
  return null
}

/**
 * Progress card: submitted → CS review → QC result → production → closed, from the fields of the request (display only; the
 * statuses are the server's). Accepted (flow of the group, 10/11): QC sets the final result (free / chargeable / rejected) and the
 * eyes to rework; the Lab Leader then approves production; closed after delivery or when the dealer declines the price.
 */
function WarrantyProgress({ request }: { request: WarrantyRequestDetail }) {
  const { t } = useTranslation('warranty')
  const accepted = request.requestStatus === 'ACCEPTED'
  const csDone = accepted || request.requestStatus === 'REJECTED_BY_CS'
  const result = request.qcResult
  const closed = !!request.closure
  const steps: TimelineStep[] = [
    { key: 'submitted', label: t('requester.steps.submitted'), meta: <>{request.submittedBy} · <DateTime value={request.submittedAt} /></>, state: 'done' },
    { key: 'cs', label: t('requester.steps.cs'), meta: request.csReview ? <>{request.csReview.reviewedBy ?? '-'} · <DateTime value={request.csReview.reviewedAt} /></> : undefined,
      state: request.requestStatus === 'REJECTED_BY_CS' ? 'danger' : csDone ? 'done' : request.requestStatus === 'SUBMITTED' ? 'current' : 'todo' },
    { key: 'qc', label: t('requester.steps.qc'), meta: result ? <>{t(`result.${result}`)} · <DateTime value={request.qcVerifiedAt} /></> : undefined,
      state: result === 'REJECTED' ? 'danger' : result ? 'done' : accepted ? 'current' : 'todo' },
    { key: 'processing', label: t('requester.steps.processing'), meta: accepted && result && result !== 'REJECTED' ? <ProcessingStatusBadge status={request.processingStatus} /> : undefined,
      state: closed ? 'done' : accepted && result && result !== 'REJECTED' ? 'current' : 'todo' },
    { key: 'closed', label: t('requester.steps.closed'), meta: request.closure ? t(`closureShort.${request.closure.outcome}`) : undefined, state: closed ? 'done' : 'todo' },
  ]
  return <DetailAside title={t('requester.progress')}>
    <DetailTimeline steps={steps} label={t('requester.progress')} />
    {accepted && <SummaryRows divided rows={[
      { label: t('requester.ticket'), value: request.ticketCode },
      { label: t('requester.qcResult'), value: request.faultAttribution ? t(`requester.fault.${request.faultAttribution}`) : t('requester.qcPending') },
      { label: t('requester.decision'), value: result ? t(`result.${result}`) : t('requester.decisionPending') },
      !!result && result !== 'REJECTED' && { label: t('requester.reworkEyes'), value: (request.eyesToRework ?? []).map(eye => t(`requester.eye.${eye}`)).join(' + ') || '-' },
    ]} />}
    {result === 'CHARGEABLE' && <p className="rx-summary__note">{t('requester.chargeableNote')}</p>}
  </DetailAside>
}
