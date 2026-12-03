import { UserAvatar } from '@/components/common/UserAvatar'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { useState, type FormEvent } from 'react'
import { Button, FieldError, Input, Label, Spinner, TextField } from '@heroui/react'
import { Save, ShieldCheck } from 'lucide-react'
import { useBeforeUnload, useBlocker } from 'react-router'
import { useTranslation } from 'react-i18next'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { EmptyState } from '@/components/common/EmptyState'
import { AccountLoadingState } from '@/domains/auth/components/AccountLoadingState'
import { PageHeader } from '@/components/common/PageHeader'
import { AppModal } from '@/components/common/AppModal'
import { useAuth } from '@/hooks/useAuth'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { ProfileChanges } from '@/types/profile'
import { AuthPasswordField } from '@/domains/auth/components/AuthFlowShared'
import { usePersonalProfile } from '@/domains/auth/hooks/usePersonalProfile'

type Section = 'profile' | 'security' | 'preferences'
export function AccountPage() {
  const { t } = useTranslation('profile')
  const { user } = useAuth()
  const message = useApiErrorMessage()
  const profile = usePersonalProfile()
  const data = profile.data
  const [section, setSection] = useState<Section>('profile')
  const [draft, setDraft] = useState<ProfileChanges | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [success, setSuccess] = useState('')
  const [nextSection, setNextSection] = useState<Section | null>(null)
  const [cancelEdit, setCancelEdit] = useState(false)
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [confirm, setConfirm] = useState('')
  // UC-AU-05 (GBR-AU-02): only the phone number can be changed; everything else is read only.
  const dirty = !!draft && !!data && draft.phone !== data.phone
  const dealerAccount = !!user?.roles.some(role => role === 'DEALER' || role === 'BRANCH')
  const unsaved = dirty || !!current || !!next || !!confirm
  const blocker = useBlocker(unsaved)
  useBeforeUnload(event => {
    if (unsaved) {
      event.preventDefault()
      event.returnValue = ''
    }
  })

  function resetForm() {
    setDraft(null)
    setErrors({})
    setCurrent('')
    setNext('')
    setConfirm('')
    profile.save.reset()
    profile.password.reset()
  }
  function switchSection(value: Section) {
    if (value === section) return
    if (unsaved) {
      setNextSection(value)
      return
    }
    resetForm()
    setSuccess('')
    setSection(value)
  }
  function save(event: FormEvent) {
    event.preventDefault()
    if (!draft || profile.save.isPending) return
    const invalid: Record<string, string> = {}
    if (!/^0[0-9]{9}$/.test(draft.phone)) invalid.phone = message(Object.assign(new Error(), { code: 'PROFILE_PHONE' }))
    setErrors(invalid)
    if (Object.keys(invalid).length) return
    profile.save.mutate(draft, {
      onSuccess: () => {
        setDraft(null)
        setSuccess(t('saved'))
      },
    })
  }
  function changePassword(event: FormEvent) {
    event.preventDefault()
    if (profile.password.isPending) return
    const invalid: Record<string, string> = {}
    if (!current) invalid.current = message(Object.assign(new Error(), { code: 'PROFILE_PASSWORD_CURRENT' }))
    if (next.length < 8 || next.length > 64 || !/[A-Za-z]/.test(next) || !/[0-9]/.test(next) || next === current)
      invalid.next = message(Object.assign(new Error(), { code: 'PROFILE_PASSWORD_RULE' }))
    if (confirm !== next) invalid.confirm = t('mismatch')
    setErrors(invalid)
    if (Object.keys(invalid).length) return
    profile.password.mutate(
      { current, next },
      {
        onSuccess: () => {
          setCurrent('')
          setNext('')
          setConfirm('')
          setSuccess(t('passwordSuccess'))
        },
      },
    )
  }
  const sections = [{ id: 'profile' }, { id: 'security' }, { id: 'preferences' }] as const
  return (
    <>
      <PageHeader title={t('title')} description={t('description')} />
      <div className="grid items-start gap-6 lg:grid-cols-[240px_minmax(0,1fr)]">
        <aside className="section-panel p-4 lg:sticky lg:top-8">
          <div className="mb-5 flex items-center gap-3 border-b border-border pb-6">
            <UserAvatar className="size-11" size={24} />
            <div className="min-w-0">
              <p className="truncate text-sm font-medium">{data?.fullName || user?.fullName || user?.username}</p>
              <p className="mt-1 text-xs text-muted-foreground">{dealerAccount ? t('external') : t('internal')}</p>
            </div>
          </div>
          <nav aria-label={t('title')} className="grid grid-cols-3 gap-1 lg:flex lg:flex-col">
            {sections.map(({ id }) => (
              <Button
                key={id}
                variant="ghost"
                aria-pressed={section === id}
                className={`h-auto min-h-11 min-w-0 flex-col gap-1 whitespace-normal px-1 py-2 text-center text-xs lg:w-full lg:flex-row lg:justify-start lg:gap-2 lg:px-3 lg:text-sm ${section === id ? 'relative bg-ice font-medium text-brand hover:bg-ice' : 'text-muted-foreground'}`}
                onPress={() => switchSection(id)}
              >
                {t(id)}
              </Button>
            ))}
          </nav>
        </aside>
        <section className="section-panel min-w-0 p-5 sm:p-6" aria-label={t(section)}>
          <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
            <h2 className="text-xl">{t(section)}</h2>
            {section === 'profile' && !draft && data && (
              <Button
                variant="outline"
                onPress={() => {
                  setDraft({ phone: data.phone, version: data.version })
                  setSuccess('')
                }}
              >
                {t('edit')}
              </Button>
            )}
          </div>
          {success && (
            <FeedbackNotice status="success" message={success} eventKey={`${profile.save.submittedAt}:${profile.password.submittedAt}`} />
          )}
          {section === 'preferences' ? (
            <>
              <div className="flex flex-wrap items-center justify-between gap-6 border-b border-border py-6">
                <div>
                  <h3 className="text-sm">{t('language')}</h3>
                  <p className="mt-2 max-w-md text-sm leading-6 text-muted-foreground">{t('languageHelp')}</p>
                </div>
                <LanguageSwitcher />
              </div>
            </>
          ) : profile.isLoading ? (
            <AccountLoadingState />
          ) : profile.error ? (
            <FeedbackNotice status="danger" message={message(profile.error)} eventKey={profile.errorUpdatedAt} />
          ) : !data ? (
            <EmptyState appearance="plain" title={t('emptyTitle')} description={t('emptyDescription')} />
          ) : section === 'security' ? (
            <form onSubmit={changePassword} className="max-w-2xl space-y-6" noValidate>
              <p className="text-sm leading-6 text-muted-foreground">{t('passwordHint')}</p>
              <AuthPasswordField
                id="current-password"
                label={t('currentPassword')}
                autoComplete="current-password"
                value={current}
                maxLength={100}
                disabled={profile.password.isPending}
                onChange={e => {
                  setCurrent(e.target.value)
                  setSuccess('')
                  setErrors(v => ({ ...v, current: '' }))
                  profile.password.reset()
                }}
                error={errors.current}
              />
              <AuthPasswordField
                id="new-password"
                label={t('newPassword')}
                autoComplete="new-password"
                value={next}
                maxLength={64}
                disabled={profile.password.isPending}
                onChange={e => {
                  setNext(e.target.value)
                  setSuccess('')
                  setErrors(v => ({ ...v, next: '' }))
                  profile.password.reset()
                }}
                error={errors.next}
              />
              <AuthPasswordField
                id="confirm-password"
                label={t('confirmPassword')}
                autoComplete="new-password"
                value={confirm}
                maxLength={64}
                disabled={profile.password.isPending}
                onChange={e => {
                  setConfirm(e.target.value)
                  setSuccess('')
                  setErrors(v => ({ ...v, confirm: '' }))
                  profile.password.reset()
                }}
                error={errors.confirm}
              />
              {profile.password.error && (
                <FeedbackNotice status="danger" message={message(profile.password.error)} eventKey={profile.password.submittedAt} />
              )}
              <Button type="submit" variant="primary" isPending={profile.password.isPending}>
                {profile.password.isPending ? <Spinner size="sm" color="current" /> : <ShieldCheck size={17} />}
                {profile.password.isPending ? t('changingPassword') : t('changePassword')}
              </Button>
              <p className="text-xs leading-6 text-muted-foreground">{t('passwordNote')}</p>
            </form>
          ) : (
            data && (
              <form onSubmit={save} noValidate>
                <div className="grid gap-4 sm:grid-cols-2">
                  <TextField isInvalid={!!errors.phone} validationBehavior="aria">
                    <Label htmlFor="profile-phone">{t('phone')}</Label>
                    <Input
                      id="profile-phone"
                      value={draft?.phone ?? data.phone}
                      readOnly={!draft}
                      disabled={profile.save.isPending}
                      maxLength={10}
                      inputMode="tel"
                      autoComplete="tel"
                      onChange={e => {
                        setDraft(d => d && { ...d, phone: e.target.value })
                        setErrors(v => ({ ...v, phone: '' }))
                        profile.save.reset()
                        setSuccess('')
                      }}
                    />
                    <FieldError>{errors.phone}</FieldError>
                  </TextField>
                </div>
                {profile.save.error && (
                  <FeedbackNotice status="danger" message={message(profile.save.error)} eventKey={profile.save.submittedAt} />
                )}
                {draft && (
                  <div className="mt-6 flex justify-end gap-3">
                    <Button
                      variant="outline"
                      isDisabled={profile.save.isPending}
                      onPress={() => {
                        if (dirty) setCancelEdit(true)
                        else setDraft(null)
                      }}
                    >
                      {t('cancel')}
                    </Button>
                    <Button type="submit" variant="primary" isDisabled={!dirty} isPending={profile.save.isPending}>
                      {profile.save.isPending ? <Spinner size="sm" color="current" /> : <Save size={16} />}
                      {profile.save.isPending ? t('saving') : t('save')}
                    </Button>
                  </div>
                )}
                <div className="mt-6 border-t border-border pt-6">
                  <h3 className="text-sm">{t('identity')}</h3>
                  <p className="mt-2 text-xs leading-6 text-muted-foreground">{t('locked')}</p>
                  <dl className="mt-5 grid gap-x-10 gap-y-7 sm:grid-cols-2">
                    {[
                      [t('name'), data.fullName],
                      [t('username'), data.username],
                      [t('email'), data.email],
                      [t('role'), data.roles.map(role => t(`navigation:roles.${role}`, { defaultValue: role })).join(' · ')],
                      ...(dealerAccount
                        ? [
                            [t('organization'), data.organizationName],
                            [t('organizationCode'), data.organizationCode],
                            [t('organizationAddress'), data.organizationAddress],
                          ]
                        : [
                            [t('employeeCode'), data.employeeCode],
                            [
                              t('department'),
                              data.department ? t(`admin:departments.${data.department}`, { defaultValue: data.department }) : '',
                            ],
                          ]),
                    ].map(([label, value]) => (
                      <div key={String(label)}>
                        <dt className="text-xs text-muted-foreground">{label}</dt>
                        <dd className="mt-1 break-words text-sm font-medium">{value || t('notProvided')}</dd>
                      </div>
                    ))}
                  </dl>
                  <p className="mt-7 text-xs leading-6 text-muted-foreground">{dealerAccount ? t('dealerNote') : t('scopeNote')}</p>
                </div>
              </form>
            )
          )}
        </section>
      </div>
      <AppModal
        open={blocker.state === 'blocked' || !!nextSection || cancelEdit}
        onClose={() => {
          if (blocker.state === 'blocked') blocker.reset()
          setNextSection(null)
          setCancelEdit(false)
        }}
        title={t('discard')}
      >
        <p className="text-sm text-muted-foreground">{t('discardHelp')}</p>
        <div className="mt-6 flex justify-end gap-3">
          <Button
            variant="outline"
            onPress={() => {
              if (blocker.state === 'blocked') blocker.reset()
              setNextSection(null)
              setCancelEdit(false)
            }}
          >
            {t('cancel')}
          </Button>
          <Button
            variant="primary"
            onPress={() => {
              resetForm()
              if (nextSection) setSection(nextSection)
              setNextSection(null)
              setCancelEdit(false)
              if (blocker.state === 'blocked') blocker.proceed()
            }}
          >
            {t('discardConfirm')}
          </Button>
        </div>
      </AppModal>
    </>
  )
}
