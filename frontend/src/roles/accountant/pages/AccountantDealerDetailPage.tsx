import { DealerDetailPage } from '@/domains/dealer/pages/DealerDetailPage'

/** View Dealer Detail of the Accountant (AC-02): the shared page with the Accountant actions; the Director gets it read only. */
export function AccountantDealerDetailPage() {
  return <DealerDetailPage manage />
}
