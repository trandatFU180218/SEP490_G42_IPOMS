import { useId, type ReactNode } from 'react'

export interface Choice<T extends string> { value: T; label: ReactNode; hint?: ReactNode; disabled?: boolean; note?: ReactNode }

/** Radio group drawn as cards (same look as the Decide dialog). Errors are announced under the group. */
export function ChoiceCards<T extends string>({ legend, required, choices, value, onChange, disabled, error, columns = 1 }: {
  legend: string
  required?: boolean
  choices: Choice<T>[]
  value: T | null
  onChange: (value: T) => void
  disabled?: boolean
  error?: string | null
  columns?: 1 | 2 | 3
}) {
  const name = useId()
  const errorId = `${name}-error`
  const grid = columns === 3 ? 'sm:grid-cols-3' : columns === 2 ? 'sm:grid-cols-2' : ''
  return <fieldset className="grid gap-2" aria-describedby={error ? errorId : undefined}>
    <legend className="mb-2 text-sm font-medium">{legend}{required && <span aria-hidden="true" className="ml-1 text-destructive">*</span>}</legend>
    <div className={`grid gap-2 ${grid}`}>
      {choices.map(choice => {
        const off = disabled || choice.disabled
        return <label key={choice.value} className={`flex gap-3 rounded-md border p-3 ${value === choice.value ? 'border-brand bg-brand/5' : 'border-border'} ${off ? 'opacity-60' : 'cursor-pointer'}`}>
          <input type="radio" name={name} className="mt-1" checked={value === choice.value} disabled={off} onChange={() => onChange(choice.value)} />
          <span className="min-w-0">
            <span className="block text-sm font-medium">{choice.label}</span>
            {choice.hint && <span className="block text-xs leading-5 text-muted-foreground">{choice.hint}</span>}
            {choice.note && <span className="mt-1 block text-xs text-destructive">{choice.note}</span>}
          </span>
        </label>
      })}
    </div>
    {error && <p id={errorId} role="alert" className="text-sm text-destructive">{error}</p>}
  </fieldset>
}
