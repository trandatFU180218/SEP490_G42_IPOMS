import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { RowActions } from '@/components/common/RowActions'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { ProductionStageResponse, ProductionStepResponse } from '@/types/production'
import { useProductionStages } from '../hooks/useOrderSetup'
import { useSaveStep, useSetStepActive } from '../hooks/useProductionConfig'

type Pending = { row: ProductionStepResponse; active: boolean }

/**
 * Production stages (UC-SA-15), System Admin and Lab Leader: the 5 seeded stages (read-only) with their steps, order and
 * standard minutes (1–600) (GBR-SA-07). Which stages an order runs is set by the Lab Leader per order (rx_order_stage,
 * GBR-LL-10), not here. Changes apply to JOBs approved afterwards; QC steps cannot be deactivated.
 */
export function ProductionConfigPage() {
  const { t } = useTranslation('admin'); const errorMessage = useApiErrorMessage()
  const stages = useProductionStages()
  const setStep = useSetStepActive()
  const [stepDialog, setStepDialog] = useState<{ stage: ProductionStageResponse; step: ProductionStepResponse | null } | null>(null)
  const [pending, setPending] = useState<Pending | null>(null)
  const stageList = [...(stages.data ?? [])].sort((a, b) => a.seqNo - b.seqNo)
  const error = stages.error

  const stepColumns = (stage: ProductionStageResponse): DataTableColumn<ProductionStepResponse>[] => [
    { key: 'seq', header: t('stages.order'), className: 'text-right', cell: row => <span className="tabular-nums">{row.seq}</span> },
    { key: 'name', header: t('stages.stepName'), cell: row => <div className="flex items-center gap-2"><span className="font-semibold text-foreground">{row.name}</span>
      {row.isQcStep && <StatusBadge tone="info">{t('stages.qcStep')}</StatusBadge>}</div> },
    { key: 'minutes', header: t('stages.stdMinutes'), className: 'text-right', cell: row => <span className="tabular-nums">{row.stdMinutes ?? '-'}</span> },
    { key: 'status', header: t('columns.status'), cell: row => <StatusBadge tone={row.isActive ? 'success' : 'neutral'}>{row.isActive ? t('activeStatus.ACTIVE') : t('activeStatus.INACTIVE')}</StatusBadge> },
    { key: 'actions', header: t('columns.actions'), cell: row => <RowActions menuLabel={t('stages.moreActions', { name: row.name })} menu={row.isQcStep ? [] : [row.isActive
      ? { id: 'off', label: t('deactivate'), danger: true, onAction: () => setPending({ row, active: false }) }
      : { id: 'on', label: t('activate'), onAction: () => setPending({ row, active: true }) }]}>
      <Button size="sm" variant="outline" onPress={() => setStepDialog({ stage, step: row })}>{t('edit')}</Button></RowActions> },
  ]
  const confirm = () => {
    if (!pending) return
    setStep.mutate({ id: pending.row.id, active: pending.active, version: pending.row.version }, {
      onSuccess: () => { notify('success', t('saved')); setPending(null) },
      onError: (failure: Error) => { notify('danger', errorMessage(failure)); setPending(null) },
    })
  }

  return <>
    <PageHeader title={t('stages.title')} description={t('stages.description')} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={stages.errorUpdatedAt} />}
    <div className="mb-5"><Alert status="accent"><Alert.Indicator /><Alert.Content><Alert.Description>{t('stages.note')}</Alert.Description></Alert.Content></Alert></div>
    <div className="grid gap-6">
      {stageList.map(stage => <Section key={stage.id} flush title={`${stage.seqNo} · ${t(`stageNames.${stage.stageCode}`, { defaultValue: stage.stageName })}`}
        description={[stage.isBatch ? t('stages.batch') : null, stage.qcPoint ? t('stages.qcPoint') : null].filter(Boolean).join(' · ') || undefined}
        actions={<Button size="sm" variant="outline" onPress={() => setStepDialog({ stage, step: null })}><Plus size={14} aria-hidden="true" />{t('stages.addStep')}</Button>}>
        <DataTable columns={stepColumns(stage)} data={stage.steps ?? []} getRowKey={row => row.id} label={t(`stageNames.${stage.stageCode}`, { defaultValue: stage.stageName })} emptyText={t('stages.noSteps')} />
      </Section>)}
      {stages.isLoading && <p className="text-sm text-muted">{t('loading')}</p>}
    </div>
    {stepDialog && <StepDialog stage={stepDialog.stage} step={stepDialog.step} onClose={() => setStepDialog(null)} />}
    {pending && <ConfirmDialog open tone={pending.active ? 'primary' : 'danger'} busy={setStep.isPending} onClose={() => setPending(null)} onConfirm={confirm}
      title={pending.active ? t('stages.activateTitle') : t('stages.deactivateTitle')} confirmLabel={pending.active ? t('activate') : t('deactivate')} cancelLabel={t('cancel')}
      message={pending.active ? t('stages.activateMessage', { name: pending.row.name }) : t('stages.deactivateMessage', { name: pending.row.name })} />}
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
