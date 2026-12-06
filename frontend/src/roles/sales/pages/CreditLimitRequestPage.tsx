import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { creditLimitMax } from '@/constants/creditRules'
import { ROUTES } from '@/constants/routes'
import { useGoBack } from '@/hooks/useGoBack'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { formatCurrency } from '@/utils/format'
import { useDealer } from '@/domains/dealer/hooks/useDealerAccount'
import { creditLimitProposalIssue } from '@/domains/dealer/utils/termsValidation'
import { CREDIT_LIMIT_REASON_MAX } from '@/domains/finance/constants/paymentPolicy'
import { useCreateCreditLimitRequest } from '@/domains/finance/hooks/useApprovalRequests'

/**
 * Create Credit Limit Request (UC-SL-12; tiers are out of v1, decided 10/11). Active dealer assigned to the Sales.
 * Read only: code, name, credit limit, current debt, credit used, available credit. The Sales enters the proposed limit
 * (whole VND, above the current limit, at most MAX_CREDIT_LIMIT) and a reason ≤ 500 (GBR-SL-25); the new available credit is
 * shown. POST /credit-requests {requestType: RAISE_LIMIT}. Already pending → MSG-SL-32 (CREDIT_REQUEST_PENDING); dealer
 * no longer active → MSG-SL-39; failure → MSG-SL-40.
 */
export function CreditLimitRequestPage() {
  const { t } = useTranslation('finance')
  const { t: tc } = useTranslation()
  const navigate = useNavigate()
  const goBack = useGoBack()
  const dealerId = Number(useParams().dealerId)
  const dealer = useDealer(dealerId)
  const create = useCreateCreditLimitRequest()
  const [limit, setLimit] = useState('')
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [dialog, setDialog] = useState<null | 'confirm' | 'discard'>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const back = generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(dealerId) })

  if (dealer.isLoading) return <PageHeader title={t('loading')} back={{ to: back, label: t('detail.back') }} />
  if (!dealer.data)
    return (
      <>
        <PageHeader title={t('creditLimit.title')} back={{ to: back, label: t('detail.back') }} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const data = dealer.data
  const max = creditLimitMax()
  const proposed = /^\d+$/.test(limit) ? Number(limit) : NaN
  const limitIssue = creditLimitProposalIssue(limit, data.creditLimit, max)
  const errors = {
    limit:
      limitIssue === 'range'
        ? t('creditLimit.range', { min: formatCurrency(data.creditLimit), max: formatCurrency(max) })
        : limitIssue
          ? tc(`validation.${limitIssue}`, { field: t('creditLimit.proposed') })
          : null,
    reason: !reason.trim()
      ? tc('validation.required', { field: t('requests.reason') })
      : reason.length > CREDIT_LIMIT_REASON_MAX
        ? tc('validation.max', { max: CREDIT_LIMIT_REASON_MAX })
        : null,
  }
  const blocked = data.status !== 'ACTIVE' ? t('requests.notActive', { dealer: data.dealerName, status: data.status }) : null

  const save = () =>
    create.mutate(
      { requestType: 'RAISE_LIMIT', dealerId, proposedLimit: proposed, reason: reason.trim() },
      {
        onSuccess: row => {
          showFeedback({ key: `credit-limit:${row.id}`, status: 'success', message: t('creditLimit.sent', { code: row.requestCode }) })
          navigate(generatePath(ROUTES.CREDIT_REQUEST_DETAIL, { requestId: String(row.id) }), { replace: true })
        },
        onError: error => {
          setDialog(null)
          const code = error instanceof ApiError ? error.code : ''
          setBanner(
            code === 'CREDIT_REQUEST_PENDING'
              ? t('creditLimit.pending', { dealer: data.dealerName, code: (error as ApiError).message })
              : code === 'DEALER_NOT_ACTIVE'
                ? t('requests.notActive', { dealer: data.dealerName, status: (error as ApiError).message })
                : code === 'VALIDATION_FAILED'
                  ? t('creditLimit.range', { min: formatCurrency(data.creditLimit), max: formatCurrency(max) })
                  : code === 'RESOURCE_NOT_FOUND' || code === 'FORBIDDEN'
                    ? tc('errors.FORBIDDEN')
                    : t('requests.saveError'),
          )
        },
      },
    )

  return (
    <>
      <PageHeader title={t('creditLimit.title')} description={t('creditLimit.description')} back={{ to: back, label: t('detail.back') }} />
      {(banner || blocked) && (
        <div className="mb-5">
          <Alert status="danger">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{banner ?? blocked}</Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      <Section title={t('requests.dealer')}>
        <DescriptionList columns={3}>
          <DescriptionItem label={t('columns.dealer')}>
            {data.dealerName}
            <span className="block tabular-nums text-muted-foreground">{data.dealerCode}</span>
          </DescriptionItem>
          <DescriptionItem label={t('create.creditLimit')}>
            <span className="tabular-nums">{formatCurrency(data.creditLimit)}</span>
          </DescriptionItem>
          <DescriptionItem label={t('create.currentDebt')}>
            <span className="tabular-nums">{formatCurrency(data.currentDebt)}</span>
          </DescriptionItem>
          <DescriptionItem label={t('creditLimit.creditUsed')}>
            <span className="tabular-nums">{formatCurrency(data.creditUsed)}</span>
          </DescriptionItem>
          <DescriptionItem label={t('creditLimit.available')}>
            <span className={`tabular-nums ${data.availableCredit < 0 ? 'text-danger' : ''}`}>{formatCurrency(data.availableCredit)}</span>
          </DescriptionItem>
        </DescriptionList>
      </Section>
      <Section title={t('creditLimit.request')}>
        <div className="grid gap-5 lg:grid-cols-2">
          <div className="grid content-start gap-4">
            <TextInput
              label={t('creditLimit.proposed')}
              value={limit}
              isRequired
              inputMode="numeric"
              maxLength={15}
              isDisabled={!!blocked}
              error={errors.limit}
              forceError={showErrors}
              onChange={value => setLimit(value.replace(/[^\d]/g, ''))}
            />
            {Number.isFinite(proposed) && !errors.limit && (
              <DescriptionList columns={2}>
                <DescriptionItem label={t('creditLimit.proposedValue')}>
                  <span className="font-semibold tabular-nums text-foreground">{formatCurrency(proposed)}</span>
                </DescriptionItem>
                <DescriptionItem label={t('creditLimit.newAvailable')}>
                  <span className="tabular-nums">{formatCurrency(proposed - data.creditUsed)}</span>
                </DescriptionItem>
              </DescriptionList>
            )}
          </div>
          <TextInput
            label={t('requests.reason')}
            value={reason}
            isRequired
            multiline
            maxLength={CREDIT_LIMIT_REASON_MAX}
            isDisabled={!!blocked}
            error={errors.reason}
            forceError={showErrors}
            onChange={setReason}
          />
        </div>
      </Section>
      <div className="form-actions">
        <Button variant="outline" onPress={() => (limit || reason.trim() ? setDialog('discard') : goBack(back))}>
          {t('form.cancel')}
        </Button>
        <Button
          variant="primary"
          isDisabled={!!blocked}
          onPress={() => {
            setShowErrors(true)
            if (!errors.limit && !errors.reason) setDialog('confirm')
          }}
        >
          {t('requests.send')}
        </Button>
      </div>
      <ConfirmDialog
        open={dialog === 'confirm'}
        title={t('requests.confirmTitle')}
        busy={create.isPending}
        confirmLabel={t('requests.send')}
        cancelLabel={t('form.back')}
        message={t('creditLimit.confirm', {
          dealer: data.dealerName,
          current: formatCurrency(data.creditLimit),
          next: formatCurrency(proposed),
        })}
        onConfirm={save}
        onClose={() => setDialog(null)}
      />
      <ConfirmDialog
        open={dialog === 'discard'}
        title={t('form.discardTitle')}
        tone="danger"
        message={t('requests.discard')}
        confirmLabel={t('form.discard')}
        cancelLabel={t('form.keepEditing')}
        onConfirm={() => goBack(back)}
        onClose={() => setDialog(null)}
      />
    </>
  )
}
