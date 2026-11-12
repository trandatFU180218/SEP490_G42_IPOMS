import { Inbox, type LucideIcon } from 'lucide-react'
import { cn } from '@/utils/cn'
import { MotionSurface } from './MotionSurface'
import type { ReactNode } from 'react'

interface EmptyStateProps {
  title: string
  description?: string
  action?: ReactNode
  icon?: LucideIcon
  appearance?: 'panel' | 'plain'
}

export function EmptyState({ title, description, action, icon: Icon = Inbox, appearance = 'panel' }: EmptyStateProps) {
  return (
    <MotionSurface><div className={cn('flex flex-col items-center justify-center gap-3 px-6 text-center', appearance === 'plain' ? 'min-h-[min(50svh,420px)] py-12' : 'section-panel py-16')}>
      <span className="mb-1 flex size-14 items-center justify-center rounded-lg bg-ice"><Icon className="size-6 text-brand" strokeWidth={1.6} aria-hidden="true" /></span>
      <p className="font-heading text-base font-semibold">{title}</p>
      {description && <p className="max-w-md text-sm leading-6 text-muted-foreground">{description}</p>}
      {action && <div className="mt-2">{action}</div>}
    </div></MotionSurface>
  )
}
