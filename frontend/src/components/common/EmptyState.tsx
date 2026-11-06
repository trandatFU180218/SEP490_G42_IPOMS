import { Inbox } from 'lucide-react'
import { cn } from '@/utils/cn'
import type { ReactNode } from 'react'

interface EmptyStateProps {
  title: string
  description?: string
  action?: ReactNode
  appearance?: 'panel' | 'plain'
}

export function EmptyState({ title, description, action, appearance = 'panel' }: EmptyStateProps) {
  return (
    <div className={cn('flex flex-col items-center justify-center gap-3 px-6 text-center', appearance === 'plain' ? 'min-h-[min(50svh,420px)] py-12' : 'rounded-lg border border-border bg-card py-16')}>
      <span className="mb-2 flex size-14 items-center justify-center rounded-md bg-ice"><Inbox className="size-6 text-steel" aria-hidden="true" /></span>
      <p className="font-medium">{title}</p>
      {description && <p className="max-w-md text-sm leading-6 text-muted-foreground">{description}</p>}
      {action && <div className="mt-2">{action}</div>}
    </div>
  )
}
