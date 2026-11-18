import { Fade } from '@animate-ui/react/primitives/effects/fade'
import { useShouldReduceMotion } from '@animate-ui/react/utils/motion'
import type { ReactElement } from 'react'

/** Animate a native element without adding a layout wrapper or remounting its form state. */
export function MotionSurface({ children, distance = 6 }: { children: ReactElement; distance?: number }) {
  const reduce = useShouldReduceMotion()
  return <Fade asChild
    initial="hidden" animate="visible"
    variants={{ hidden: { opacity: reduce ? 1 : 0, y: reduce ? 0 : distance }, visible: { opacity: 1, y: 0 } }}
    transition={{ type: 'tween', duration: reduce ? 0 : 0.2, ease: [0.22, 1, 0.36, 1] }}
    data-motion-surface="true">
    {children}
  </Fade>
}
