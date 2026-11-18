import { UserRound } from 'lucide-react'
import { cn } from '@/utils/cn'

/** Fixed default identity illustration; no image upload or decorative frame. */
export function UserAvatar({ className, size = 18 }: { className?: string; size?: number }) {
  return <span aria-hidden="true" className={cn('inline-flex shrink-0 items-center justify-center text-brand', className)}><UserRound size={size} strokeWidth={1.7} /></span>
}
