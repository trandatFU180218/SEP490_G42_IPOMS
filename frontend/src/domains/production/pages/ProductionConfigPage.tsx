import { Alert, Button, Tabs } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { CheckList, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { RowActions } from '@/components/common/RowActions'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { ProductionRouteResponse, ProductionStageResponse, ProductionStepResponse } from '@/types/production'
import { formatDateTime } from '@/utils/format'
import { useProductionStages } from '../hooks/useOrderSetup'
import { useProductionRoutes, useSaveRoute, useSaveStep, useSetRouteActive, useSetStepActive } from '../hooks/useProductionConfig'

type Tab = 'stages' | 'routes'
type Pending = { kind: 'step'; row: ProductionStepResponse; active: boolean } | { kind: 'route'; row: ProductionRouteResponse; active: boolean }

/**
 * Stages & Routes (UC-SA-15), System Admin and Lab Leader. Stages: the 5 seeded stages (read-only) with their steps,
 * order and standard minutes (1–600). Route templates: ordered stages from 1 to 5 and the coatings that use them
 * (GBR-SA-07, GBR-LL-10). Changes apply to JOBs approved afterwards; QC steps cannot be deactivated.
 */
export function ProductionConfigPage() {
  const { t } = useTranslation('admin'); const errorMessage = useApiErrorMessage()
  const stages = useProductionStages(); const routes = useProductionRoutes()
  const setStep = useSetStepActive(); const setRoute = useSetRouteActive()
  const [tab, setTab] = useState<Tab>('stages')
  const [stepDialog, setStepDialog] = useState<{ stage: ProductionStageResponse; step: ProductionStepResponse | null } | null>(null)
  const [routeDialog, setRouteDialog] = useState<ProductionRouteResponse | 'new' | null>(null)
  const [pending, setPending] = useState<Pending | null>(null)
  const stageList = [...(stages.data ?? [])].sort((a, b) => a.seqNo - b.seqNo)
  const stageName = (id: number) => stageList.find(stage => stage.id === id)
  const coatings = [...new Map((routes.data ?? []).flatMap(route => route.coatings).map(coating => [coating.id, coating])).values()].sort((a, b) => a.id - b.id)
  const error = stages.error ?? routes.error

  const stepColumns = (stage: ProductionStageResponse): DataTableColumn<ProductionStepResponse>[] => [
    { key: 'seq', header: t('stages.order'), className: 'text-right', cell: row => <span className="tabular-nums">{row.seq}</span> },
    { key: 'name', header: t('stages.stepName'), cell: row => <div className="flex items-center gap-2"><span className="font-semibold text-foreground">{row.name}</span>
      {row.isQcStep && <StatusBadge tone="info">{t('stages.qcStep')}</StatusBadge>}</div> },
    { key: 'minutes', header: t('stages.stdMinutes'), className: 'text-right', cell: row => <span className="tabular-nums">{row.stdMinutes ?? '-'}</span> },
    { key: 'status', header: t('columns.status'), cell: row => <StatusBadge tone={row.isActive ? 'success' : 'neutral'}>{t(`activeStatus.${row.isActive ? 'ACTIVE' : 'INACTIVE'}`)}</StatusBadge> },
    { key: 'actions', header: t('columns.actions'), cell: row => <RowActions menuLabel={t('stages.moreActions', { name: row.name })} menu={row.isQcStep ? [] : [row.isActive
      ? { id: 'off', label: t('deactivate'), danger: true, onAction: () => setPending({ kind: 'step', row, active: false }) }
      : { id: 'on', label: t('activate'), onAction: () => setPending({ kind: 'step', row, active: true }) }]}>
      <Button size="sm" variant="outline" onPress={() => setStepDialog({ stage, step: row })}>{t('edit')}</Button></RowActions> },
  ]
  const routeColumns: DataTableColumn<ProductionRouteResponse>[] = [
    { key: 'code', header: t('stages.routeCode'), cell: row => <div className="grid"><span className="font-semibold text-foreground">{row.code}</span><small>{row.name}</small></div> },
    { key: 'stages', header: t('stages.routeStages'), wrap: true, cell: row => row.stageIds.map(id => stageName(id)?.seqNo ?? '?').join(' → ') },
    { key: 'coatings', header: t('stages.coatings'), wrap: true, cell: row => row.coatings.map(coating => coating.name).join(', ') || '-' },
    { key: 'status', header: t('columns.status'), cell: row => <StatusBadge tone={row.isActive ? 'success' : 'neutral'}>{t(`activeStatus.${row.isActive ? 'ACTIVE' : 'INACTIVE'}`)}</StatusBadge> },
    { key: 'updated', header: t('settings.lastChanged'), cell: row => row.updatedAt ? <div className="grid"><span>{row.updatedBy}</span><small className="tabular-nums">{formatDateTime(row.updatedAt)}</small></div> : '-' },
    { key: 'actions', header: t('columns.actions'), cell: row => <RowActions menuLabel={t('stages.moreActions', { name: row.code })} menu={[row.isActive
      ? { id: 'off', label: t('deactivate'), danger: true, onAction: () => setPending({ kind: 'route', row, active: false }) }
      : { id: 'on', label: t('activate'), onAction: () => setPending({ kind: 'route', row, active: true }) }]}>
      <Button size="sm" variant="outline" onPress={() => setRouteDialog(row)}>{t('edit')}</Button></RowActions> },
  ]
  const confirm = () => {
    if (!pending) return
    const done = { onSuccess: () => { notify('success', t('saved')); setPending(null) }, onError: (failure: Error) => { notify('danger', errorMessage(failure)); setPending(null) } }
    if (pending.kind === 'step') setStep.mutate({ id: pending.row.id, active: pending.active, version: pending.row.version }, done)
    else setRoute.mutate({ id: pending.row.id, active: pending.active, version: pending.row.version }, done)
  }

  return <>
    <PageHeader title={t('stages.title')} description={t('stages.description')}
      actions={tab === 'routes' ? <Button variant="primary" onPress={() => setRouteDialog('new')}><Plus size={15} aria-hidden="true" />{t('stages.addRoute')}</Button> : undefined} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={stages.errorUpdatedAt} />}
    <Tabs selectedKey={tab} onSelectionChange={key => setTab(key as Tab)}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('stages.title')}>
          <Tabs.Tab id="stages">{t('stages.stagesTab')}<Tabs.Indicator /></Tabs.Tab>
          <Tabs.Tab id="routes">{t('stages.routesTab')}<Tabs.Indicator /></Tabs.Tab>
        </Tabs.List>
      </Tabs.ListContainer>
    </Tabs>
    <div className="mb-5"><Alert status="accent"><Alert.Indicator /><Alert.Content><Alert.Description>{t('stages.note')}</Alert.Description></Alert.Content></Alert></div>
    {tab === 'stages' ? <div className="grid gap-6">
      {stageList.map(stage => <Section key={stage.id} flush title={`${stage.seqNo} · ${t(`stageNames.${stage.stageCode}`, { defaultValue: stage.stageName })}`}
        description={[stage.isBatch ? t('stages.batch') : null, stage.qcPoint ? t('stages.qcPoint') : null].filter(Boolean).join(' · ') || undefined}
        actions={<Button size="sm" variant="outline" onPress={() => setStepDialog({ stage, step: null })}><Plus size={14} aria-hidden="true" />{t('stages.addStep')}</Button>}>
        <DataTable columns={stepColumns(stage)} data={stage.steps ?? []} getRowKey={row => row.id} label={t(`stageNames.${stage.stageCode}`, { defaultValue: stage.stageName })} emptyText={t('stages.noSteps')} />
      </Section>)}
      {stages.isLoading && <p className="text-sm text-muted">{t('loading')}</p>}
    </div> : <DataTable columns={routeColumns} data={routes.data} getRowKey={row => row.id} isLoading={routes.isLoading} label={t('stages.routesTab')} />}
    {stepDialog && <StepDialog stage={stepDialog.stage} step={stepDialog.step} onClose={() => setStepDialog(null)} />}
    {routeDialog && <RouteDialog route={routeDialog === 'new' ? null : routeDialog} stages={stageList} coatings={coatings} onClose={() => setRouteDialog(null)} />}
    {pending && <ConfirmDialog open tone={pending.active ? 'primary' : 'danger'} busy={setStep.isPending || setRoute.isPending} onClose={() => setPending(null)} onConfirm={confirm}
      title={t(pending.active ? 'stages.activateTitle' : 'stages.deactivateTitle')} confirmLabel={t(pending.active ? 'activate' : 'deactivate')} cancelLabel={t('cancel')}
      message={t(pending.active ? 'stages.activateMessage' : 'stages.deactivateMessage', { name: pending.kind === 'step' ? pending.row.name : pending.row.code })} />}
  </>
}

/** Add / edit a step: name unique in the stage, order, standard minutes (whole number 1–600, optional). */
function StepDialog({ stage, step, onClose }: { stage: ProductionStageResponse; step: ProductionStepResponse | null; onClose: () => void }) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const save = useSaveStep()
  const nextSeq = Math.max(0, ...(stage.steps ?? []).map(row => row.seq)) + 1
  const initial = { name: step?.name ?? '', seq: String(step?.seq ?? nextSeq), minutes: step?.stdMinutes ? String(step.stdMinutes) : '' }
  const [form, setForm] = useState(initial)
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set = (field: keyof typeof form) => (value: string) => { setForm(current => ({ ...current, [field]: value })); setServer(null) }
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const minutes = Number(form.minutes)
  const errors = {
    name: !form.name.trim() ? tc('validation.required', { field: t('stages.stepName') }) : form.name.length > 60 ? tc('validation.max', { max: 60 }) : fieldError('name'),
    seq: !/^\d{1,2}$/.test(form.seq) || Number(form.seq) < 1 ? tc('validation.wholeNumber', { field: t('stages.order') }) : fieldError('seq'),
    minutes: form.minutes && (!Number.isInteger(minutes) || minutes < 1 || minutes > 600) ? t('stages.minutesRule') : fieldError('stdMinutes'),
  }
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (step && !dirty) { onClose(); return }
    save.mutate({ id: step?.id, stageId: stage.id, body: { name: form.name.trim(), seq: Number(form.seq), stdMinutes: form.minutes ? minutes : null, version: step?.version } }, {
      onSuccess: () => { notify('success', t('saved')); onClose() },
      onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
    })
  }
  return <AppModal open form dirty={dirty} busy={save.isPending} onClose={onClose} title={step ? t('stages.editStep', { name: step.name }) : t('stages.addStepTo', { stage: t(`stageNames.${stage.stageCode}`, { defaultValue: stage.stageName }) })}
    footer={<><Button variant="outline" isDisabled={save.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={save.isPending} onPress={submit}>{t('save')}</Button></>}>
    <div className="grid gap-4">
      {server && !server.field && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{server.message}</Alert.Description></Alert.Content></Alert>}
      <TextInput label={t('stages.stepName')} isRequired value={form.name} maxLength={60} onChange={set('name')} error={errors.name} forceError={showErrors} isReadOnly={step?.isQcStep} />
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput label={t('stages.order')} isRequired value={form.seq} maxLength={2} inputMode="numeric" onChange={set('seq')} error={errors.seq} forceError={showErrors} />
        <TextInput label={t('stages.stdMinutes')} value={form.minutes} maxLength={3} inputMode="numeric" onChange={set('minutes')} error={errors.minutes} forceError={showErrors} />
      </div>
    </div>
  </AppModal>
}

/** Add / edit a route template: code, name, stages in order (1 … 5) and the coatings that use it. */
function RouteDialog({ route, stages, coatings, onClose }: {
  route: ProductionRouteResponse | null; stages: ProductionStageResponse[]; coatings: { id: number; name: string }[]; onClose: () => void
}) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const save = useSaveRoute()
  const initial = { code: route?.code ?? '', name: route?.name ?? '', stageIds: (route?.stageIds ?? stages.map(stage => stage.id)).map(String), coatingIds: (route?.coatings ?? []).map(coating => String(coating.id)) }
  const [form, setForm] = useState(initial)
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set = <K extends keyof typeof form>(field: K) => (value: (typeof form)[K]) => { setForm(current => ({ ...current, [field]: value })); setServer(null) }
  const ordered = stages.filter(stage => form.stageIds.includes(String(stage.id)))
  const numbers = ordered.map(stage => stage.seqNo)
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const errors = {
    code: !form.code.trim() ? tc('validation.required', { field: t('stages.routeCode') }) : !/^[A-Za-z0-9_-]{1,20}$/.test(form.code.trim()) ? t('stages.routeCodeRule') : fieldError('code'),
    name: !form.name.trim() ? tc('validation.required', { field: t('stages.routeName') }) : fieldError('name'),
    stageIds: numbers[0] !== 1 || numbers.at(-1) !== 5 || !numbers.includes(2) || !numbers.includes(3) ? t('stages.routeRule') : fieldError('stageIds'),
    coatingIds: fieldError('coatingIds'),
  }
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (route && !dirty) { onClose(); return }
    save.mutate({ id: route?.id, body: { code: form.code.trim().toUpperCase(), name: form.name.trim(), stageIds: ordered.map(stage => stage.id), coatingIds: form.coatingIds.map(Number), version: route?.version } }, {
      onSuccess: () => { notify('success', t('saved')); onClose() },
      onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
    })
  }
  return <AppModal open size="lg" form dirty={dirty} busy={save.isPending} onClose={onClose} title={route ? t('stages.editRoute', { code: route.code }) : t('stages.addRoute')}
    footer={<><Button variant="outline" isDisabled={save.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={save.isPending} onPress={submit}>{t('save')}</Button></>}>
    <div className="grid gap-4">
      {server && !server.field && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{server.message}</Alert.Description></Alert.Content></Alert>}
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput label={t('stages.routeCode')} isRequired value={form.code} maxLength={20} onChange={value => set('code')(value.toUpperCase())} error={errors.code} forceError={showErrors} />
        <TextInput label={t('stages.routeName')} isRequired value={form.name} maxLength={100} onChange={set('name')} error={errors.name} forceError={showErrors} />
      </div>
      <CheckList label={t('stages.routeStages')} columns={1} value={form.stageIds} onChange={set('stageIds')} error={showErrors ? errors.stageIds : null}
        options={stages.map(stage => ({ id: String(stage.id), label: `${stage.seqNo} · ${t(`stageNames.${stage.stageCode}`, { defaultValue: stage.stageName })}` }))} />
      <p className="text-sm text-muted">{t('stages.preview')}: <span className="tabular-nums">{numbers.join(' → ') || '-'}</span></p>
      <CheckList label={t('stages.coatings')} columns={3} value={form.coatingIds} onChange={set('coatingIds')} error={showErrors ? errors.coatingIds : null}
        options={coatings.map(coating => ({ id: String(coating.id), label: coating.name }))} />
      <p className="text-sm text-muted">{t('stages.coatingHint')}</p>
    </div>
  </AppModal>
}
