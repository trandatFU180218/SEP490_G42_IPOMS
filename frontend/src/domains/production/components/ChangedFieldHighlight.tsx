import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'

/** Marks a value changed by an accepted change request. Renders children unchanged when inactive. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B4: HIGHLIGHT_CHANGED_FIELDS)
export function ChangedFieldHighlight({ active, children }: { active: boolean; children: ReactNode }) {
  const { t } = useTranslation('production')
  if (!active) return <>{children}</>
  return <mark className="rounded-sm bg-warning-soft px-1 text-warning-text" title={t('changeRequest.changedField')}>
    {children}<span className="sr-only"> ({t('changeRequest.changedField')})</span>
  </mark>
}
