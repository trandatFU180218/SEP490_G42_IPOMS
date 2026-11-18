import type { ReactNode } from 'react'
import { cn } from '@/utils/cn'
import { MotionSurface } from './MotionSurface'

/** Search and filters on the left, `actions` pushed right; wraps on small screens. No card around it. */
export function FilterBar({ children, actions, className, label }: { children?: ReactNode; actions?: ReactNode; className?: string; label?: string }) {
  return <MotionSurface distance={4}><div role={label ? 'search' : undefined} aria-label={label} className={cn('filter-bar', className)}>
    {children}
    {actions && <div className="filter-bar__actions">{actions}</div>}
  </div></MotionSurface>
}

/** Older name of FilterBar, kept for existing screens. */
export const Toolbar = FilterBar
