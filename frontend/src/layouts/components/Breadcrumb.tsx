import { ChevronRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { findScreenTrail } from '../navigation'

/** Group › menu entry › detail, built from the role modules; the last part is the current page. */
export function Breadcrumb() {
  const { t } = useTranslation('navigation'); const { user } = useAuth(); const { pathname } = useLocation()
  if (pathname === ROUTES.ACCOUNT) {
    return <nav aria-label={t('breadcrumb')} className="breadcrumb"><span aria-current="page">{t('common:manageAccount')}</span></nav>
  }
  const trail = findScreenTrail(pathname, user?.roles)
  const separator = <ChevronRight size={14} aria-hidden="true" className="shrink-0" />
  return <nav aria-label={t('breadcrumb')} className="breadcrumb">
    {trail.group && <><span className="hidden whitespace-nowrap sm:inline">{t(`groups.${trail.group}`)}</span><span className="hidden sm:inline">{separator}</span></>}
    {trail.parent && (trail.detailKey
      ? <><Link to={trail.parent.path} className="truncate">{t(trail.parent.labelKey)}</Link>{separator}<span aria-current="page">{t(trail.detailKey)}</span></>
      : <span aria-current="page">{t(trail.parent.labelKey)}</span>)}
    {!trail.parent && trail.detailKey && <span aria-current="page">{t(trail.detailKey)}</span>}
  </nav>
}
