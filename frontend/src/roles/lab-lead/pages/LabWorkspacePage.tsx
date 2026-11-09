import { Tabs } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useSearchParams } from 'react-router'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { CancelledOrdersTable } from '../components/CancelledOrdersTable'
import { ReleasedOrdersTable } from '../components/ReleasedOrdersTable'
import { ReviewQueueTable } from '../components/ReviewQueueTable'
import { CANCEL_ENABLED } from '@/domains/production/constants/labLeaderPolicy'

type LabTab = 'queue' | 'released' | 'cancelled'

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

  return <>
    <PageHeader title={t('workspace.title')} description={t('workspace.description')} />
    {feedback && <FeedbackNotice status="success" message={feedback.message} eventKey={feedback.key} />}
    <Tabs variant="secondary" className="lab-review-tabs" selectedKey={tab} onSelectionChange={key => setParams(key === 'queue' ? {} : { tab: String(key) }, { replace: true })}>
      <Tabs.ListContainer>
        <Tabs.List aria-label={t('workspace.title')}>
          {tabs.map(id => <Tabs.Tab key={id} id={id} className="min-h-11 w-auto shrink-0 whitespace-nowrap">{t(`workspace.tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
      <Tabs.Panel id="queue" className="mt-4 p-0"><ReviewQueueTable onFeedback={notify} /></Tabs.Panel>
      {CANCEL_ENABLED && <Tabs.Panel id="released" className="mt-4 p-0"><ReleasedOrdersTable onFeedback={notify} /></Tabs.Panel>}
      {CANCEL_ENABLED && <Tabs.Panel id="cancelled" className="mt-4 p-0"><CancelledOrdersTable onFeedback={notify} /></Tabs.Panel>}
    </Tabs>
  </>
}
