import { generatePath, Navigate, useLocation, useParams } from 'react-router'
import { ROUTES } from '@/constants/routes'

/**
 * The Accountant has no separate debt screen (decision 16/11): dealer debt is the "Đại lý" list (AC-01 credit columns) and
 * the dealer detail (AC-02 debt tab). Old /finance/debts[/:dealerId] links open those, keeping the query string.
 */
export function DebtRedirect() {
  const { search } = useLocation(); const { dealerId } = useParams()
  const target = dealerId ? generatePath(ROUTES.DEALER_DETAIL, { dealerId }) : ROUTES.DEALERS
  return <Navigate to={`${target}${search}`} replace />
}
