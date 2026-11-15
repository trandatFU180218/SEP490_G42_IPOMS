import { Factory, Inbox, PackageSearch, PlayCircle } from 'lucide-react'
import { Tabs } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useSearchParams } from 'react-router'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { LAB_ORDER_STATUS, type LabOrderStatus } from '@/types/production'
import { useLabOrders } from '@/domains/production/hooks/useLabOrders'
import { CancelledOrdersTable } from '../components/CancelledOrdersTable'
import { ReleasedOrdersTable } from '../components/ReleasedOrdersTable'
import { ReviewQueueTable } from '../components/ReviewQueueTable'
import { CANCEL_ENABLED } from '@/domains/production/constants/labLeaderPolicy'

type LabTab = 'queue' | 'released' | 'cancelled'

/** Count-only query: the server returns totalElements, one row is enough. */
function useCount(statusCodes: LabOrderStatus[], onHold?: boolean) {
  return useLabOrders({ statusCodes, onHold, page: 0, size: 1 }).data?.totalElements
}

/** Lab Leader workspace: review queue (A1) plus, when cancelling is enabled, released orders and the cancelled orders log (B2). */
export function LabWorkspacePage() {
  const { t } = useTranslation('production')
  const [params, setParams] = useSearchParams()
  // Order Setup hands its result (released, waiting blank…) back through navigation state.
  const handedOver = (useLocation().state as { feedback?: string } | null)?.feedback
  const [feedback, setFeedback] = useState<{ message: string; key: number } | null>(() => handedOver ? { message: handedOver, key: Date.now() } : null)
  // PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B2: CANCEL_ENABLED)
  const tabs: LabTab[] = CANCEL_ENABLED ? ['queue', 'released', 'cancelled'] : ['queue']
  const requested = params.get('tab') as LabTab | null
  const tab: LabTab = requested && tabs.includes(requested) ? requested : 'queue'
  const notify = (message: string) => setFeedback({ message, key: Date.now() })
  const received = useCount([LAB_ORDER_STATUS.RECEIVED], false)
  const waitingBlank = useCount([LAB_ORDER_STATUS.WAITING_BLANK], false)
  const readyForProduction = useCount([LAB_ORDER_STATUS.READY_FOR_PRODUCTION])
  const inProcess = useCount([LAB_ORDER_STATUS.IN_PROCESS])

  return <>
    <PageHeader title={t('workspace.title')} description={t('workspace.description')} />
    {feedback && <FeedbackNotice status="success" message={feedback.message} eventKey={feedback.key} />}
    <StatStrip label={t('workspace.title')}>
      <StatTile label={t('status.RECEIVED')} value={received} tone="warning" icon={Inbox} />
      <StatTile label={t('status.WAITING_BLANK')} value={waitingBlank} tone="neutral" icon={PackageSearch} />
      <StatTile label={t('status.READY_FOR_PRODUCTION')} value={readyForProduction} tone="highlight" icon={PlayCircle} />
      <StatTile label={t('status.IN_PROCESS')} value={inProcess} tone="success" icon={Factory} />
    </StatStrip>
    <Tabs selectedKey={tab} onSelectionChange={key => setParams(key === 'queue' ? {} : { tab: String(key) }, { replace: true })}>
      <Tabs.ListContainer>
        <Tabs.List aria-label={t('workspace.title')}>
          {tabs.map(id => <Tabs.Tab key={id} id={id}>{t(`workspace.tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
      <Tabs.Panel id="queue" className="mt-5 p-0"><ReviewQueueTable onFeedback={notify} /></Tabs.Panel>
      {CANCEL_ENABLED && <Tabs.Panel id="released" className="mt-5 p-0"><ReleasedOrdersTable onFeedback={notify} /></Tabs.Panel>}
      {CANCEL_ENABLED && <Tabs.Panel id="cancelled" className="mt-5 p-0"><CancelledOrdersTable onFeedback={notify} /></Tabs.Panel>}
    </Tabs>
  </>
}
