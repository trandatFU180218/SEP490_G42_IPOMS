import { Button, Label, ListBox, Select, Tabs } from '@heroui/react'
import { Flame } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { SearchField } from '@/components/common/SearchField'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { Pagination } from '@/components/common/Pagination'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import { usePagination } from '@/hooks/usePagination'
import { DEFECT_STATUS, DISPOSITION, type DefectReportDetailResponse, type DefectStatus, type DispositionCode } from '@/types/quality'
import { formatDateTime } from '@/utils/format'
import { dispositionLabelKey } from '@/domains/quality/constants/disposition'
import { useDefectReports } from '@/domains/quality/hooks/useDefectReport'
import { DispositionDialog } from '../components/DispositionDialog'

type DefectTab = 'pending' | 'waitingQc' | 'log'
const TAB_STATUS: Record<DefectTab, DefectStatus> = {
  pending: DEFECT_STATUS.AWAITING_LAB_DECISION,
  waitingQc: DEFECT_STATUS.WAITING_QC_CONFIRMATION,
  log: DEFECT_STATUS.DECIDED,
}
const ALL = 'ALL'
const DECISIONS = [ALL, DISPOSITION.NEW_BLANK, DISPOSITION.SAME_LENS, DISPOSITION.REJECT_ITEM] as const

/** /quality/remakes and /quality/rework open the decision log filtered on that decision. */
function initialView(pathname: string): { tab: DefectTab; decision: DispositionCode | typeof ALL } {
  if (pathname.endsWith('/remakes')) return { tab: 'log', decision: DISPOSITION.NEW_BLANK }
  if (pathname.endsWith('/rework')) return { tab: 'log', decision: DISPOSITION.SAME_LENS }
  return { tab: 'pending', decision: ALL }
}

/**
 * UC-LL-04/05/06/08: confirmed defects waiting for the Lab Leader's decision, reports still waiting for QC,
 * and the decision log. Labels for Remake / Rework come from domains/quality/constants/disposition.ts.
 */
export function DefectDispositionPage() {
  const { t } = useTranslation('quality')
  const { t: tp } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const start = initialView(useLocation().pathname)
  const [tab, setTab] = useState<DefectTab>(start.tab)
  const [decision, setDecision] = useState<DispositionCode | typeof ALL>(start.decision)
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const { page, size, setPage, reset } = usePagination()
  const [selected, setSelected] = useState<DefectReportDetailResponse | null>(null)
  const [notice, setNotice] = useState<{ message: string; key: number } | null>(null)

  const query = useDefectReports({
    statusCodes: [TAB_STATUS[tab]], decision: tab === 'log' && decision !== ALL ? decision : undefined,
    keyword: debouncedKeyword || undefined, page, size, sort: tab === 'pending' ? 'reportedAt,asc' : 'reportedAt,desc',
  })
  const changeTab = (next: DefectTab) => { setTab(next); reset() }
  // Count-only queries for the summary strip (totalElements of one row).
  const pendingCount = useDefectReports({ statusCodes: [TAB_STATUS.pending], page: 0, size: 1 }).data?.totalElements
  const waitingQcCount = useDefectReports({ statusCodes: [TAB_STATUS.waitingQc], page: 0, size: 1 }).data?.totalElements

  const columns: DataTableColumn<DefectReportDetailResponse>[] = [
    {
      key: 'job', header: t('disposition.columns.job'), cell: row => <div className="grid">
        <span className="font-medium tabular-nums">{row.jobNumber}</span>
        <span className="text-xs text-muted-foreground">{row.orderCode}</span>
      </div>,
    },
    { key: 'priority', header: t('disposition.columns.priority'), cell: row => row.priority === 'Urgent' ? <StatusBadge tone="danger" icon={Flame}>{t('disposition.urgent')}</StatusBadge> : '—' },
    { key: 'source', header: t('disposition.columns.source'), cell: row => `${t(`disposition.source.${row.source}`)}${row.failLevel ? ` · ${t(`disposition.failLevel.${row.failLevel}`)}` : ''}` },
    { key: 'defect', header: t('disposition.columns.defect'), cell: row => `${row.defectCode.code} · ${t(`defect.eyes.${row.eye}`)}` },
    { key: 'origin', header: t('defect.originStage'), cell: row => row.originStage ? tp(`stages.${row.originStage.stageCode}`, { defaultValue: row.originStage.stageName }) : '—' },
    { key: 'responsible', header: t('defect.responsible'), cell: row => row.responsible?.name ?? '—' },
    tab === 'log'
      ? { key: 'decision', header: t('disposition.columns.decision'), cell: row => row.decision ? <div className="grid">
          <span>{t(dispositionLabelKey(row.decision.decision))}</span>
          <span className="text-xs text-muted-foreground">{row.decision.decidedBy} · {formatDateTime(row.decision.decidedAt)}</span>
        </div> : '—' }
      : { key: 'recommendation', header: t('disposition.fields.qcRecommendation'), cell: row => row.qcRecommendation ? t(dispositionLabelKey(row.qcRecommendation)) : '—' },
    { key: 'reported', header: t('disposition.columns.reported'), cell: row => formatDateTime(row.reportedAt) },
    {
      key: 'actions', header: t('disposition.columns.actions'), cell: row => <Button size="sm" variant={tab === 'pending' ? 'primary' : 'outline'} onPress={() => setSelected(row)}>
        {t(tab === 'pending' ? 'disposition.decide' : 'disposition.view')}
      </Button>,
    },
  ]

  return <>
    <PageHeader title={t('disposition.title')} description={t('disposition.description')} />
    {notice && <FeedbackNotice status="success" message={notice.message} eventKey={notice.key} />}
    <StatStrip label={t('disposition.title')}>
      <StatTile label={t('disposition.tabs.pending')} value={pendingCount} tone="danger" selected={tab === 'pending'} onPress={() => changeTab('pending')} />
      <StatTile label={t('disposition.tabs.waitingQc')} value={waitingQcCount} tone="warning" selected={tab === 'waitingQc'} onPress={() => changeTab('waitingQc')} />
    </StatStrip>
    <Tabs selectedKey={tab} onSelectionChange={key => changeTab(key as DefectTab)}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={t('disposition.title')}>
          {(['pending', 'waitingQc', 'log'] as const).map(id => <Tabs.Tab key={id} id={id}>{t(`disposition.tabs.${id}`)}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
    </Tabs>

    <Toolbar className="mb-4">
      <SearchField label={t('disposition.search')} maxLength={60} value={keyword} onChange={event => { setKeyword(event.target.value); reset() }} />
      {tab === 'log' && <Select className="w-full sm:w-56" aria-label={t('disposition.decisionFilter')} value={decision}
        onChange={value => { setDecision((value ?? ALL) as DispositionCode | typeof ALL); reset() }}>
        <Label className="sr-only">{t('disposition.decisionFilter')}</Label>
        <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
        <Select.Popover><ListBox aria-label={t('disposition.decisionFilter')}>
          {DECISIONS.map(code => {
            const label = code === ALL ? t('disposition.allDecisions') : t(dispositionLabelKey(code))
            return <ListBox.Item key={code} id={code} textValue={label}><Label>{label}</Label><ListBox.ItemIndicator /></ListBox.Item>
          })}
        </ListBox></Select.Popover>
      </Select>}
    </Toolbar>
    {tab === 'waitingQc' && <p className="mb-4 text-sm text-muted-foreground">{t('disposition.waitingQcHint')}</p>}

    {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
    <DataTable columns={columns} data={query.data?.content} getRowKey={row => row.id} isLoading={query.isLoading || query.isFetching}
      emptyText={t(`disposition.empty.${tab}`)} />
    {query.data && <Pagination page={query.data.page} totalPages={query.data.totalPages} totalElements={query.data.totalElements} onPageChange={setPage} />}

    <DispositionDialog report={selected} onClose={() => setSelected(null)} onDecided={message => setNotice(current => ({ message, key: (current?.key ?? 0) + 1 }))} />
  </>
}
