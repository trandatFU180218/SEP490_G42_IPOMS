import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { DealerSummaryResponse } from '@/types/dealer'
import { formatDate } from '@/utils/format'
import { DealerStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { OFFICIAL_DEALER_CODE_MAX, OFFICIAL_DEALER_CODE_PATTERN } from '@/domains/dealer/constants/dealerPolicy'
import { useBranches, useDealer, useDealers, useVerifyDealerCode } from '@/domains/dealer/hooks/useDealerAccount'

/**
 * Verify Dealer Code (AC-14 bản 15; GBR-AC-14), Accountant: dealers still on a provisional "TMP" code, oldest first. The
 * panel shows what the Sales entered (name, tax code, address, contact, phone, email, branches) and takes the official
 * code from the sales software (digits only, ≤ 10, unique). Saving sets the code Verified; orders keep their codes.
 * Not here: discount above the maximum (Director, NEW_DEALER_TERMS) and credit terms (Update Dealer Credit Terms).
 * PENDING: business licence image (attachment has no dealer owner in DB V11) and who / when verified (audit only).
 */
export function DealerCodeVerificationPage() {
  const { t } = useTranslation('dealer'); const errorMessage = useApiErrorMessage()
  const [page, setPage] = useState(0)
  const [selected, setSelected] = useState<DealerSummaryResponse | null>(null)
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useDealers({ codeStatus: 'TO_VERIFY', sort: 'createdAt', page, size: 20 })
  const columns: DataTableColumn<DealerSummaryResponse>[] = [
    { key: 'code', header: t('verify.columns.tempCode'), cell: row => <span className="font-semibold tabular-nums text-foreground">{row.dealerCode}</span> },
    { key: 'name', header: t('staff.columns.name'), cell: row => <span className="font-semibold text-link">{row.dealerName}</span> },
    { key: 'tax', header: t('verify.taxCode'), cell: row => <span className="tabular-nums">{row.taxCode ?? '-'}</span> },
    { key: 'sales', header: t('staff.columns.sales'), cell: row => row.salesName ?? '-' },
    { key: 'created', header: t('verify.columns.createdAt'), cell: row => <span className="tabular-nums">{formatDate(row.createdAt)}</span> },
    { key: 'status', header: t('staff.columns.status'), cell: row => <DealerStatusBadge status={row.status} /> },
  ]
  return <>
    <PageHeader title={t('verify.title')} description={t('verify.description')} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching} label={t('verify.title')}
      emptyText={t('verify.empty')} onRowClick={setSelected} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
    {selected && <VerifyPanel dealer={selected} onClose={() => setSelected(null)} />}
  </>
}

function VerifyPanel({ dealer, onClose }: { dealer: DealerSummaryResponse; onClose: () => void }) {
  const { t } = useTranslation('dealer'); const { t: tc } = useTranslation()
  const detail = useDealer(dealer.id)
  const branches = useBranches({ dealerId: dealer.id, page: 0, size: 50 })
  const verify = useVerifyDealerCode(dealer.id)
  const [code, setCode] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [banner, setBanner] = useState<string | null>(null)
  const value = code.trim()
  const fieldError = !value ? tc('validation.required', { field: t('verify.officialCode') }) : !OFFICIAL_DEALER_CODE_PATTERN.test(value) ? t('verify.codeRule', { max: OFFICIAL_DEALER_CODE_MAX }) : null
  const data = detail.data
  const submit = () => {
    setShowErrors(true)
    if (fieldError || !data) return
    verify.mutate({ dealerCode: value, version: data.version }, {
      onSuccess: () => { showFeedback({ key: `verify:${dealer.id}`, status: 'success', message: t('verify.done', { from: dealer.dealerCode, to: value }) }); onClose() },
      onError: failure => setBanner(failure instanceof ApiError && failure.code === 'DUPLICATE_RESOURCE' ? t('verify.duplicate', { code: value })
        : failure instanceof ApiError && (failure.code === 'OPTIMISTIC_LOCK' || failure.code === 'DEALER_CODE_VERIFIED') ? t('verify.stale')
          : failure instanceof Error ? failure.message : t('verify.error')),
    })
  }
  return <DetailPanel open onClose={() => { if (!verify.isPending) onClose() }} title={t('verify.panelTitle', { code: dealer.dealerCode })} subtitle={dealer.dealerName}
    form busy={verify.isPending} dirty={code !== ''}
    footer={<div className="flex justify-end gap-3">
      <Button variant="outline" isDisabled={verify.isPending} onPress={onClose}>{tc('close')}</Button>
      <Button variant="primary" isPending={verify.isPending} isDisabled={!data} onPress={submit}>{t('verify.submit')}</Button>
    </div>}>
    {banner && <div className="mb-4"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{banner}</Alert.Description></Alert.Content></Alert></div>}
    <h3 className="mb-2 text-sm font-semibold">{t('verify.entered')}</h3>
    <DescriptionList columns={3}>
      <DescriptionItem label={t('staff.columns.name')}>{data?.dealerName ?? dealer.dealerName}</DescriptionItem>
      <DescriptionItem label={t('verify.taxCode')}><span className="tabular-nums">{data?.taxCode ?? dealer.taxCode ?? '-'}</span></DescriptionItem>
      <DescriptionItem label={t('verify.tempCode')}><span className="tabular-nums">{dealer.dealerCode}</span></DescriptionItem>
      <DescriptionItem label={t('verify.address')} wide>{data?.address ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('verify.contact')}>{data?.contactPerson ?? dealer.contactPerson ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('verify.phone')}><span className="tabular-nums">{data?.phone ?? dealer.phone ?? '-'}</span></DescriptionItem>
      <DescriptionItem label={t('verify.email')}>{data?.email ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('staff.columns.sales')}>{dealer.salesName ?? '-'}</DescriptionItem>
      <DescriptionItem label={t('verify.createdBy')}>{data?.createdBy ?? '-'}<span className="block tabular-nums text-muted-foreground">{formatDate(data?.createdAt ?? dealer.createdAt)}</span></DescriptionItem>
      <DescriptionItem label={t('verify.branches')} wide>{branches.data?.content.length
        ? <ul className="grid gap-1">{branches.data.content.map(branch => <li key={branch.id}><span className="tabular-nums">{branch.branchCode}</span> · {branch.branchName} · {branch.deliveryAddress}</li>)}</ul>
        : t('verify.noBranch')}</DescriptionItem>
    </DescriptionList>
    <p className="mt-3 text-xs text-muted-foreground">{t('verify.licencePending')}</p>
    <div className="mt-5 max-w-sm">
      <TextInput label={t('verify.officialCode')} value={code} isRequired inputMode="numeric" maxLength={OFFICIAL_DEALER_CODE_MAX} error={fieldError} forceError={showErrors} onChange={setCode} />
      <p className="mt-2 text-xs text-muted-foreground">{t('verify.codeHint', { max: OFFICIAL_DEALER_CODE_MAX })}</p>
    </div>
  </DetailPanel>
}
