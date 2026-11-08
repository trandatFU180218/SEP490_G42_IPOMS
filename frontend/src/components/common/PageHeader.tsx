import type { ReactNode } from 'react'
import { MotionSurface } from './MotionSurface'

interface PageHeaderProps {
  title: string
  description?: string
  /** Buttons shown on the right, e.g. "Tạo đơn hàng". */
  actions?: ReactNode
}

export function PageHeader({ title, description, actions }: PageHeaderProps) {
  return (
    <MotionSurface><div className="page-heading mb-7 flex flex-wrap items-start justify-between gap-4">
      <div className="min-w-0">
        <h1 className="text-2xl font-semibold sm:text-[28px] tracking-tight">{title}</h1>
        <span aria-hidden="true" className="mt-3 block h-0.5 w-8 bg-brand/60" />
        {description && <p className="mt-2 max-w-2xl text-sm leading-6 text-muted-foreground">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div></MotionSurface>
  )
}
