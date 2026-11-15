import { matchPath, useLocation } from 'react-router'
import { useTranslation } from 'react-i18next'
import { useAuth } from '@/hooks/useAuth'
import { modulesFor } from '@/roles'
import { UnderConstruction } from '@/components/common/UnderConstruction'

/** Honest destination for Report 3 navigation whose feature UI is not implemented yet. */
export function NavigationPage() {
  const { pathname } = useLocation(); const { t } = useTranslation('navigation')
  const { user } = useAuth()
  const screen = modulesFor(user?.roles).flatMap(module => module.screens)
    .find(entry => matchPath({ path: entry.path, end: true }, pathname))
  return <UnderConstruction title={t(screen?.titleKey ?? screen?.nav?.labelKey ?? 'sidebar')} description={t('planned')} />
}
