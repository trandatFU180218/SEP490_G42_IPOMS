import { Alert, Button } from '@heroui/react'
import { ArrowLeft, ClipboardCheck } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link, generatePath, useNavigate, useParams } from 'react-router'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { JOB_STATUS, LAB_ORDER_STATUS, type JobResponse, type ProductionSetupItemResponse } from '@/types/production'
import { formatDate } from '@/utils/format'
import { LabOrderStatusChip } from '@/domains/production/components/LabOrderStatusChip'
import { useJobList } from '@/domains/production/hooks/useJobs'
import { useOrderSetup, useProductionStages } from '@/domains/production/hooks/useOrderSetup'
import { SHOW_CUSTOMER_NAME } from '@/domains/production/constants/labLeaderPolicy'
import { overLimitEyes } from '@/domains/production/utils/technicalLimit'

const signed = (value: number | null) => value === null ? '—' : `${value > 0 ? '+' : ''}${value.toFixed(2)}`

/**
 * UC-LL-02 View Order Detail: prescription per item with the technical feasibility check (GBR-LL-06), and once
 * released the JOBs with their stage progress (View Stage Progress). No price, dealer or tax data.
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

  return <>
    <PageHeader title={t('orderDetail.title', { code: order.orderCode })} description={t('orderDetail.description')} />
    <div className="mb-6 flex flex-wrap items-center gap-3">
      <Button variant="ghost" onPress={() => navigate(ROUTES.ORDERS)}><ArrowLeft size={16} aria-hidden="true" />{t('orderDetail.back')}</Button>
      <LabOrderStatusChip status={order.status} />
      {inReview && !order.cannotProduce && <Button variant="primary" onPress={() => navigate(generatePath(ROUTES.PRODUCTION_ORDER_SETUP, { orderId: String(order.orderId) }))}>
        <ClipboardCheck size={16} aria-hidden="true" />{t('actions.setup')}
      </Button>}
    </div>
    <dl className="mb-6 grid grid-cols-2 gap-x-4 gap-y-3 rounded-lg border border-border bg-card p-5 text-sm sm:grid-cols-4">
      {SHOW_CUSTOMER_NAME && <div><dt className="text-muted-foreground">{t('columns.customer')}</dt><dd className="mt-1">{order.customerName}</dd></div>}
      <div><dt className="text-muted-foreground">{t('columns.dueDate')}</dt><dd className="mt-1">{formatDate(order.dueDate)}</dd></div>
      <div><dt className="text-muted-foreground">{t('columns.items')}</dt><dd className="mt-1">{order.items.length}</dd></div>
      {order.status === LAB_ORDER_STATUS.WAITING_BLANK && <div><dt className="text-muted-foreground">{t('orderDetail.expectedBlank')}</dt><dd className="mt-1">{formatDate(order.expectedBlankDate)}</dd></div>}
      {order.note && <div className="col-span-full"><dt className="text-muted-foreground">{t('orderDetail.note')}</dt><dd className="mt-1 whitespace-pre-line">{order.note}</dd></div>}
    </dl>
    {order.cannotProduce && <Alert status="warning" className="mb-6"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('orderDetail.cannotProduce')}</Alert.Title><Alert.Description>{order.cannotProduce.reason}</Alert.Description>
    </Alert.Content></Alert>}

    <div className="grid gap-5">
      {order.items.map((item, index) => <ItemCard key={item.itemId} index={index} item={item} jobs={jobs.filter(job => job.itemId === item.itemId)} stageCount={stages.length} />)}
    </div>
  </>
}

function ItemCard({ index, item, jobs, stageCount }: { index: number; item: ProductionSetupItemResponse; jobs: JobResponse[]; stageCount: number }) {
  const { t } = useTranslation('production')
  const overLimit = overLimitEyes(item)
  return <section className="rounded-lg border border-border bg-card p-5" aria-labelledby={`item-${item.itemId}`}>
    <h2 id={`item-${item.itemId}`} className="font-heading text-lg font-semibold">{t('setup.itemTitle', { number: index + 1 })}</h2>
    <p className="mt-1 text-sm text-muted-foreground">{item.lensName} · {item.lensType} · {item.refractiveIndex} · {item.coatingName}</p>
    <p className={`mt-3 text-sm ${overLimit.length ? 'text-warning' : 'text-success'}`}>
      {overLimit.length
        ? overLimit.map(eye => t('setup.overLimit.message', { eye: eye.eye, value: eye.value.toFixed(2), limit: eye.limit.toFixed(2) })).join(' ')
        : t('orderDetail.feasible')}
    </p>
    <div className="mt-4 overflow-x-auto rounded-md border border-border">
      <table className="min-w-full text-sm tabular-nums">
        <thead className="bg-background text-muted-foreground"><tr>
          {(['eye', 'sph', 'cyl', 'axis', 'add', 'pd', 'base', 'quantity'] as const).map(column => <th key={column} scope="col" className="px-3 py-2 text-left font-medium">{t(`eye.${column}`)}</th>)}
        </tr></thead>
        <tbody>{item.eyes.map(eye => <tr key={eye.eye} className="border-t border-border">
          <th scope="row" className="px-3 py-2 text-left font-medium">{eye.eye}</th>
          <td className="px-3 py-2">{signed(eye.sph)}</td><td className="px-3 py-2">{signed(eye.cyl)}</td><td className="px-3 py-2">{eye.axis ?? '—'}</td>
          <td className="px-3 py-2">{signed(eye.add)}</td><td className="px-3 py-2">{eye.pd ?? '—'}</td><td className="px-3 py-2">{eye.base ?? '—'}</td><td className="px-3 py-2">{eye.quantity}</td>
        </tr>)}</tbody>
      </table>
    </div>
    <h3 className="mt-5 mb-2 text-sm font-medium">{t('orderDetail.jobs')}</h3>
    {jobs.length === 0 ? <p className="text-sm text-muted-foreground">{t('orderDetail.noJobs')}</p>
      : <ul className="grid gap-2">{jobs.map(job => <li key={job.id} className="flex flex-wrap items-center justify-between gap-3 rounded-md border border-border px-3 py-2 text-sm">
        <span className="font-medium tabular-nums">{job.jobNumber}</span>
        <span>{t(`stages.${job.stage.stageCode}`, { defaultValue: job.stage.stageName })}{job.step ? ` · ${t(`job.step.${job.step}`)}` : ''} · {t(`job.status.${job.status}`)}</span>
        <progress className="h-2 w-32" max={stageCount || 5} value={job.status === JOB_STATUS.FINISHED ? stageCount || 5 : job.stage.seqNo - 1} aria-label={t('orderDetail.progress')} />
        <Link className="text-link underline-offset-2 hover:underline" to={`${ROUTES.PRODUCTION_ITEMS}?job=${job.id}`}>{t('orderDetail.openJob')}</Link>
      </li>)}</ul>}
  </section>
}
