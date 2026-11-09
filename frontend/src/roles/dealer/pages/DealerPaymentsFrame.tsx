import { NavLink } from 'react-router'
import { useTranslation } from 'react-i18next'
import { UnderConstruction } from '@/components/common/UnderConstruction'
import { ROUTES } from '@/constants/routes'

export function DealerPaymentsFrame() {
  const { t } = useTranslation('navigation')
  return <>
    <UnderConstruction title={t('payments')} />
    <nav aria-label={t('payments')} className="mt-5 flex flex-wrap justify-center gap-4">
      <NavLink className="inline-flex min-h-11 items-center rounded-md border border-border bg-surface px-4 text-sm font-medium text-brand hover:bg-ice focus-visible:outline-brand"
        to={ROUTES.DEALER_PAYMENT_EVIDENCE}>{t('dealerPaymentEvidence')}</NavLink>
    </nav>
  </>
}
