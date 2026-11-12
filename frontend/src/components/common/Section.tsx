import type { ReactNode } from 'react'
import { cn } from '@/utils/cn'
import { MotionSurface } from './MotionSurface'

interface SectionProps {
  title?: ReactNode
  description?: ReactNode
  /** Buttons or badges on the right of the title. */
  actions?: ReactNode
  children: ReactNode
  /** Body without padding, for a table that fills the panel. */
  flush?: boolean
  /** Line under the header. */
  divided?: boolean
  className?: string
  /** Heading level for the title (default h2). */
  as?: 'h2' | 'h3'
  id?: string
}

/** Solid panel (8px) with an optional titled header: the one container for grouped data, forms and tables. */
export function Section({ title, description, actions, children, flush, divided, className, as: Heading = 'h2', id }: SectionProps) {
  const headingId = id ? `${id}-title` : undefined
  return <MotionSurface><section id={id} className={cn('section-panel', className)} data-flush={flush || undefined} aria-labelledby={title ? headingId : undefined}>
    {(title || actions) && <div className="section-panel__header" data-divided={divided || undefined}>
      <div className="min-w-0">
        {title && <Heading id={headingId} className="section-panel__title">{title}</Heading>}
        {description && <p className="section-panel__description">{description}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2">{actions}</div>}
    </div>}
    <div className="section-panel__body">{children}</div>
  </section></MotionSurface>
}
