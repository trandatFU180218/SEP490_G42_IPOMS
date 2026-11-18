import { Alert, Button, Skeleton } from '@heroui/react'
import { ArrowLeft } from 'lucide-react'
import { useCallback, useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams } from 'react-router'
import { OrderFlags } from '@/components/common/OrderCodeLabel'
import { AppModal } from '@/components/common/AppModal'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { LAB_ORDER_STATUS, type ProductionSetupItemDraft, type ProductionSetupResponse, type ProductionStageResponse, type SaveProductionSetupRequest } from '@/types/production'
import { formatDate, formatDateTime } from '@/utils/format'
import { CancelOrderButton } from '@/domains/production/components/CancelOrderButton'
import { CannotProduceDialog } from '@/domains/production/components/CannotProduceDialog'
import { RecallBanner } from '@/domains/production/components/RecallBanner'
import { ExpectedDateBadge } from '@/domains/production/components/ExpectedDateBadge'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'
import { SetupItemCard } from '../components/SetupItemCard'
import { WaitingBlankDialog } from '@/domains/production/components/WaitingBlankDialog'
import { isSetupLocked, suggestDia, SHOW_CUSTOMER_NAME } from '@/domains/production/constants/labLeaderPolicy'
import { orderStageIds, suggestOrderStages } from '@/domains/production/constants/orderStages'
import { OrderStageEditor } from '@/domains/production/components/OrderStageEditor'
import { OrderPhotoGallery } from '@/domains/production/components/OrderPhotoGallery'
import { useReleaseSetup, useSaveSetup } from '@/domains/production/hooks/useLabOrderActions'
import { useDiaMax, useOrderSetup, useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { findDuplicateJobs, mapServerFieldErrors, validateItem, type SetupField } from '@/domains/production/utils/setupValidation'

const REVIEW_STATUSES: readonly string[] = [LAB_ORDER_STATUS.RECEIVED, LAB_ORDER_STATUS.WAITING_BLANK]

/** UC-LL-01 Order Setup (A2). */
export function OrderSetupPage() {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const orderId = Number(useParams().orderId)
  const setup = useOrderSetup(orderId)
  const stages = useProductionStages()

  if (!Number.isInteger(orderId) || orderId <= 0) return <EmptyState title={t('setup.notFound')} action={<BackToQueue />} />
  if (setup.isLoading || stages.isLoading) return <SetupSkeleton />
  const error = setup.error ?? stages.error
  if (error || !setup.data || !stages.data) return <>
    <PageHeader title={t('setup.title')} back={{ to: ROUTES.PRODUCTION, label: t('setup.back') }} />
    <FeedbackNotice status="danger" message={error ? errorMessage(error) : t('setup.notFound')} eventKey={Math.max(setup.errorUpdatedAt, stages.errorUpdatedAt)} />
  </>
  return <SetupForm key={setup.data.orderId} setup={setup.data} stages={stages.data} />
}

function BackToQueue() {
  const { t } = useTranslation('production')
  return <Link to={ROUTES.PRODUCTION} className="inline-flex min-h-10 items-center gap-2 rounded-sm px-2 text-sm font-medium text-link hover:underline">
    <ArrowLeft size={16} aria-hidden="true" />{t('setup.back')}
  </Link>
}

function SetupSkeleton() {
  const { t } = useTranslation()
  return <div aria-busy="true" className="grid gap-6"><span role="status" className="sr-only">{t('loading')}</span>
    <Skeleton className="h-10 w-72 rounded-sm" /><Skeleton className="h-28 w-full rounded-lg" /><Skeleton className="h-96 w-full rounded-lg" />
  </div>
}

function initialStages(setup: ProductionSetupResponse, stages: readonly ProductionStageResponse[]): number[] {
  return setup.draft ? orderStageIds(stages, setup.draft.stageIds) : suggestOrderStages(stages, setup.items)
}

function initialDrafts(setup: ProductionSetupResponse): ProductionSetupItemDraft[] {
  return setup.items.map(item => {
    const saved = setup.draft?.items.find(draft => draft.itemId === item.itemId)
    if (saved) return saved
    return {
      itemId: item.itemId, jobNumber: '', blankId: null, base: item.requestedBase, baseChangeReason: '',
      // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B5: suggested diameter)
      dia: suggestDia(item)?.value ?? null, diaSpecial: false, diaReason: '',
    }
  })
}

function toRequest(stageIds: readonly number[], drafts: readonly ProductionSetupItemDraft[], stages: readonly ProductionStageResponse[]): SaveProductionSetupRequest {
  return {
    stageIds: orderStageIds(stages, stageIds),
    items: drafts.map(draft => ({
      ...draft,
      jobNumber: draft.jobNumber.trim(),
      baseChangeReason: draft.baseChangeReason.trim(),
      diaReason: draft.diaSpecial ? draft.diaReason.trim() : '',
    })),
  }
}

type Notice = { status: 'success' | 'danger'; message: string; key: number }

function SetupForm({ setup, stages }: { setup: ProductionSetupResponse; stages: ProductionStageResponse[] }) {
  const { t } = useTranslation('production')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const diaMax = useDiaMax()
  const save = useSaveSetup(setup.orderId)
  const release = useReleaseSetup(setup.orderId)
  const [drafts, setDrafts] = useState(() => initialDrafts(setup))
  const [stageIds, setStageIds] = useState(() => initialStages(setup, stages))
  const [stageServerError, setStageServerError] = useState<string | null>(null)
  const [serverErrors, setServerErrors] = useState<Record<number, Partial<Record<SetupField, string>>>>({})
  const [notice, setNotice] = useState<Notice | null>(null)
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [waitingOpen, setWaitingOpen] = useState(false)
  const [cannotOpen, setCannotOpen] = useState(false)

  const reviewable = REVIEW_STATUSES.includes(setup.status) && !setup.cannotProduce
  // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B4: a pending change request locks the setup)
  const changeLocked = isSetupLocked(setup.recall)
  const locked = !reviewable || changeLocked
  const busy = save.isPending || release.isPending

  const updateItem = useCallback((itemId: number, patch: Partial<ProductionSetupItemDraft>) => {
    setDrafts(current => current.map(draft => draft.itemId === itemId ? { ...draft, ...patch } : draft))
    setServerErrors(current => {
      if (!current[itemId]) return current
      const next = { ...current[itemId] }
      for (const field of Object.keys(patch)) delete next[field as SetupField]
      return { ...current, [itemId]: next }
    })
  }, [])

  const errors = useMemo(() => {
    const duplicates = findDuplicateJobs(drafts)
    return Object.fromEntries(setup.items.map((item, index) => [item.itemId, validateItem(item, drafts[index], duplicates, diaMax)]))
  }, [drafts, setup.items, diaMax])
  const incomplete = setup.items
    .map((item, index) => ({ number: index + 1, fields: Object.keys(errors[item.itemId]) as SetupField[] }))
    .filter(entry => entry.fields.length > 0)
  const canRelease = !locked && !busy && incomplete.length === 0

  const fail = (error: Error) => {
    if (error instanceof ApiError && error.fieldErrors.length) {
      setServerErrors(mapServerFieldErrors(error.fieldErrors, drafts))
      setStageServerError(error.fieldErrors.find(item => item.field === 'stageIds') ? 'validation.stagesInvalid' : null)
    }
    setNotice({ status: 'danger', message: errorMessage(error), key: Date.now() })
  }
  const saveDraft = () => save.mutate(toRequest(stageIds, drafts, stages), {
    onSuccess: () => setNotice({ status: 'success', message: t('setup.draftSaved'), key: Date.now() }),
    onError: fail,
  })
  const confirmRelease = () => release.mutate(toRequest(stageIds, drafts, stages), {
    onSuccess: () => {
      setConfirmOpen(false)
      navigate(ROUTES.PRODUCTION, { replace: true, state: { feedback: t('setup.released', { code: setup.orderCode }) } })
    },
    onError: error => { setConfirmOpen(false); fail(error) },
  })
  const leaveWith = (message: string) => navigate(ROUTES.PRODUCTION, { replace: true, state: { feedback: message } })
  const waitingTarget = { id: setup.orderId, orderCode: setup.orderCode, status: setup.status, expectedBlankDate: setup.expectedBlankDate, waitingBlankNote: setup.waitingBlankNote }

  return <>
    <PageHeader title={t('setup.titleWithCode', { code: setup.orderCode })} description={t('setup.description')}
      back={{ to: ROUTES.PRODUCTION, label: t('setup.back') }}
      meta={<><LabOrderStatusChip status={setup.status} /><OrderFlags code={setup.orderCode} dueDate={setup.dueDate} />{setup.status === LAB_ORDER_STATUS.WAITING_BLANK && <ExpectedDateBadge date={setup.expectedBlankDate} />}</>} />

    <RecallBanner recall={setup.recall} />
    {!REVIEW_STATUSES.includes(setup.status) && <Alert status="default" className="mb-6"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('setup.notReviewable', { status: t(`status.${setup.status}`) })}</Alert.Description>
    </Alert.Content></Alert>}
    {setup.cannotProduce && <FeedbackNotice status="danger" eventKey={setup.cannotProduce.reportedAt} message={t('cannotProduce.reported', { by: setup.cannotProduce.reportedBy, at: formatDateTime(setup.cannotProduce.reportedAt), reason: setup.cannotProduce.reason })} />}
    {notice && <FeedbackNotice status={notice.status} message={notice.message} eventKey={notice.key} />}

    <Section id="order-info" title={t('setup.orderInfo')} className="mb-6" actions={reviewable && <>
      <Button size="sm" variant="outline" isDisabled={busy} onPress={() => setWaitingOpen(true)}>
        
        {t(setup.status === LAB_ORDER_STATUS.WAITING_BLANK ? 'actions.updateExpectedDate' : 'actions.waitingBlank')}
      </Button>
      <Button size="sm" variant="outline" isDisabled={busy} onPress={() => setCannotOpen(true)}>{t('actions.cannotProduce')}</Button>
      <CancelOrderButton order={{ id: setup.orderId, orderCode: setup.orderCode, status: setup.status }} onSuccess={leaveWith} />
    </>}>
      <DescriptionList columns={4}>
        {SHOW_CUSTOMER_NAME && <DescriptionItem label={t('columns.customer')}>{setup.customerName}</DescriptionItem>}
        <DescriptionItem label={t('columns.dueDate')}><span className="tabular-nums">{formatDate(setup.dueDate)}</span></DescriptionItem>
        <DescriptionItem label={t('setup.draftInfo')}>{setup.draft ? t('setup.draftSavedBy', { by: setup.draft.savedBy, at: formatDateTime(setup.draft.savedAt) }) : t('setup.noDraft')}</DescriptionItem>
        <DescriptionItem label={t('setup.contactAddress')} wide><span className="break-words">{setup.contactAddress || t('setup.contactAddressDefault')}</span></DescriptionItem>
        <DescriptionItem label={t('setup.note')} wide><span className="whitespace-pre-line break-words">{setup.note || '-'}</span></DescriptionItem>
        {/* Product photos of the order (V12): what the dealer wants the finished lens to look like. */}
        <DescriptionItem label={t('setup.photos')} wide><OrderPhotoGallery orderId={setup.orderId} photos={setup.photos ?? []} /></DescriptionItem>
      </DescriptionList>
    </Section>

    {/* One set of stages for the whole order (rx_order_stage); editable only before release, i.e. before any JOB starts stage 1. */}
    <Section id="order-stages" title={t('orderStages.title')} className="mb-6">
      <OrderStageEditor id="order-stages-editor" stages={stages} items={setup.items} value={stageIds} disabled={locked}
        onChange={value => { setStageIds(value); setStageServerError(null) }} error={stageServerError ?? undefined} />
    </Section>

    <div className="grid gap-6">
      {setup.items.map((item, index) => <SetupItemCard key={item.itemId} index={index} item={item} draft={drafts[index]} onChange={updateItem}
        errors={errors[item.itemId]} serverErrors={serverErrors[item.itemId]} diaMax={diaMax} locked={locked}
        onRecordWaitingBlank={() => setWaitingOpen(true)} onCannotProduce={() => setCannotOpen(true)} />)}
    </div>

    {reviewable && <div className="sticky-actions">
      <div className="min-w-0 text-sm" aria-live="polite">
        {changeLocked ? <p className="text-warning-text">{t('recall.lockedHint')}</p>
          : incomplete.length ? <><p className="font-medium">{t('setup.releaseBlocked')}</p>
            <ul className="mt-1 list-disc pl-5 text-muted-foreground">
              {incomplete.map(entry => <li key={entry.number}>{t('setup.itemTitle', { number: entry.number })}: {entry.fields.map(field => t(`setup.fieldNames.${field}`)).join(', ')}</li>)}
            </ul></>
            : <p className="text-success-text">{t('setup.readyToRelease')}</p>}
      </div>
      <div className="form-actions">
        <Button variant="outline" isDisabled={locked || release.isPending} isPending={save.isPending} onPress={saveDraft}>{t('setup.saveDraft')}</Button>
        <Button variant="primary" isDisabled={!canRelease} onPress={() => setConfirmOpen(true)}>{t('setup.release')}</Button>
      </div>
    </div>}

    <AppModal open={confirmOpen} onClose={() => !release.isPending && setConfirmOpen(false)} title={t('setup.releaseConfirmTitle')}>
      <p className="text-sm leading-6 text-muted-foreground">{t('setup.releaseConfirm', { count: drafts.length, code: setup.orderCode })}</p>
      <div className="mt-7 flex justify-end gap-3">
        <Button variant="outline" autoFocus isDisabled={release.isPending} onPress={() => setConfirmOpen(false)}>{tc('cancel')}</Button>
        <Button variant="primary" isPending={release.isPending} onPress={confirmRelease}>{t('setup.release')}</Button>
      </div>
    </AppModal>
    <WaitingBlankDialog order={waitingOpen ? waitingTarget : null} onClose={() => setWaitingOpen(false)} onSuccess={leaveWith} />
    <CannotProduceDialog order={cannotOpen ? { id: setup.orderId, orderCode: setup.orderCode } : null} onClose={() => setCannotOpen(false)} onSuccess={leaveWith} />
  </>
}
