import { cn } from '@/utils/cn'

interface ProgressRingProps {
  value: number
  total: number
  /** Accessible name, e.g. "Đã chọn 3/8 mục". */
  label: string
  size?: number
  className?: string
}

/**
 * Small progress ring with "value/total" in the middle: accent while in progress, success green once complete.
 * Use for step-by-step choices (e.g. the 8 lens configuration steps).
 */
export function ProgressRing({ value, total, label, size = 52, className }: ProgressRingProps) {
  const stroke = 5
  const radius = (size - stroke) / 2
  const length = 2 * Math.PI * radius
  const ratio = total > 0 ? Math.min(1, Math.max(0, value / total)) : 0
  const complete = total > 0 && value >= total
  return <span role="img" aria-label={label} className={cn('progress-ring', className)} data-complete={complete || undefined}
    style={{ width: size, height: size }}>
    <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`} aria-hidden="true">
      <circle className="progress-ring__track" cx={size / 2} cy={size / 2} r={radius} strokeWidth={stroke} fill="none" />
      <circle className="progress-ring__value" cx={size / 2} cy={size / 2} r={radius} strokeWidth={stroke} fill="none"
        strokeLinecap="round" strokeDasharray={length} strokeDashoffset={length * (1 - ratio)} transform={`rotate(-90 ${size / 2} ${size / 2})`} />
    </svg>
    <span className="progress-ring__text" aria-hidden="true">{value}/{total}</span>
  </span>
}
