import { Button, FieldError, Input, Label, Tabs, TextArea, TextField } from '@heroui/react'
import { useCallback, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { StatusBadge } from '@/components/common/StatusBadge'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { usePagination } from '@/hooks/usePagination'
import { WARRANTY_PROCESSING, type WarrantyDecisionRequest, type WarrantyProcessingStatus, type WarrantyRequestResponse } from '@/types/warranty'
import { formatDateTime } from '@/utils/format'
import { BlankSelect } from '@/domains/production/components/BlankSelect'
import { RouteEditor } from '@/domains/production/components/RouteEditor'
import { suggestRoute } from '@/domains/production/constants/productionRoute'
import { useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { WarrantyRequestSummary } from '@/domains/warranty/components/WarrantyRequestSummary'
import { WARRANTY_DECIDER, WARRANTY_REASON_MAX_LENGTH, WARRANTY_REJECT_MIN_LENGTH, releaseBlock } from '@/domains/warranty/constants/warrantyPolicy'
import { useDecideWarranty, useReleaseWarranty, useWarrantyRequests } from '@/domains/warranty/hooks/useWarrantyRequests'

type WarrantyTab = 'decide' | 'release' | 'released'
// PENDING: chờ DN chốt – xem warrantyPolicy.ts (WARRANTY_DECIDER)
const TABS: WarrantyTab[] = WARRANTY_DECIDER === 'LAB_LEAD' ? ['decide', 'release', 'released'] : ['release', 'released']
const RELEASABLE: WarrantyProcessingStatus[] = [WARRANTY_PROCESSING.APPROVED_FREE, WARRANTY_PROCESSING.CHARGEABLE]

/**
 * UC-LL-12: approved warranty requests waiting for production, and those already released. Release for Production
 * picks blank, LensWare JOB and route; the server puts it on the original order + JOB within 1 month of the JOB,
 * otherwise on a new "<code>-BH" order (file 00 §5). When the Lab Leader is the decider, a decision tab is added.
 */
export function WarrantyReleasePage() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const [tab, setTab] = useState<WarrantyTab>(TABS[0])
  const { page, size, setPage, reset } = usePagination()
  const [selected, setSelected] = useState<WarrantyRequestResponse | null>(null)
  const [notice, setNotice] = useState<{ message: string; key: number } | null>(null)
  const query = useWarrantyRequests(tab === 'decide'
    ? { processingStatuses: [WARRANTY_PROCESSING.AWAITING_LAB_DECISION], page, size }
    : { processingStatuses: RELEASABLE, released: tab === 'released', page, size })

  const columns: DataTableColumn<WarrantyRequestResponse>[] = [
    { key: 'code', header: t('columns.request'), cell: row => <div className="grid"><span className="font-medium">{row.requestCode}</span><span className="text-xs text-muted-foreground">{row.orderCode}</span></div> },
    { key: 'job', header: t('columns.originalJob'), cell: row => <span className="tabular-nums">{row.originalJobNumber}</span> },
    { key: 'eye', header: t('columns.eye'), cell: row => t(`eyes.${row.eye}`) },
    {
      key: 'type', header: t('columns.processing'), cell: row => <div className="flex flex-wrap gap-1">
        <StatusBadge tone={row.processingStatus === 'APPROVED_FREE' ? 'success' : 'info'}>{t(`processing.${row.processingStatus}`)}</StatusBadge>
        {row.repeatClaim && <StatusBadge tone="danger">{t('columns.repeat')}</StatusBadge>}
      </div>,
    },
    { key: 'where', header: t('columns.where'), cell: row => t(row.withinOneMonth ? 'columns.sameOrder' : 'columns.newOrder') },
    { key: 'state', header: t('columns.state'), cell: row => row.release ? formatDateTime(row.release.releasedAt) : (releaseBlock(row) ? t(releaseBlock(row) as string) : t('columns.ready')) },
    { key: 'open', header: '', cell: row => <Button size="sm" variant={tab === 'released' ? 'outline' : 'primary'} onPress={() => setSelected(row)}>{t(tab === 'decide' ? 'actions.decide' : tab === 'release' ? 'actions.release' : 'actions.view')}</Button> },
  ]
  const done = (message: string) => { setSelected(null); setNotice(current => ({ message, key: (current?.key ?? 0) + 1 })) }

  return <>
    <PageHeader title={t('title')} description={t(WARRANTY_DECIDER === 'LAB_LEAD' ? 'descriptionDecider' : 'description')} />
    {notice && <FeedbackNotice status="success" message={notice.message} eventKey={notice.key} />}
    <Tabs selectedKey={tab} onSelectionChange={key => { setTab(key as WarrantyTab); reset() }}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('title')}>{TABS.map(id => <Tabs.Tab key={id} id={id}>{t(`tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}</Tabs.List>
      </Tabs.ListContainer>
    </Tabs>
    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={row => row.id} isLoading={query.isLoading || query.isFetching} emptyText={t(`empty.${tab}`)} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}

    <AppModal size="lg" open={!!selected} onClose={() => setSelected(null)} title={selected ? t('dialogTitle', { code: selected.requestCode }) : ''}>
      {selected && <div className="grid max-h-[70svh] gap-6 overflow-y-auto pr-1">
        <WarrantyRequestSummary request={selected} />
        {tab === 'release' && <ReleaseForm request={selected} onCancel={() => setSelected(null)} onDone={done} />}
        {tab === 'decide' && <DecisionForm request={selected} onCancel={() => setSelected(null)} onDone={done} />}
      </div>}
    </AppModal>
  </>
}

function ReleaseForm({ request, onCancel, onDone }: { request: WarrantyRequestResponse; onCancel: () => void; onDone: (message: string) => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const stages = useProductionStages().data ?? []
  const release = useReleaseWarranty()
  const block = releaseBlock(request)
  const [blankId, setBlankId] = useState<number | null>(null)
  // Within 1 month the original JOB is reused, so its number is the default (file 00 §5).
  const [jobNumber, setJobNumber] = useState(request.withinOneMonth ? request.originalJobNumber : '')
  const [route, setRoute] = useState<number[] | null>(null)
  const [submitted, setSubmitted] = useState(false)
  const stageIds = route ?? suggestRoute(stages, request.skipArCoat)
  const onBlank = useCallback((value: number | null) => setBlankId(value), [])
  const errors = { blank: blankId === null, job: !jobNumber.trim(), route: !stageIds.length }

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (block || blankId === null || errors.job || errors.route) return
    release.mutate({ requestId: request.id, blankId, jobNumber: jobNumber.trim(), stageIds }, {
      onSuccess: updated => onDone(t('release.success', { order: updated.release?.orderCode ?? '', job: updated.release?.jobNumber ?? '' })),
    })
  }

  if (block) return <p className="rounded-md border border-warning/40 p-3 text-sm">{t(block)}</p>
  return <form onSubmit={submit} noValidate className="grid gap-5 border-t border-border pt-5">
    {release.error && <FeedbackNotice status="danger" message={errorMessage(release.error)} eventKey={release.failureCount} />}
    <p className="text-sm text-muted-foreground">{t(request.withinOneMonth ? 'release.sameOrderHint' : 'release.newOrderHint', { code: request.orderCode })}</p>
    <BlankSelect id="warranty-blank" lensId={request.lensId} value={blankId} onChange={onBlank} disabled={release.isPending}
      error={submitted && errors.blank ? 'validation.blankRequired' : undefined} />
    <TextField className="w-full gap-2" isInvalid={submitted && errors.job} isDisabled={release.isPending} validationBehavior="aria" value={jobNumber} onChange={setJobNumber}>
      <Label className="text-sm font-medium">{t('release.jobNumber')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
      <Input maxLength={30} autoComplete="off" className="tabular-nums" />
      {submitted && errors.job && <FieldError>{t('release.jobRequired')}</FieldError>}
    </TextField>
    <RouteEditor id="warranty-route" stages={stages} coatingName={request.coatingName} skipArCoat={request.skipArCoat} value={stageIds} onChange={setRoute}
      disabled={release.isPending} error={submitted && errors.route ? t('release.routeRequired') : undefined} />
    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onCancel} isDisabled={release.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="primary" isPending={release.isPending}>{t('actions.release')}</Button>
    </div>
  </form>
}

const DECISIONS: WarrantyDecisionRequest['processingStatus'][] = [WARRANTY_PROCESSING.APPROVED_FREE, WARRANTY_PROCESSING.CHARGEABLE, WARRANTY_PROCESSING.REJECTED]

/** Only rendered when WARRANTY_DECIDER is 'LAB_LEAD'. */
function DecisionForm({ request, onCancel, onDone }: { request: WarrantyRequestResponse; onCancel: () => void; onDone: (message: string) => void }) {
  const { t } = useTranslation('warranty')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const decide = useDecideWarranty()
  const [decision, setDecision] = useState<WarrantyDecisionRequest['processingStatus'] | null>(null)
  const [reason, setReason] = useState('')
  const [submitted, setSubmitted] = useState(false)
  const text = reason.trim()
  // Free approval of a repeat claim waits for the old lens (file 00 §5, §13).
  const freeBlocked = request.repeatClaim && request.oldLensStatus !== 'RECEIVED_AT_LAB'
  const reasonError = decision === WARRANTY_PROCESSING.REJECTED && text.length < WARRANTY_REJECT_MIN_LENGTH
  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (!decision || reasonError) return
    decide.mutate({ requestId: request.id, processingStatus: decision, reason: text || null }, { onSuccess: () => onDone(t('decision.success', { code: request.requestCode })) })
  }
  return <form onSubmit={submit} noValidate className="grid gap-5 border-t border-border pt-5">
    {decide.error && <FeedbackNotice status="danger" message={errorMessage(decide.error)} eventKey={decide.failureCount} />}
    <fieldset className="grid gap-2">
      <legend className="mb-2 text-sm font-medium">{t('decision.label')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></legend>
      {DECISIONS.map(code => {
        const disabled = code === WARRANTY_PROCESSING.APPROVED_FREE && freeBlocked
        return <label key={code} className={`flex items-center gap-2 text-sm ${disabled ? 'opacity-60' : 'cursor-pointer'}`}>
          <input type="radio" name="warranty-decision" checked={decision === code} disabled={disabled || decide.isPending} onChange={() => setDecision(code)} />
          {t(`processing.${code}`)}{disabled ? ` – ${t('release.blocked.oldLensMissing')}` : ''}
        </label>
      })}
      {submitted && !decision && <p role="alert" className="text-sm text-destructive">{t('decision.required')}</p>}
    </fieldset>
    <TextField className="w-full gap-2" isInvalid={submitted && reasonError} isDisabled={decide.isPending} validationBehavior="aria" value={reason} onChange={setReason}>
      <Label className="text-sm font-medium">{t('decision.reason')}{decision === WARRANTY_PROCESSING.REJECTED && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}</Label>
      <TextArea rows={3} maxLength={WARRANTY_REASON_MAX_LENGTH} />
      {submitted && reasonError && <FieldError>{t('decision.reasonTooShort', { min: WARRANTY_REJECT_MIN_LENGTH, length: text.length })}</FieldError>}
    </TextField>
    <div className="flex justify-end gap-3">
      <Button variant="outline" onPress={onCancel} isDisabled={decide.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant={decision === WARRANTY_PROCESSING.REJECTED ? 'danger' : 'primary'} isPending={decide.isPending}>{t('decision.confirm')}</Button>
    </div>
  </form>
}
