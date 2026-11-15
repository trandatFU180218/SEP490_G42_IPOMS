import { Button, Input, Label } from '@heroui/react'
import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { JobResponse } from '@/types/production'
import { okNgError } from '../constants/jobRules'
import { MACHINE_MAX_LENGTH, MACHINE_SELECT_ENABLED, NOTE_MAX_LENGTH, PREFILL_OK_NG } from '../constants/workerPolicy'
import { useBatchCompleteJobs, useCompleteJob } from '../hooks/useJobActions'
import { ReasonField } from './ReasonField'

interface CompleteJobDialogProps {
  /** One JOB, or the selected JOBs of a batch stage. Null closes the dialog. */
  jobs: JobResponse[] | null
  batch: boolean
  onClose: () => void
  /** Called with the updated JOBs and those that recorded NG lenses. */
  onCompleted: (updated: JobResponse[], withNg: JobResponse[]) => void
}

/** UC-WK-02 Complete: OK + NG must equal the lenses of each JOB; a batch is saved all or nothing. */
export function CompleteJobDialog(props: CompleteJobDialogProps) {
  const { t } = useTranslation('production')
  return <AppModal form open={!!props.jobs} onClose={props.onClose} title={t(props.batch ? 'job.complete.batchTitle' : 'job.complete.title')}>
    {props.jobs && <CompleteForm {...props} jobs={props.jobs} />}
  </AppModal>
}

type Quantities = Record<number, { ok: string; ng: string }>

function CompleteForm({ jobs, batch, onClose, onCompleted }: CompleteJobDialogProps & { jobs: JobResponse[] }) {
  const { t } = useTranslation('production')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const single = useCompleteJob()
  const many = useBatchCompleteJobs()
  const mutation = batch ? many : single
  const [quantities, setQuantities] = useState<Quantities>(() => Object.fromEntries(jobs.map(job => [job.id, PREFILL_OK_NG ? { ok: String(job.lensCount), ng: '0' } : { ok: '', ng: '' }])))
  const [note, setNote] = useState('')
  const [machine, setMachine] = useState('')
  const [submitted, setSubmitted] = useState(false)

  const parsed = jobs.map(job => ({ job, okQty: Number(quantities[job.id].ok), ngQty: Number(quantities[job.id].ng) }))
  const rowErrors = Object.fromEntries(parsed.map(row => [row.job.id, okNgError(row.okQty, row.ngQty, row.job.lensCount)]))
  const noteError = note.length > NOTE_MAX_LENGTH ? 'validation.reasonTooLong' : undefined
  const update = (jobId: number, field: 'ok' | 'ng', value: string) => setQuantities(current => ({ ...current, [jobId]: { ...current[jobId], [field]: value } }))

  const submit = (event: FormEvent) => {
    event.preventDefault()
    setSubmitted(true)
    if (Object.values(rowErrors).some(Boolean) || noteError) return
    const trimmed = note.trim() || null
    const machineName = machine.trim() || null
    const done = (updated: JobResponse[]) => onCompleted(updated, parsed.filter(row => row.ngQty > 0).map(row => updated.find(job => job.id === row.job.id) ?? row.job))
    if (batch) {
      many.mutate({ items: parsed.map(row => ({ jobId: row.job.id, okQty: row.okQty, ngQty: row.ngQty })), machine: machineName, note: trimmed }, { onSuccess: done })
    } else {
      const [row] = parsed
      single.mutate({ jobId: row.job.id, okQty: row.okQty, ngQty: row.ngQty, machine: machineName, note: trimmed }, { onSuccess: job => done([job]) })
    }
  }

  return <form onSubmit={submit} noValidate className="grid gap-5">
    <p className="text-sm leading-6 text-muted-foreground">{t('job.complete.description')}</p>
    {mutation.error && <FeedbackNotice status="danger" message={errorMessage(mutation.error)} eventKey={mutation.failureCount} />}
    <div className="grid max-h-[45svh] gap-3 overflow-y-auto">
      {parsed.map(({ job }) => {
        const error = submitted ? rowErrors[job.id] : null
        return <fieldset key={job.id} className="grid gap-2 rounded-md border border-border p-3">
          <legend className="px-1 text-sm font-medium tabular-nums">{job.jobNumber} · {t(`stages.${job.stage.stageCode}`, { defaultValue: job.stage.stageName })}{job.step ? ` (${t(`job.step.${job.step}`)})` : ''} · {t('job.lensCount', { count: job.lensCount })}</legend>
          <div className="grid grid-cols-2 gap-3">
            {(['ok', 'ng'] as const).map(field => <div key={field} className="grid gap-1.5">
              <Label htmlFor={`qty-${job.id}-${field}`} className="text-sm">{t(`job.complete.${field}`)}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
              <Input id={`qty-${job.id}-${field}`} type="number" inputMode="numeric" min={0} max={job.lensCount} step={1} className="tabular-nums"
                aria-required="true" aria-invalid={!!error} value={quantities[job.id][field]} disabled={mutation.isPending}
                onChange={event => update(job.id, field, event.target.value)} />
            </div>)}
          </div>
          {error && <p role="alert" className="text-sm text-destructive">{t(error, { count: job.lensCount })}</p>}
        </fieldset>
      })}
    </div>
    {/* PENDING: chờ DN chốt - xem workerPolicy.ts (MACHINE_SELECT_ENABLED) */}
    {MACHINE_SELECT_ENABLED && <div className="grid gap-1.5">
      <Label htmlFor="complete-machine" className="text-sm font-medium">{t('job.complete.machine')}</Label>
      <Input id="complete-machine" value={machine} maxLength={MACHINE_MAX_LENGTH} autoComplete="off" disabled={mutation.isPending}
        placeholder={t('job.complete.machinePlaceholder')} onChange={event => setMachine(event.target.value)} />
    </div>}
    <ReasonField id="complete-note" label={t('job.complete.note')} value={note} onChange={setNote} required={false}
      disabled={mutation.isPending} error={submitted ? noteError : undefined} />
    <div className="dialog-actions flex justify-end gap-3">
      <Button variant="outline" onPress={onClose} isDisabled={mutation.isPending}>{tc('cancel')}</Button>
      <Button type="submit" variant="primary" isPending={mutation.isPending}>{t('job.actions.complete')}</Button>
    </div>
  </form>
}
