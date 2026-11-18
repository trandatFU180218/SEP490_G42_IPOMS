import { Alert, Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { Link, generatePath, useNavigate, useParams } from 'react-router'
import { OrderFlags } from '@/components/common/OrderCodeLabel'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { PowerTable } from '@/components/common/PowerTable'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { LAB_ORDER_STATUS, type JobResponse, type OrderEyeResponse, type ProductionSetupItemResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { formatPrism, hasPrism } from '@/utils/prism'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'
import { OrderPhotoGallery } from '@/domains/production/components/OrderPhotoGallery'
import { useJobList } from '@/domains/production/hooks/useJobs'
import { useOrderSetup, useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { SHOW_CUSTOMER_NAME } from '@/domains/production/constants/labLeaderPolicy'
import { overLimitEyes } from '@/domains/production/utils/technicalLimit'
import { JOB_DISPLAY_STATUS, jobDisplayStatus } from '@/domains/production/constants/productionEnums'

/**
 * UC-LL-02 View Order Detail: prescription per item with the technical feasibility check (GBR-LL-06), and once
 * released the JOBs with their stage progress (View Stage Progress). No price, dealer or tax data.
 * Layout: order facts + items on the left, JOB progress in a sticky column on the right.
 */
export function LabOrderDetailPage() {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const orderId = Number(useParams().orderId)
  const setup = useOrderSetup(orderId)
  const jobs = useJobList({ orderId, size: 50 }, orderId > 0).data?.content ?? []
  const stages = useProductionStages().data ?? []

  if (setup.isLoading) return <p className="text-sm text-muted-foreground">{t('orderDetail.loading')}</p>
  if (!setup.data) return setup.error ? <FeedbackNotice status="danger" message={errorMessage(setup.error)} eventKey={setup.errorUpdatedAt} /> : null
  const order = setup.data
  const inReview = order.status === LAB_ORDER_STATUS.RECEIVED || order.status === LAB_ORDER_STATUS.WAITING_BLANK
  // Progress counts the stages of this order (rx_order_stage, saved with the setup at release), not every stage.
  const orderStageIds = order.draft?.stageIds.length ? order.draft.stageIds : stages.map(stage => stage.id)

  return <>
    <PageHeader title={t('orderDetail.title', { code: order.orderCode })} description={t('orderDetail.description')}
      back={{ to: ROUTES.ORDERS, label: t('orderDetail.back') }} meta={<><LabOrderStatusChip status={order.status} /><OrderFlags code={order.orderCode} dueDate={order.dueDate} status={order.status} /></>}
      actions={inReview && !order.cannotProduce && <Button variant="primary" onPress={() => navigate(generatePath(ROUTES.PRODUCTION_ORDER_SETUP, { orderId: String(order.orderId) }))}>
        {t('actions.setup')}
      </Button>} />

    {order.cannotProduce && <Alert status="warning" className="mb-6"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('orderDetail.cannotProduce')}</Alert.Title><Alert.Description>{order.cannotProduce.reason}</Alert.Description>
    </Alert.Content></Alert>}

    <div className="split-layout">
      <div className="grid min-w-0 gap-6">
        <Section title={t('orderDetail.summary')}>
          <DescriptionList columns={4}>
            {SHOW_CUSTOMER_NAME && <DescriptionItem label={t('columns.customer')}>{order.customerName}</DescriptionItem>}
            <DescriptionItem label={t('columns.dueDate')}>{formatDate(order.dueDate)}</DescriptionItem>
            <DescriptionItem label={t('columns.items')}>{order.items.length}</DescriptionItem>
            {order.status === LAB_ORDER_STATUS.WAITING_BLANK && <DescriptionItem label={t('orderDetail.expectedBlank')}>{formatDate(order.expectedBlankDate)}</DescriptionItem>}
            <DescriptionItem label={t('setup.contactAddress')} wide><span className="break-words">{order.contactAddress || t('setup.contactAddressDefault')}</span></DescriptionItem>
            {order.note && <DescriptionItem label={t('orderDetail.note')} wide><span className="whitespace-pre-line">{order.note}</span></DescriptionItem>}
            {!!order.photos?.length && <DescriptionItem label={t('setup.photos')} wide><OrderPhotoGallery orderId={order.orderId} photos={order.photos} /></DescriptionItem>}
          </DescriptionList>
        </Section>
        {order.items.map((item, index) => <ItemSection key={item.itemId} index={index} item={item} />)}
      </div>

      <aside className="split-layout__aside">
        <Section title={t('orderDetail.jobs')} description={jobs.length ? t('orderDetail.jobCount', { count: jobs.length }) : undefined}>
          {jobs.length === 0 ? <p className="text-sm text-muted-foreground">{t('orderDetail.noJobs')}</p>
            : <ul className="grid divide-y divide-border">{jobs.map(job => <JobRow key={job.id} job={job} orderStageIds={orderStageIds} itemNumber={order.items.findIndex(item => item.itemId === job.itemId) + 1} />)}</ul>}
        </Section>
      </aside>
    </div>
  </>
}

function ItemSection({ index, item }: { index: number; item: ProductionSetupItemResponse }) {
  const { t } = useTranslation('production')
  const overLimit = overLimitEyes(item)
  return <Section title={t('setup.itemTitle', { number: index + 1 })} description={`${item.lensName} · ${item.lensType} · ${item.refractiveIndex} · ${item.coatingName}`}
    actions={<span className={`text-sm font-medium ${overLimit.length ? 'text-warning-text' : 'text-success-text'}`}>{overLimit.length ? t('orderDetail.overLimit') : t('orderDetail.feasible')}</span>}>
    {overLimit.length > 0 && <p className="mb-3 text-sm text-warning-text">
      {overLimit.map(eye => t('setup.overLimit.message', { eye: eye.eye, value: eye.value.toFixed(2), limit: eye.limit.toFixed(2) })).join(' ')}
    </p>}
    {item.mirrorColor && <p className="mb-2 text-sm">{t('setup.mirrorColor', { color: item.mirrorColor })}</p>}
    {item.lwCode && <p className="mb-2 text-sm text-muted-foreground">{t('setup.lwCode')} <strong className="font-semibold tabular-nums text-foreground">{item.lwCode}</strong></p>}
    <PowerTable rows={item.eyes} showQuantity highlight={overLimit.map(eye => eye.eye)} label={t('setup.itemTitle', { number: index + 1 })}
      extra={[{ header: t('eye.pd'), cell: row => row.pd ?? '-' }, { header: t('eye.base'), cell: row => row.base ?? '-' },
        // Prism with its four base directions (order_eye V12), only when an eye has prism.
        ...(item.eyes.some(hasPrism) ? [{ header: t('eye.prism'), cell: (row: OrderEyeResponse) => formatPrism(row) }] : [])]} />
  </Section>
}

/** Stages done out of the order's stages; a stage waiting for QC1 / QC2 counts as done (only its QC step is pending). */
function JobRow({ job, orderStageIds, itemNumber }: { job: JobResponse; orderStageIds: readonly number[]; itemNumber: number }) {
  const { t } = useTranslation('production')
  const stageCount = orderStageIds.length
  const status = jobDisplayStatus(job)
  const position = Math.max(0, orderStageIds.indexOf(job.stage.id))
  const done = status === JOB_DISPLAY_STATUS.FINISHED ? stageCount : position + (status === JOB_DISPLAY_STATUS.WAITING_QC ? 1 : 0)
  return <li className="grid gap-2 py-3 first:pt-0 last:pb-0">
    <div className="flex items-center justify-between gap-3">
      <Link className="font-semibold tabular-nums text-link underline-offset-2 hover:underline" to={`${ROUTES.PRODUCTION_ITEMS}?job=${job.id}`}>{job.jobNumber}</Link>
      <span className="text-xs text-muted-foreground">{t('setup.itemTitle', { number: itemNumber })}</span>
    </div>
    <p className="text-sm">{t(`stages.${job.stage.stageCode}`, { defaultValue: job.stage.stageName })}{job.qcGate && status === JOB_DISPLAY_STATUS.WAITING_QC ? ` · ${job.qcGate}` : ''} · <span className="text-muted-foreground">{t(`job.status.${status}`)}</span></p>
    <div className="flex items-center gap-2">
      <progress className="h-1.5 flex-1 overflow-hidden rounded-full accent-[var(--brand)]" max={stageCount} value={done} aria-label={t('orderDetail.progress')} />
      <span className="text-xs tabular-nums text-muted-foreground">{done}/{stageCount}</span>
    </div>
  </li>
}
