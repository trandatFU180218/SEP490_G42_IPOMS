import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { generatePath, useNavigate, useParams } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { DetailPanel } from '@/components/common/DetailPanel'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { DealerSummaryResponse } from '@/types/dealer'
import { formatDate, formatDateTime } from '@/utils/format'
import { DealerStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { OFFICIAL_DEALER_CODE_MAX, OFFICIAL_DEALER_CODE_PATTERN, VERIFIABLE_DEALER_STATUSES, canVerifyDealerCode } from '@/domains/dealer/constants/dealerPolicy'
import { useBranches, useDealer, useDealers, useVerifyDealerCode } from '@/domains/dealer/hooks/useDealerAccount'

/**
 * Verify Dealer Code (AC-14 bản 15; GBR-AC-14), Accountant: dealers still on a provisional "TMP" code, oldest first. The
 * panel shows what the Sales entered (name, tax code, address, contact, phone, email, branches) and takes the official
 * code from the sales software (digits only, ≤ 10, unique). Saving sets the code Verified; orders keep their codes.
 * Not here: discount above the maximum (Director, NEW_DEALER_TERMS) and credit terms (Update Dealer Credit Terms).
 * The panel follows the route (`/dealers/verification/:dealerId`), so the dealer list tag (AC-01 step 7.1) and the detail
 * button (AC-02 step 3.3) open it on that dealer; Cancel or Save returns to this list.
 * PENDING: business licence image (attachment has no dealer owner in DB V11) and who / when verified (audit only).
 */
export function DealerCodeVerificationPage() {
  const { t } = useTranslation('dealer'); const errorMessage = useApiErrorMessage()
  const navigate = useNavigate(); const routeId = Number(useParams().dealerId)
  const selectedId = Number.isInteger(routeId) && routeId > 0 ? routeId : null
  const [page, setPage] = useState(0)
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useDealers({ codeStatus: 'TO_VERIFY', statuses: [...VERIFIABLE_DEALER_STATUSES], sort: 'createdAt', page, size: 20 })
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
      emptyText={t('verify.empty')} onRowClick={row => navigate(generatePath(ROUTES.DEALER_VERIFY, { dealerId: String(row.id) }))} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
    {selectedId && <VerifyPanel key={selectedId} dealerId={selectedId} onClose={() => navigate(ROUTES.DEALER_VERIFICATION)} />}
  </>
}

function VerifyPanel({ dealerId, onClose }: { dealerId: number; onClose: () => void }) {
  const { t } = useTranslation('dealer'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const detail = useDealer(dealerId)
  const branches = useBranches({ dealerId, page: 0, size: 50 })
  const verify = useVerifyDealerCode(dealerId)
  const [code, setCode] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [banner, setBanner] = useState<string | null>(null)
  // UC-AC-14 step 6: MSG-AC-35 before saving; closing it returns to the panel with the code kept.
  const [asking, setAsking] = useState(false)
  const value = code.trim()
  const fieldError = !value ? tc('validation.required', { field: t('verify.officialCode') }) : !OFFICIAL_DEALER_CODE_PATTERN.test(value) ? t('verify.codeRule', { max: OFFICIAL_DEALER_CODE_MAX }) : null
  const data = detail.data
  // Version of the dealer shown when the panel opened: a background refetch must not refresh it (UC-AC-14 Exc 7.3).
  const [openedVersion, setOpenedVersion] = useState<number | null>(null)
  if (data && openedVersion === null) setOpenedVersion(data.version)
  // Opened from a link after the code was verified (or by another Accountant), or for a Rejected dealer: nothing to save.
  const verified = data?.codeStatus === 'VERIFIED'
  const notInForce = !!data && !verified && !canVerifyDealerCode(data)
  const locked = verified || notInForce
  const notice = detail.error ? t('notFound') : verified ? t('verify.alreadyVerified', { code: data.dealerCode })
    : notInForce ? t('verify.notInForce', { code: data.dealerCode }) : banner
  const review = () => {
    setShowErrors(true)
    if (!fieldError && data && !locked) setAsking(true)
  }
  const submit = () => {
    if (fieldError || !data || locked) return
    verify.mutate({ officialCode: value, version: openedVersion ?? data.version }, {
      onSuccess: () => { showFeedback({ key: `verify:${dealerId}`, status: 'success', message: t('verify.done', { from: data.dealerCode, to: value }) }); onClose() },
      onError: failure => {
        setAsking(false)
        // Exc 7.4: rejected by the Director meanwhile → MSG-CM-24 and back to the list (step 2).
        if (failure instanceof ApiError && failure.code === 'DEALER_REJECTED') {
          showFeedback({ key: `verify:${dealerId}:rejected`, status: 'danger', message: errorMessage(failure) })
          onClose()
          return
        }
        // Exc 7.3: changed by another user → MSG-AC-09, reload the dealer and keep the entered code; the next save uses
        // the version just loaded.
        if (failure instanceof ApiError && ['OPTIMISTIC_LOCK', 'STALE_DATA', 'DEALER_CODE_VERIFIED'].includes(failure.code ?? '')) {
          setBanner(t('verify.stale'))
          void detail.refetch().then(reloaded => { if (reloaded.data) setOpenedVersion(reloaded.data.version) })
          return
        }
        setBanner(failure instanceof ApiError && failure.code === 'DUPLICATE_RESOURCE' ? t('verify.duplicate', { code: value })
          : failure instanceof Error ? errorMessage(failure) : t('verify.error'))
      },
    })
  }
  return <DetailPanel open onClose={() => { if (!verify.isPending) onClose() }} title={t('verify.panelTitle', { code: data?.dealerCode ?? '' })} subtitle={data?.dealerName}
    form busy={verify.isPending} dirty={code !== ''}
    footer={<div className="flex justify-end gap-3">
      <Button variant="outline" isDisabled={verify.isPending} onPress={onClose}>{tc('cancel')}</Button>
      <Button variant="primary" isDisabled={!data || locked} onPress={review}>{t('verify.submit')}</Button>
    </div>}>
    <ConfirmDialog open={asking} title={t('verify.confirmTitle')} busy={verify.isPending}
      message={t('verify.confirmQuestion', { old: data?.dealerCode ?? '', new: value, dealer: data?.dealerName ?? '' })}
      confirmLabel={t('verify.submit')} cancelLabel={tc('back')} onConfirm={submit} onClose={() => setAsking(false)} />
    {notice && <div className="mb-4"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{notice}</Alert.Description></Alert.Content></Alert></div>}
    <DetailGroups>
      <DetailGroup title={t('verify.entered')}>
        <DetailRow label={t('staff.columns.name')}>{data?.dealerName}</DetailRow>
        <DetailRow label={t('verify.taxCode')} numeric>{data?.taxCode}</DetailRow>
        <DetailRow label={t('verify.tempCode')} numeric>{data?.dealerCode}</DetailRow>
        {verified && <DetailRow label={t('verify.verifiedBy')}>{data?.verifiedBy ?? '-'}
          <span className="block tabular-nums text-muted-foreground">{data?.verifiedAt ? formatDateTime(data.verifiedAt) : '-'}</span></DetailRow>}
        <DetailRow label={t('verify.address')}>{data?.address}</DetailRow>
        <DetailRow label={t('verify.contact')}>{data?.contactPerson}</DetailRow>
        <DetailRow label={t('verify.phone')} numeric>{data?.phone}</DetailRow>
        <DetailRow label={t('verify.email')}>{data?.email}</DetailRow>
        <DetailRow label={t('staff.columns.sales')}>{data?.salesName ?? '-'}</DetailRow>
        <DetailRow label={t('verify.createdBy')}>{data?.createdBy ?? '-'}<span className="block tabular-nums text-muted-foreground">{formatDate(data?.createdAt)}</span></DetailRow>
      </DetailGroup>
      <DetailGroup title={t('verify.branches')}>
        {branches.data?.content.length
          ? branches.data.content.map(branch => <DetailRow key={branch.id} label={`${branch.branchCode} · ${branch.branchName}`}>{branch.deliveryAddress}</DetailRow>)
          : <DetailRow label={t('verify.branches')}>{t('verify.noBranch')}</DetailRow>}
      </DetailGroup>
    </DetailGroups>
    <p className="mt-3 text-xs text-muted-foreground">{t('verify.licencePending')}</p>
    <div className="mt-5 max-w-sm">
      <TextInput label={t('verify.officialCode')} value={code} isRequired inputMode="numeric" maxLength={OFFICIAL_DEALER_CODE_MAX} error={fieldError} forceError={showErrors} onChange={setCode} />
      <p className="mt-2 text-xs text-muted-foreground">{t('verify.codeHint', { max: OFFICIAL_DEALER_CODE_MAX })}</p>
    </div>
  </DetailPanel>
}
