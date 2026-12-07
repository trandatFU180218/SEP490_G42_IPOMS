import { Input } from '@heroui/react'
import { Search } from 'lucide-react'
import type { ComponentProps } from 'react'

type SearchFieldProps = Pick<ComponentProps<typeof Input>, 'value' | 'onChange' | 'maxLength' | 'onKeyDown'> & {
  label: string
  className?: string
}

export function SearchField({ label, className, ...inputProps }: SearchFieldProps) {
  return (
    <div className={`relative min-w-0 w-full max-w-md ${className ?? ''}`}>
      <Search className="pointer-events-none absolute top-1/2 start-3 size-4 -translate-y-1/2 text-steel" aria-hidden="true" />
      <Input {...inputProps} className="w-full ps-9" placeholder={label} aria-label={label} />
    </div>
  )
}
