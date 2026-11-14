import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useGoBack } from '@/hooks/useGoBack'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { formatCurrency } from '@/utils/format'
import { useDealer, useDealerTiers } from '@/domains/dealer/hooks/useDealerAccount'
import { TIER_REASON_MAX } from '@/domains/finance/constants/paymentPolicy'
import { useCreateTierRequest } from '@/domains/finance/hooks/useApprovalRequests'

/**
 * Request a higher tier (UC-SL-12; the use case is still named "Create request update credit"). Active dealer assigned
 * to the Sales and not on the highest tier (GBR-SL-31). Read only: code, name, current tier, credit limit, current debt,
 * available credit. New tier: only higher tiers, each with its limit; the new limit and new available credit are shown.
 * Reason required ≤ 500 (GBR-SL-25). Confirmation MSG-SL-30 → MSG-SL-31 and the request detail (UC-SL-13).
 * Already pending → MSG-SL-32; dealer no longer active → MSG-SL-39; tier no longer higher → MSG-CM-04; failure → MSG-SL-40.
 */
export function TierRequestPage() {
  const { t } = useTranslation('finance'); const { t: tc } = useTranslation(); const navigate = useNavigate(); const goBack = useGoBack()
  const dealerId = Number(useParams().dealerId)
  const dealer = useDealer(dealerId)
  const tiers = useDealerTiers()
  const create = useCreateTierRequest()
  const [tier, setTier] = useState('')
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [dialog, setDialog] = useState<null | 'confirm' | 'discard'>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const back = generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(dealerId) })

  if (dealer.isLoading || tiers.isLoading) return <PageHeader title={t('loading')} back={{ to: back, label: t('detail.back') }} />
  if (!dealer.data || !tiers.data) return <><PageHeader title={t('tier.title')} back={{ to: back, label: t('detail.back') }} /><EmptyState title={t('notFound')} /></>
  const data = dealer.data
  const current = tiers.data.find(item => item.code === data.tierCode)
  const higher = tiers.data.filter(item => item.rank > (current?.rank ?? 0))
  const chosen = higher.find(item => item.code === tier)
  const errors = {
    tier: !tier ? tc('validation.required', { field: t('tier.newTier') }) : null,
    reason: !reason.trim() ? tc('validation.required', { field: t('requests.reason') }) : reason.length > TIER_REASON_MAX ? tc('validation.max', { max: TIER_REASON_MAX }) : null,
  }
  const blocked = data.status !== 'ACTIVE' ? t('requests.notActive', { dealer: data.dealerName, status: data.status }) : !higher.length ? t('tier.highest') : null

  const save = () => create.mutate({ dealerId, tierCode: tier, reason: reason.trim() }, {
    onSuccess: row => {
      showFeedback({ key: `tier:${row.id}`, status: 'success', message: t('tier.sent', { code: row.requestCode }) })
      navigate(generatePath(ROUTES.CREDIT_REQUEST_DETAIL, { requestId: String(row.id) }), { replace: true })
    },
    onError: error => {
      setDialog(null)
      const code = error instanceof ApiError ? error.code : ''
      setBanner(code === 'TIER_REQUEST_PENDING' ? t('tier.pending', { dealer: data.dealerName, code: (error as ApiError).message })
        : code === 'DEALER_NOT_ACTIVE' ? t('requests.notActive', { dealer: data.dealerName, status: (error as ApiError).message })
          : code === 'VALIDATION_FAILED' ? tc('validation.range', { field: t('tier.newTier'), min: current?.code ?? '', max: higher.at(-1)?.code ?? '' })
            : code === 'RESOURCE_NOT_FOUND' || code === 'FORBIDDEN' ? tc('errors.FORBIDDEN') : t('requests.saveError'))
    },
  })

  return <>
    <PageHeader title={t('tier.title')} description={t('tier.description')} back={{ to: back, label: t('detail.back') }} />
    {(banner || blocked) && <div className="mb-5"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{banner ?? blocked}</Alert.Description></Alert.Content></Alert></div>}
    <Section title={t('requests.dealer')}>
      <DescriptionList columns={3}>
        <DescriptionItem label={t('columns.dealer')}>{data.dealerName}<span className="block tabular-nums text-muted-foreground">{data.dealerCode}</span></DescriptionItem>
        <DescriptionItem label={t('tier.current')}>{t('tier.value', { tier: data.tierCode })}</DescriptionItem>
        <DescriptionItem label={t('create.creditLimit')}><span className="tabular-nums">{formatCurrency(data.creditLimit)}</span></DescriptionItem>
        <DescriptionItem label={t('create.currentDebt')}><span className="tabular-nums">{formatCurrency(data.currentDebt)}</span></DescriptionItem>
        <DescriptionItem label={t('tier.available')}><span className={`tabular-nums ${data.availableCredit < 0 ? 'text-danger' : ''}`}>{formatCurrency(data.availableCredit)}</span></DescriptionItem>
      </DescriptionList>
    </Section>
    <Section title={t('tier.request')}>
      <div className="grid gap-5 lg:grid-cols-2">
        <div className="grid content-start gap-4">
          <SelectField label={t('tier.newTier')} value={tier} isRequired isDisabled={!!blocked} placeholder={t('tier.choose')} error={showErrors ? errors.tier : null}
            options={higher.map(item => ({ id: item.code, label: t('tier.option', { tier: item.code, limit: formatCurrency(item.creditLimit) }) }))} onChange={setTier} />
          {chosen && <DescriptionList columns={2}>
            <DescriptionItem label={t('tier.newLimit')}><span className="font-semibold tabular-nums text-foreground">{formatCurrency(chosen.creditLimit)}</span></DescriptionItem>
            <DescriptionItem label={t('tier.newAvailable')}><span className="tabular-nums">{formatCurrency(chosen.creditLimit - data.currentDebt)}</span></DescriptionItem>
          </DescriptionList>}
        </div>
        <TextInput label={t('requests.reason')} value={reason} isRequired multiline maxLength={TIER_REASON_MAX} isDisabled={!!blocked} error={errors.reason} forceError={showErrors} onChange={setReason} />
      </div>
    </Section>
    <div className="form-actions">
      <Button variant="outline" onPress={() => (tier || reason.trim() ? setDialog('discard') : goBack(back))}>{t('form.cancel')}</Button>
      <Button variant="primary" isDisabled={!!blocked} onPress={() => { setShowErrors(true); if (!errors.tier && !errors.reason) setDialog('confirm') }}>{t('requests.send')}</Button>
    </div>
    <ConfirmDialog open={dialog === 'confirm'} title={t('requests.confirmTitle')} busy={create.isPending} confirmLabel={t('requests.send')} cancelLabel={t('form.back')}
      message={t('tier.confirm', { dealer: data.dealerName, current: data.tierCode, next: tier, limit: formatCurrency(chosen?.creditLimit) })} onConfirm={save} onClose={() => setDialog(null)} />
    <ConfirmDialog open={dialog === 'discard'} title={t('form.discardTitle')} tone="danger" message={t('requests.discard')}
      confirmLabel={t('form.discard')} cancelLabel={t('form.keepEditing')} onConfirm={() => goBack(back)} onClose={() => setDialog(null)} />
  </>
}
