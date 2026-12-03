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
import { ROUTES } from '@/constants/routes'
import { useGoBack } from '@/hooks/useGoBack'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { formatPercent } from '@/utils/format'
import { useDealer } from '@/domains/dealer/hooks/useDealerAccount'
import { discountRequestIssue, parseDiscountPercent } from '@/domains/dealer/utils/termsValidation'
import { DISCOUNT_REASON_MAX } from '@/domains/finance/constants/paymentPolicy'
import { useCreateDiscountRequest } from '@/domains/finance/hooks/useApprovalRequests'

/**
 * Request a new default discount (UC-SL-14) for an Active dealer assigned to the Sales (GBR-SL-32). Read only: code, name,
 * current default discount and the permitted maximum. New discount 0–100 (MSG-CM-04), different from the current one
 * (MSG-SL-33); above the maximum only warns (MSG-SL-37), the Director sees it. Reason required. Confirmation MSG-SL-34 →
 * MSG-SL-35 and the request detail (UC-SL-15). Pending → MSG-SL-36; not active → MSG-SL-39; failure → MSG-SL-40.
 * The new discount applies only to orders submitted after the Director approves it.
 */
export function DiscountRequestPage() {
  const { t } = useTranslation('finance')
  const { t: tc } = useTranslation()
  const navigate = useNavigate()
  const goBack = useGoBack()
  const dealerId = Number(useParams().dealerId)
  const dealer = useDealer(dealerId)
  const create = useCreateDiscountRequest()
  const [value, setValue] = useState('')
  const [reason, setReason] = useState('')
  const [showErrors, setShowErrors] = useState(false)
  const [dialog, setDialog] = useState<null | 'confirm' | 'discard'>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const back = generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(dealerId) })

  if (dealer.isLoading) return <PageHeader title={t('loading')} back={{ to: back, label: t('detail.back') }} />
  if (!dealer.data)
    return (
      <>
        <PageHeader title={t('discount.title')} back={{ to: back, label: t('detail.back') }} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const data = dealer.data
  const max = data.maxDiscountPercent
  const number = parseDiscountPercent(value)
  const valueIssue = discountRequestIssue(value, data.discountPercent)
  const errors = {
    value:
      valueIssue === 'same'
        ? t('discount.same')
        : valueIssue
          ? tc(`validation.${valueIssue.key}`, { field: t('discount.newValue'), ...valueIssue.values })
          : null,
    reason: !reason.trim()
      ? tc('validation.required', { field: t('requests.reason') })
      : reason.length > DISCOUNT_REASON_MAX
        ? tc('validation.max', { max: DISCOUNT_REASON_MAX })
        : null,
  }
  const blocked = data.status !== 'ACTIVE' ? t('requests.notActive', { dealer: data.dealerName, status: data.status }) : null

  const save = () =>
    create.mutate(
      { dealerId, discountPercent: number, reason: reason.trim() },
      {
        onSuccess: row => {
          showFeedback({ key: `discount:${row.id}`, status: 'success', message: t('discount.sent', { code: row.requestCode }) })
          navigate(generatePath(ROUTES.DISCOUNT_REQUEST_DETAIL, { requestId: String(row.id) }), { replace: true })
        },
        onError: error => {
          setDialog(null)
          const code = error instanceof ApiError ? error.code : ''
          setBanner(
            code === 'DISCOUNT_REQUEST_PENDING'
              ? t('discount.pending', { dealer: data.dealerName, code: (error as ApiError).message })
              : code === 'DEALER_NOT_ACTIVE'
                ? t('requests.notActive', { dealer: data.dealerName, status: (error as ApiError).message })
                : code === 'RESOURCE_NOT_FOUND' || code === 'FORBIDDEN'
                  ? tc('errors.FORBIDDEN')
                  : t('requests.saveError'),
          )
        },
      },
    )

  return (
    <>
      <PageHeader title={t('discount.title')} description={t('discount.description')} back={{ to: back, label: t('detail.back') }} />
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
          <DescriptionItem label={t('discount.current')}>
            <span className="tabular-nums">{formatPercent(data.discountPercent, 2)}</span>
          </DescriptionItem>
          <DescriptionItem label={t('discount.max')}>
            <span className="tabular-nums">{formatPercent(max, 2)}</span>
          </DescriptionItem>
        </DescriptionList>
      </Section>
      <Section title={t('discount.request')}>
        <div className="grid gap-5 lg:grid-cols-2">
          <div className="grid content-start gap-3">
            <TextInput
              label={t('discount.newValue')}
              value={value}
              isRequired
              inputMode="decimal"
              maxLength={6}
              isDisabled={!!blocked}
              placeholder="0 - 100"
              error={errors.value}
              forceError={showErrors}
              onChange={setValue}
            />
            {!errors.value && number > max && (
              <Alert status="warning">
                <Alert.Indicator />
                <Alert.Content>
                  <Alert.Description>{t('discount.overMax', { max: formatPercent(max, 2) })}</Alert.Description>
                </Alert.Content>
              </Alert>
            )}
          </div>
          <TextInput
            label={t('requests.reason')}
            value={reason}
            isRequired
            multiline
            maxLength={DISCOUNT_REASON_MAX}
            isDisabled={!!blocked}
            error={errors.reason}
            forceError={showErrors}
            onChange={setReason}
          />
        </div>
        <p className="mt-4 text-sm text-muted-foreground">{t('discount.note')}</p>
      </Section>
      <div className="form-actions">
        <Button variant="outline" onPress={() => (value || reason.trim() ? setDialog('discard') : goBack(back))}>
          {t('form.cancel')}
        </Button>
        <Button
          variant="primary"
          isDisabled={!!blocked}
          onPress={() => {
            setShowErrors(true)
            if (!errors.value && !errors.reason) setDialog('confirm')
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
        message={t('discount.confirm', {
          dealer: data.dealerName,
          current: formatPercent(data.discountPercent, 2),
          next: formatPercent(number, 2),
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
