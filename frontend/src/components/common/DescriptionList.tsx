import type { CSSProperties, ReactNode } from 'react'
import { cn } from '@/utils/cn'

/** Label / value grid (2 columns on phones). Each child is a DescriptionItem. */
export function DescriptionList({ children, columns = 3, className }: { children: ReactNode; columns?: 2 | 3 | 4; className?: string }) {
  return <dl className={cn('description-list', className)} style={{ '--dl-columns': columns } as CSSProperties}>{children}</dl>
}

export function DescriptionItem({ label, children, wide }: { label: ReactNode; children: ReactNode; wide?: boolean }) {
  return <div className={cn('min-w-0', wide && 'col-span-full')}><dt>{label}</dt><dd>{children}</dd></div>
}
