import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { TextInput } from '@/components/common/FormFields'
import { CS_REASON_MAX } from '@/constants/orderRules'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { notify } from '@/services/feedbackStore'
import type { RecallRequestResponse, RxOrderResponse } from '@/types/order'
import { formatDate } from '@/utils/format'
import { useCsOrderAction } from '../hooks/useOrders'
import { DateTime } from '@/components/common/DateTime'

export type CsDialog =
  | { kind: 'receive' }
  | { kind: 'return' }
  | { kind: 'reject' }
  | { kind: 'approveRecall'; request: RecallRequestResponse }
  | { kind: 'declineRecall'; request: RecallRequestResponse }

/**
 * One dialog for the CS decisions on an order:
 * - receive (UC-CS-01): confirmation; return (UC-CS-01 5.1): reason required (≤ 255);
 * - reject (UC-CS-12): Cannot produce → the Lab Leader's reason read-only + optional note; Waiting blank → reason required;
 * - recall request (UC-CS-02): approve = confirmation (MSG-CM-18), the order goes back for clarification; decline = reason required.
 * A 409 (order or request changed meanwhile) shows MSG-CS-04 / MSG-CS-05 as a toast, closes and the screen refreshes.
 */
export function CsOrderDialog({ order, dialog, onClose }: { order: RxOrderResponse; dialog: CsDialog; onClose: () => void }) {
  const { t } = useTranslation('orders'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const run = useCsOrderAction(order.id)
  const [reason, setReason] = useState('')
  const [note, setNote] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<string | null>(null)
  const waitingBlank = dialog.kind === 'reject' && order.status === 'WAITING_BLANK'
  const needsReason = dialog.kind === 'return' || dialog.kind === 'declineRecall' || waitingBlank
  const reasonError = needsReason && !reason.trim() ? tc('validation.required', { field: t('cs.reason') }) : null
  const code = order.orderCode ?? String(order.id)
  const danger = dialog.kind === 'reject' || dialog.kind === 'declineRecall' || dialog.kind === 'return'

  const confirm = () => {
    setShowErrors(true)
    if (reasonError) return
    const action = dialog.kind === 'receive' ? { kind: 'receive' as const }
      : dialog.kind === 'return' ? { kind: 'return' as const, reason: reason.trim() }
        // BE 3abe8a3 takes one closeReason (required): the reason typed for a Waiting blank order, otherwise the note or the Lab's report.
        : dialog.kind === 'reject' ? { kind: 'reject' as const, body: { closeReason: waitingBlank ? reason.trim() : note.trim() || order.cannotProduce?.reason || '' } }
          : dialog.kind === 'approveRecall' ? { kind: 'approveRecall' as const, requestId: dialog.request.id }
            : { kind: 'declineRecall' as const, requestId: dialog.request.id, note: reason.trim() }
    run.mutate(action, {
      onSuccess: () => { notify('success', t('cs.saved')); onClose() },
      onError: error => {
        if (error instanceof ApiError && error.status === 409) { notify('danger', errorMessage(error)); onClose(); return }
        setServer(errorMessage(error))
      },
    })
  }

  return <AppModal open form={needsReason || dialog.kind === 'reject'} dirty={!!reason || !!note} busy={run.isPending} onClose={onClose} title={t(`cs.dialogs.${dialog.kind}.title`, { code })}
    footer={<><Button variant="outline" isDisabled={run.isPending} onPress={onClose}>{tc('cancel')}</Button>
      <Button variant={danger ? 'danger' : 'primary'} isPending={run.isPending} onPress={confirm}>{t(`cs.dialogs.${dialog.kind}.action`)}</Button></>}>
    <div className="grid gap-4 text-sm">
      <p>{t(`cs.dialogs.${dialog.kind}.message`, { code })}</p>
      {server && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{server}</Alert.Description></Alert.Content></Alert>}
      {dialog.kind === 'reject' && order.cannotProduce && !waitingBlank && <DescriptionList columns={2}>
        <DescriptionItem label={t('cs.labReason')} wide>{order.cannotProduce.reason}</DescriptionItem>
        <DescriptionItem label={t('cs.reportedBy')}>{order.cannotProduce.reportedBy} · <span className="tabular-nums"><DateTime value={order.cannotProduce.reportedAt} /></span></DescriptionItem>
      </DescriptionList>}
      {waitingBlank && <DescriptionList columns={2}>
        <DescriptionItem label={t('cs.expectedBlankDate')}><span className="tabular-nums">{formatDate(order.expectedBlankDate)}</span></DescriptionItem>
        <DescriptionItem label={t('cs.labNote')}>{order.waitingBlankNote || '-'}</DescriptionItem>
      </DescriptionList>}
      {(dialog.kind === 'approveRecall' || dialog.kind === 'declineRecall') && <p className="text-muted-foreground">{t('cs.recallReason')}: {dialog.request.reason} · {dialog.request.requestedBy}</p>}
      {needsReason && <TextInput label={t('cs.reason')} isRequired multiline value={reason} maxLength={CS_REASON_MAX} onChange={setReason} error={reasonError} forceError={showErrors}
        placeholder={waitingBlank ? t('cs.waitingBlankReasonHint') : undefined} />}
      {dialog.kind === 'reject' && <TextInput label={t('cs.noteToEntrant')} multiline value={note} maxLength={CS_REASON_MAX} onChange={setNote} />}
    </div>
  </AppModal>
}
