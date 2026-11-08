import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { Button, Input, Label } from '@heroui/react'
import { ScanLine } from 'lucide-react'
import { useRef, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { JobResponse } from '@/types/production'
import { formatDateTime } from '@/utils/format'
import { useScanJob } from '../hooks/useJobs'

interface ScanJobInputProps {
  /** Station rule: i18n key ("production") of why the JOB cannot be taken, or null. Worker: scanBlock; QC: qcScanBlock. */
  validate: (job: JobResponse) => string | null
  onAccepted: (job: JobResponse) => void
}

/**
 * UC-WK-01 / UC-QC-01: a barcode scanner types the JOB number and sends Enter. The JOB is looked up on the server,
 * then checked against the station rules; the reason is shown when it cannot be added.
 */
export function ScanJobInput({ validate, onAccepted }: ScanJobInputProps) {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const scan = useScanJob()
  const inputRef = useRef<HTMLInputElement>(null)
  const [code, setCode] = useState('')
  const [message, setMessage] = useState<string | null>(null)

  const submit = (event: FormEvent) => {
    event.preventDefault()
    const value = code.trim()
    if (!value || scan.isPending) return
    setMessage(null)
    scan.mutate(value, {
      onSuccess: job => {
        if (!job) return setMessage(t('job.scan.notFound', { code: value }))
        const block = validate(job)
        if (block) return setMessage(t(block, { owner: job.owner?.name, since: formatDateTime(job.startedAt) }))
        onAccepted(job)
        setCode('')
      },
      onError: error => setMessage(errorMessage(error)),
      onSettled: () => inputRef.current?.focus(),
    })
  }

  return <form onSubmit={submit} className="grid min-w-0 gap-2" noValidate>
    <Label htmlFor="scan-job" className="sr-only">{t('job.scan.label')}</Label>
    <div className="flex flex-wrap gap-2">
      <Input ref={inputRef} id="scan-job" className="min-w-0 flex-1 text-base tabular-nums" autoFocus autoComplete="off" maxLength={40}
        placeholder={t('job.scan.placeholder')} value={code} aria-invalid={!!message}
        onChange={event => { setCode(event.target.value); setMessage(null) }} />
      <Button type="submit" variant="primary" isPending={scan.isPending} isDisabled={!code.trim()}><ScanLine size={16} aria-hidden="true" />{t('job.scan.submit')}</Button>
    </div>
    {message && <FeedbackNotice status="danger" message={message} eventKey={scan.submittedAt} />}
  </form>
}
