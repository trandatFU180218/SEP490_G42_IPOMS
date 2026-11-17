import { Input } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { EyeSide } from '@/types/production'
import { EMPTY_READING, LENSMETER_FIELDS, readingErrors, toReading, type ReadingDraft } from '../constants/warrantyPolicy'

/** Measured SPH / CYL / AXIS / ADD of each defective eye (UC-QC-05), checked against GBR-CM-13. */
export function LensmeterFields({ eyes, value, onChange, disabled, showErrors }: {
  eyes: EyeSide[]
  value: Partial<Record<EyeSide, ReadingDraft>>
  onChange: (eye: EyeSide, draft: ReadingDraft) => void
  disabled?: boolean
  showErrors?: boolean
}) {
  const { t } = useTranslation('warranty')
  const { t: tp } = useTranslation('production')
  return <div className="overflow-x-auto rounded-md border border-border">
    <table className="table-banded min-w-full text-sm">
      <thead className="bg-background text-muted-foreground"><tr>
        <th scope="col" className="px-3 py-2 text-left font-medium">{tp('eye.eye')}</th>
        {LENSMETER_FIELDS.map(field => <th key={field} scope="col" className="px-3 py-2 text-left font-medium">{tp(`eye.${field}`)}</th>)}
      </tr></thead>
      <tbody>{eyes.map(eye => {
        const draft = value[eye] ?? EMPTY_READING
        const errors = showErrors ? readingErrors(toReading(eye, draft)) : {}
        return <tr key={eye} className="border-t border-border align-top">
          <th scope="row" className="px-3 py-2 text-left font-medium">{eye}</th>
          {LENSMETER_FIELDS.map(field => {
            const error = errors[field]
            const id = `lensmeter-${eye}-${field}`
            return <td key={field} className="px-2 py-2">
              <Input id={id} inputMode="decimal" autoComplete="off" className="w-24 tabular-nums" disabled={disabled}
                aria-label={`${eye} ${tp(`eye.${field}`)}`} aria-invalid={!!error} aria-describedby={error ? `${id}-error` : undefined}
                placeholder={field === 'axis' ? '0–180' : '±0.00'} maxLength={7}
                value={draft[field]} onChange={event => onChange(eye, { ...draft, [field]: event.target.value })} />
              {error && <p id={`${id}-error`} className="mt-1 max-w-24 text-xs text-destructive">{t(error)}</p>}
            </td>
          })}
        </tr>
      })}</tbody>
    </table>
  </div>
}
