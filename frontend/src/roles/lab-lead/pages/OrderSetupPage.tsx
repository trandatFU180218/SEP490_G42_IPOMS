import { Alert, Button, Skeleton } from '@heroui/react'
import { ArrowLeft, Ban, CalendarClock, CirclePause, Rocket, Save } from 'lucide-react'
import { useCallback, useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useParams } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { LAB_ORDER_STATUS, type ProductionSetupItemDraft, type ProductionSetupResponse, type ProductionStageResponse, type SaveProductionSetupRequest } from '@/types/production'
import { formatDate, formatDateTime } from '@/utils/format'
import { CancelOrderButton } from '@/domains/production/components/CancelOrderButton'
import { CannotProduceDialog } from '@/domains/production/components/CannotProduceDialog'
import { ChangeRequestBanner } from '@/domains/production/components/ChangeRequestBanner'
import { ChangedFieldHighlight } from '@/domains/production/components/ChangedFieldHighlight'
import { ExpectedDateBadge } from '@/domains/production/components/ExpectedDateBadge'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'
import { SetupItemCard } from '../components/SetupItemCard'
import { WaitingBlankDialog } from '@/domains/production/components/WaitingBlankDialog'
import { isFieldChanged, isSetupLocked, suggestDia } from '@/domains/production/constants/labLeaderPolicy'
import { orderStageIds, suggestRoute } from '@/domains/production/constants/productionRoute'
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
    <PageHeader title={t('setup.title')} actions={<BackToQueue />} />
    <Alert status="danger" role="alert"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{error ? errorMessage(error) : t('setup.notFound')}</Alert.Description>
      <Button className="mt-3" size="sm" variant="outline" isPending={setup.isFetching || stages.isFetching}
        onPress={() => { void setup.refetch(); void stages.refetch() }}>{t('retry')}</Button>
    </Alert.Content></Alert>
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

function initialDrafts(setup: ProductionSetupResponse, stages: readonly ProductionStageResponse[]): ProductionSetupItemDraft[] {
  return setup.items.map(item => {
    const saved = setup.draft?.items.find(draft => draft.itemId === item.itemId)
    if (saved) return { ...saved, stageIds: orderStageIds(stages, saved.stageIds) }
    return {
      itemId: item.itemId, jobNumber: '', blankId: null, base: item.requestedBase, baseChangeReason: '',
      // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B5: suggested diameter)
      dia: suggestDia(item)?.value ?? null, diaSpecial: false, diaReason: '',
      stageIds: suggestRoute(stages, item.coatingName),
    }
  })
}

function toRequest(drafts: readonly ProductionSetupItemDraft[], stages: readonly ProductionStageResponse[]): SaveProductionSetupRequest {
  return {
    items: drafts.map(draft => ({
      ...draft,
      jobNumber: draft.jobNumber.trim(),
      baseChangeReason: draft.baseChangeReason.trim(),
      diaReason: draft.diaSpecial ? draft.diaReason.trim() : '',
      stageIds: orderStageIds(stages, draft.stageIds),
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
  const [drafts, setDrafts] = useState(() => initialDrafts(setup, stages))
  const [serverErrors, setServerErrors] = useState<Record<number, Partial<Record<SetupField, string>>>>({})
  const [notice, setNotice] = useState<Notice | null>(null)
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [waitingOpen, setWaitingOpen] = useState(false)
  const [cannotOpen, setCannotOpen] = useState(false)

  const reviewable = REVIEW_STATUSES.includes(setup.status) && !setup.cannotProduce
  // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B4: a pending change request locks the setup)
  const changeLocked = isSetupLocked(setup.changeRequest)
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
    if (error instanceof ApiError && error.fieldErrors.length) setServerErrors(mapServerFieldErrors(error.fieldErrors, drafts))
    setNotice({ status: 'danger', message: errorMessage(error), key: Date.now() })
  }
  const saveDraft = () => save.mutate(toRequest(drafts, stages), {
    onSuccess: () => setNotice({ status: 'success', message: t('setup.draftSaved'), key: Date.now() }),
    onError: fail,
  })
  const confirmRelease = () => release.mutate(toRequest(drafts, stages), {
    onSuccess: () => {
      setConfirmOpen(false)
      navigate(ROUTES.PRODUCTION, { state: { feedback: t('setup.released', { code: setup.orderCode }) } })
    },
    onError: error => { setConfirmOpen(false); fail(error) },
  })
  const leaveWith = (message: string) => navigate(ROUTES.PRODUCTION, { state: { feedback: message } })
  const orderChanged = (field: string) => isFieldChanged(setup.changeRequest, null, field)
  const waitingTarget = { id: setup.orderId, orderCode: setup.orderCode, status: setup.status, expectedBlankDate: setup.expectedBlankDate, waitingBlankNote: setup.waitingBlankNote }

  return <>
    <PageHeader title={t('setup.titleWithCode', { code: setup.orderCode })} description={t('setup.description')} actions={<BackToQueue />} />

    <ChangeRequestBanner changeRequest={setup.changeRequest} />
    {!REVIEW_STATUSES.includes(setup.status) && <Alert status="default" className="mb-6"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('setup.notReviewable', { status: t(`status.${setup.status}`) })}</Alert.Description>
    </Alert.Content></Alert>}
    {setup.cannotProduce && <Alert status="danger" className="mb-6"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('cannotProduce.label')}</Alert.Title>
      <Alert.Description>{t('cannotProduce.reported', { by: setup.cannotProduce.reportedBy, at: formatDateTime(setup.cannotProduce.reportedAt), reason: setup.cannotProduce.reason })}</Alert.Description>
    </Alert.Content></Alert>}
    {notice && <FeedbackNotice className="mb-5" status={notice.status} message={notice.message} eventKey={notice.key} />}

    <section className="mb-6 rounded-lg border border-border bg-card p-5 sm:p-6" aria-labelledby="order-info-title">
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <h2 id="order-info-title" className="font-heading text-lg font-semibold">{t('setup.orderInfo')}</h2>
        <div className="flex flex-wrap items-center gap-2">
          <LabOrderStatusChip status={setup.status} />
          {setup.status === LAB_ORDER_STATUS.WAITING_BLANK && <ExpectedDateBadge date={setup.expectedBlankDate} />}
        </div>
      </div>
      <dl className="grid gap-x-8 gap-y-4 text-sm sm:grid-cols-2 lg:grid-cols-4">
        <div><dt className="text-muted-foreground">{t('columns.dealer')}</dt><dd className="mt-1">{setup.branchName ? `${setup.dealerName} · ${setup.branchName}` : setup.dealerName}</dd></div>
        <div><dt className="text-muted-foreground">{t('columns.customer')}</dt><dd className="mt-1"><ChangedFieldHighlight active={orderChanged('customerName')}>{setup.customerName}</ChangedFieldHighlight></dd></div>
        <div><dt className="text-muted-foreground">{t('columns.dueDate')}</dt><dd className="mt-1 tabular-nums"><ChangedFieldHighlight active={orderChanged('dueDate')}>{formatDate(setup.dueDate)}</ChangedFieldHighlight></dd></div>
        <div><dt className="text-muted-foreground">{t('setup.draftInfo')}</dt><dd className="mt-1">{setup.draft ? t('setup.draftSavedBy', { by: setup.draft.savedBy, at: formatDateTime(setup.draft.savedAt) }) : t('setup.noDraft')}</dd></div>
        <div className="sm:col-span-2 lg:col-span-4"><dt className="text-muted-foreground">{t('setup.note')}</dt><dd className="mt-1 whitespace-pre-line break-words"><ChangedFieldHighlight active={orderChanged('note')}>{setup.note || '—'}</ChangedFieldHighlight></dd></div>
      </dl>
      {reviewable && <div className="mt-5 flex flex-wrap gap-2 border-t border-border pt-5">
        <Button size="sm" variant="outline" isDisabled={busy} onPress={() => setWaitingOpen(true)}>
          {setup.status === LAB_ORDER_STATUS.WAITING_BLANK ? <CalendarClock size={14} aria-hidden="true" /> : <CirclePause size={14} aria-hidden="true" />}
          {t(setup.status === LAB_ORDER_STATUS.WAITING_BLANK ? 'actions.updateExpectedDate' : 'actions.waitingBlank')}
        </Button>
        <Button size="sm" variant="outline" isDisabled={busy} onPress={() => setCannotOpen(true)}><Ban size={14} aria-hidden="true" />{t('actions.cannotProduce')}</Button>
        <CancelOrderButton order={{ id: setup.orderId, orderCode: setup.orderCode, status: setup.status }} onSuccess={leaveWith} />
      </div>}
    </section>

    <div className="grid gap-6">
      {setup.items.map((item, index) => <SetupItemCard key={item.itemId} index={index} item={item} draft={drafts[index]} onChange={updateItem}
        errors={errors[item.itemId]} serverErrors={serverErrors[item.itemId]} stages={stages} diaMax={diaMax} locked={locked}
        changeRequest={setup.changeRequest} onRecordWaitingBlank={() => setWaitingOpen(true)} onCannotProduce={() => setCannotOpen(true)} />)}
    </div>

    {reviewable && <div className="sticky bottom-0 z-10 mt-6 flex flex-wrap items-center justify-between gap-4 rounded-lg border border-border bg-card p-4 shadow-sm">
      <div className="min-w-0 text-sm" aria-live="polite">
        {changeLocked ? <p className="text-warning-text">{t('changeRequest.lockedHint')}</p>
          : incomplete.length ? <><p className="font-medium">{t('setup.releaseBlocked')}</p>
            <ul className="mt-1 list-disc pl-5 text-muted-foreground">
              {incomplete.map(entry => <li key={entry.number}>{t('setup.itemTitle', { number: entry.number })}: {entry.fields.map(field => t(`setup.fieldNames.${field}`)).join(', ')}</li>)}
            </ul></>
            : <p className="text-success-text">{t('setup.readyToRelease')}</p>}
      </div>
      <div className="flex gap-3">
        <Button variant="outline" isDisabled={locked || release.isPending} isPending={save.isPending} onPress={saveDraft}><Save size={16} aria-hidden="true" />{t('setup.saveDraft')}</Button>
        <Button variant="primary" isDisabled={!canRelease} onPress={() => setConfirmOpen(true)}><Rocket size={16} aria-hidden="true" />{t('setup.release')}</Button>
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
