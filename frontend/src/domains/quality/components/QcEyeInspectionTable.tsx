import { Input } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { EyeSide, JobPrescriptionEye } from '@/types/production'
import { formatDiopter } from '@/utils/format'
import { formatPrism } from '@/utils/prism'
import { EMPTY_EYE_DRAFT, readingErrors, toEyeInspection, type EyeInspectionDraft } from '../constants/qcPolicy'

const READINGS = [['sph', 'measuredSph'], ['cyl', 'measuredCyl'], ['axis', 'measuredAxis']] as const

/**
 * UC-QC-01/02: one row per eye of the JOB: the ordered prescription (SPH / CYL / AXIS / ADD / prism with B.I / B.O / B.U /
 * B.D) next to the lensmeter readings and the PASS / FAIL of that eye (qc_inspection per job_lens).
 */
export function QcEyeInspectionTable({ prescription, value, onChange, disabled, showErrors }: {
  prescription: readonly JobPrescriptionEye[]
  value: Partial<Record<EyeSide, EyeInspectionDraft>>
  onChange: (eye: EyeSide, draft: EyeInspectionDraft) => void
  disabled?: boolean
  showErrors?: boolean
}) {
  const { t } = useTranslation('quality')
  const { t: tp } = useTranslation('production')
  return <div className="overflow-x-auto rounded-md border border-border">
    <table className="table-banded min-w-full text-sm" aria-label={t('qc.inspection.title')}>
      <thead className="bg-background text-muted-foreground"><tr>
        <th scope="col" className="px-3 py-2 text-left font-medium">{tp('eye.eye')}</th>
        <th scope="col" className="px-3 py-2 text-left font-medium">{t('qc.inspection.ordered')}</th>
        <th scope="col" className="px-3 py-2 text-left font-medium">{tp('eye.prism')}</th>
        {READINGS.map(([field]) => <th key={field} scope="col" className="px-3 py-2 text-left font-medium">{t('qc.inspection.measured', { field: tp(`eye.${field}`) })}</th>)}
        <th scope="col" className="px-3 py-2 text-left font-medium">{t('qc.inspection.result')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></th>
      </tr></thead>
      <tbody>{prescription.map(row => {
        const draft = value[row.eye] ?? EMPTY_EYE_DRAFT
        const errors = showErrors ? readingErrors(toEyeInspection(row.eye, draft)) : {}
        const missing = showErrors && draft.result === null
        return <tr key={row.eye} className="border-t border-border align-top">
          <th scope="row" className="px-3 py-2 text-left font-medium">{row.eye}</th>
          <td className="whitespace-nowrap px-3 py-2 tabular-nums">
            {formatDiopter(row.sph)} / {formatDiopter(row.cyl)} × {row.axis ?? '-'}{row.add !== null ? ` · ADD ${formatDiopter(row.add)}` : ''}
          </td>
          <td className="whitespace-nowrap px-3 py-2 tabular-nums">{formatPrism(row)}</td>
          {READINGS.map(([field, key]) => {
            const error = errors[key]
            const id = `qc-${row.eye}-${field}`
            return <td key={field} className="px-2 py-2">
              <Input id={id} inputMode="decimal" autoComplete="off" className="w-24 tabular-nums" disabled={disabled}
                aria-label={`${row.eye} ${t('qc.inspection.measured', { field: tp(`eye.${field}`) })}`} aria-invalid={!!error}
                aria-describedby={error ? `${id}-error` : undefined} placeholder={field === 'axis' ? '0–180' : '±0.00'} maxLength={7}
                value={draft[field]} onChange={event => onChange(row.eye, { ...draft, [field]: event.target.value })} />
              {error && <p id={`${id}-error`} className="mt-1 max-w-24 text-xs text-destructive">{t(error)}</p>}
            </td>
          })}
          <td className="px-3 py-2">
            <div role="radiogroup" aria-label={t('qc.inspection.resultFor', { eye: row.eye })} aria-invalid={missing} className="flex gap-3">
              {(['PASS', 'FAIL'] as const).map(result => <label key={result} className="inline-flex cursor-pointer items-center gap-1.5">
                <input type="radio" name={`qc-result-${row.eye}`} checked={draft.result === result} disabled={disabled}
                  onChange={() => onChange(row.eye, { ...draft, result })} />
                <span className={result === 'FAIL' ? 'text-destructive' : undefined}>{t(`qc.inspection.${result}`)}</span>
              </label>)}
            </div>
            {missing && <p role="alert" className="mt-1 text-xs text-destructive">{t('qc.validation.resultRequired')}</p>}
          </td>
        </tr>
      })}</tbody>
    </table>
  </div>
}
