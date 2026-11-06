import { useRef, useState, type FormEvent } from 'react'
import { Alert, Button, FieldError, Input, Label, Spinner, TextField } from '@heroui/react'
import { Camera, Check, Globe, LockKeyhole, Save, ShieldCheck, UserRound } from 'lucide-react'
import { useBeforeUnload, useBlocker } from 'react-router'
import { useTranslation } from 'react-i18next'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { EmptyState } from '@/components/common/EmptyState'
import { PalettePicker } from '../components/PalettePicker'
import { AccountLoadingState } from '../components/AccountLoadingState'
import { PageHeader } from '@/components/common/PageHeader'
import { AppModal } from '@/components/common/AppModal'
import { IS_MOCK_MODE } from '@/constants/config'
import { useAuth } from '@/hooks/useAuth'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { ProfileChanges } from '@/types/profile'
import { AuthPasswordField } from '../components/AuthFlowShared'
import { usePersonalProfile } from '../hooks/usePersonalProfile'

type Section = 'profile' | 'security' | 'preferences'
export function AccountPage() {
  const { t } = useTranslation('profile'); const { user } = useAuth(); const message = useApiErrorMessage()
  const profile = usePersonalProfile(); const data = profile.data
  const [section, setSection] = useState<Section>('profile')
  const [draft, setDraft] = useState<ProfileChanges | null>(null)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [success, setSuccess] = useState('')
  const [nextSection, setNextSection] = useState<Section | null>(null)
  const [cancelEdit, setCancelEdit] = useState(false)
  const [current, setCurrent] = useState(''); const [next, setNext] = useState(''); const [confirm, setConfirm] = useState('')
  const fileRef = useRef<HTMLInputElement>(null)
  const dirty = !!draft && !!data && (draft.fullName !== data.fullName || draft.phone !== data.phone || draft.avatarUrl !== data.avatarUrl)
  const unsaved = dirty || !!current || !!next || !!confirm
  const blocker = useBlocker(unsaved)
  useBeforeUnload(event => { if (unsaved) { event.preventDefault(); event.returnValue = '' } })


  function resetForm() { setDraft(null); setErrors({}); setCurrent(''); setNext(''); setConfirm(''); profile.save.reset(); profile.password.reset() }
  function switchSection(value: Section) {
    if (value === section) return
    if (unsaved) { setNextSection(value); return }
    resetForm(); setSuccess(''); setSection(value)
  }
  function save(event: FormEvent) {
    event.preventDefault(); if (!draft || profile.save.isPending) return
    const invalid: Record<string, string> = {}
    if (!draft.fullName.trim() || draft.fullName.trim().length > 100) invalid.name = t('name') + ': ' + message(Object.assign(new Error(), { code: 'PROFILE_NAME' }))
    if (draft.phone && !/^0[0-9]{9}$/.test(draft.phone)) invalid.phone = message(Object.assign(new Error(), { code: 'PROFILE_PHONE' }))
    setErrors(invalid); if (Object.keys(invalid).length) return
    profile.save.mutate(draft, { onSuccess: () => { setDraft(null); setSuccess(t('saved')) } })
  }
  async function upload(file?: File) {
    if (!file || !draft) return
    const invalid = () => setErrors(e => ({ ...e, avatar: message(Object.assign(new Error(), { code: 'PROFILE_AVATAR' })) }))
    if (!['image/jpeg', 'image/png'].includes(file.type) || file.size >= 2 * 1024 * 1024) { invalid(); return }
    try {
      const bitmap = await createImageBitmap(file); bitmap.close()
      const value = await new Promise<string>((resolve, reject) => { const reader = new FileReader(); reader.onload = () => resolve(String(reader.result)); reader.onerror = reject; reader.readAsDataURL(file) })
      setDraft(d => d ? { ...d, avatarUrl: value } : null); setErrors(e => ({ ...e, avatar: '' }))
    } catch { invalid() }
  }
  function changePassword(event: FormEvent) {
    event.preventDefault(); if (profile.password.isPending) return
    const invalid: Record<string, string> = {}
    if (!current) invalid.current = message(Object.assign(new Error(), { code: 'PROFILE_PASSWORD_CURRENT' }))
    if (next.length < 8 || next.length > 64 || !/[A-Za-z]/.test(next) || !/[0-9]/.test(next) || next === current) invalid.next = message(Object.assign(new Error(), { code: 'PROFILE_PASSWORD_RULE' }))
    if (confirm !== next) invalid.confirm = t('mismatch')
    setErrors(invalid); if (Object.keys(invalid).length) return
    profile.password.mutate({ current, next }, { onSuccess: () => { setCurrent(''); setNext(''); setConfirm(''); setSuccess(t('passwordSuccess')) } })
  }
  const locked = !IS_MOCK_MODE || profile.save.isPending
  const avatar = draft?.avatarUrl ?? data?.avatarUrl
  const sections = [{ id: 'profile', icon: UserRound }, { id: 'security', icon: LockKeyhole }, { id: 'preferences', icon: Globe }] as const
  return <>
    <PageHeader title={t('title')} description={t('description')} />
    {!IS_MOCK_MODE && <Alert status="accent" className="mb-6"><Alert.Indicator /><Alert.Content><Alert.Description>{t('unavailable')}</Alert.Description></Alert.Content></Alert>}
    <div className="grid items-start gap-8 lg:grid-cols-[220px_minmax(0,1fr)] lg:gap-12 2xl:gap-16">
      <aside className="lg:sticky lg:top-24">
        <div className="mb-5 flex items-center gap-3 border-b border-border pb-6"><span className="flex size-11 shrink-0 items-center justify-center rounded-md bg-ice text-primary"><UserRound size={21} /></span><div className="min-w-0"><p className="truncate text-sm font-semibold">{data?.fullName || user?.fullName || user?.username}</p><p className="mt-1 text-xs text-muted-foreground">{t(user?.roles.includes('DEALER') ? 'external' : 'internal')}</p></div></div>
        <nav aria-label={t('title')} className="flex flex-wrap gap-2 lg:flex-col lg:gap-1">{sections.map(({ id, icon: Icon }) => <Button key={id} variant="ghost" aria-pressed={section === id} className={`justify-start lg:w-full ${section === id ? 'relative bg-primary font-semibold text-primary-foreground hover:bg-primary before:absolute before:inset-y-2 before:left-0 before:w-0.5 before:bg-highlight' : 'text-muted-foreground'}`} onPress={() => switchSection(id)}><Icon size={17} />{t(id)}</Button>)}</nav>
      </aside>
      <section className="min-w-0 border-t border-border pt-7 lg:border-t-0 lg:border-l lg:pl-10 lg:pt-0 2xl:pl-12" aria-label={t(section)}>
        <div className="mb-8 flex flex-wrap items-center justify-between gap-4"><h2 className="text-xl">{t(section)}</h2>{section === 'profile' && !draft && data && <Button variant="outline" isDisabled={!IS_MOCK_MODE} onPress={() => { setDraft({ fullName: data.fullName, phone: data.phone, avatarUrl: data.avatarUrl, version: data.version }); setSuccess('') }}>{t('edit')}</Button>}</div>
        {success && <Alert status="success" className="mb-5" role="status"><Check size={17} /><Alert.Content><Alert.Description>{success}</Alert.Description></Alert.Content></Alert>}
        {section === 'preferences' ? <><div className="flex flex-wrap items-center justify-between gap-6 border-b border-border py-6"><div><h3 className="text-sm">{t('language')}</h3><p className="mt-2 max-w-md text-sm leading-6 text-muted-foreground">{t('languageHelp')}</p></div><LanguageSwitcher /></div><PalettePicker /></> : profile.isLoading ? <AccountLoadingState /> : profile.error ? <Alert status="danger" role="alert"><Alert.Indicator /><Alert.Content><Alert.Description>{message(profile.error)}</Alert.Description><Button className="mt-4" variant="outline" isPending={profile.isFetching} onPress={() => { void profile.refetch() }}>{t('retry')}</Button></Alert.Content></Alert> : !data ? <EmptyState appearance="plain" title={t('emptyTitle')} description={t('emptyDescription')} action={<Button variant="outline" onPress={() => { void profile.refetch() }}>{t('retry')}</Button>} /> : section === 'security' ? <form onSubmit={changePassword} className="max-w-2xl space-y-6" noValidate>
          <p className="text-sm leading-6 text-muted-foreground">{t('passwordHint')}</p>
          <AuthPasswordField id="current-password" label={t('currentPassword')} autoComplete="current-password" value={current} maxLength={100} disabled={!IS_MOCK_MODE || profile.password.isPending} onChange={e => { setCurrent(e.target.value); setSuccess(''); setErrors(v => ({ ...v, current: '' })); profile.password.reset() }} error={errors.current} />
          <AuthPasswordField id="new-password" label={t('newPassword')} autoComplete="new-password" value={next} maxLength={64} disabled={!IS_MOCK_MODE || profile.password.isPending} onChange={e => { setNext(e.target.value); setSuccess(''); setErrors(v => ({ ...v, next: '' })); profile.password.reset() }} error={errors.next} />
          <AuthPasswordField id="confirm-password" label={t('confirmPassword')} autoComplete="new-password" value={confirm} maxLength={64} disabled={!IS_MOCK_MODE || profile.password.isPending} onChange={e => { setConfirm(e.target.value); setSuccess(''); setErrors(v => ({ ...v, confirm: '' })); profile.password.reset() }} error={errors.confirm} />
          {profile.password.error && <p role="alert" className="text-sm text-destructive">{message(profile.password.error)}</p>}
          <Button type="submit" variant="primary" isDisabled={!IS_MOCK_MODE} isPending={profile.password.isPending}>{profile.password.isPending ? <Spinner size="sm" color="current" /> : <ShieldCheck size={17} />}{t(profile.password.isPending ? 'changingPassword' : 'changePassword')}</Button>
          <p className="text-xs leading-6 text-muted-foreground">{t('passwordNote')}</p>
        </form> : data && <form onSubmit={save} noValidate>
          <div className="mb-10 flex flex-wrap items-center gap-6"><div className="flex size-20 items-center justify-center overflow-hidden rounded-md border border-border bg-ice">{avatar ? <img src={avatar} alt={t('avatar')} className="size-full object-cover" /> : <UserRound size={32} className="text-steel" />}</div><div><p className="text-sm font-medium">{t('avatar')}</p><p className="mt-1 text-xs text-muted-foreground">{t('avatarHelp')}</p>{draft && <div className="mt-3 flex gap-2"><Button variant="outline" size="sm" isDisabled={locked} onPress={() => fileRef.current?.click()}><Camera size={15} />{t('chooseAvatar')}</Button>{draft.avatarUrl && <Button size="sm" variant="ghost" isDisabled={locked} onPress={() => setDraft(d => d && { ...d, avatarUrl: '' })}>{t('removeAvatar')}</Button>}</div>}<input ref={fileRef} type="file" className="hidden" accept="image/jpeg,image/png" aria-label={t('chooseAvatar')} onChange={e => { void upload(e.target.files?.[0]); e.target.value = '' }} />{errors.avatar && <p role="alert" className="mt-2 text-xs text-destructive">{errors.avatar}</p>}</div></div>
          <div className="grid gap-x-10 gap-y-7 sm:grid-cols-2">{(['name', 'phone'] as const).map(field => <TextField key={field} isInvalid={!!errors[field]} validationBehavior="aria"><Label htmlFor={`profile-${field}`}>{t(field)}</Label><Input id={`profile-${field}`} value={field === 'name' ? draft?.fullName ?? data.fullName : draft?.phone ?? data.phone} readOnly={!draft} disabled={profile.save.isPending} maxLength={field === 'name' ? 100 : 10} inputMode={field === 'phone' ? 'tel' : 'text'} autoComplete={field === 'name' ? 'name' : 'tel'} onChange={e => { setDraft(d => d && { ...d, [field === 'name' ? 'fullName' : 'phone']: e.target.value }); setErrors(v => ({ ...v, [field]: '' })); profile.save.reset(); setSuccess('') }} /><FieldError>{errors[field]}</FieldError></TextField>)}</div>
          {profile.save.error && <div role="alert" className="mt-4 text-sm text-destructive">{message(profile.save.error)}{(profile.save.error as Error & { code?: string }).code === 'PROFILE_CONFLICT' && <Button variant="ghost" onPress={() => { setDraft(null); profile.save.reset(); void profile.refetch() }}>{t('retry')}</Button>}</div>}
          {draft && <div className="mt-6 flex justify-end gap-3"><Button variant="outline" isDisabled={profile.save.isPending} onPress={() => { if (dirty) setCancelEdit(true); else setDraft(null) }}>{t('cancel')}</Button><Button type="submit" variant="primary" isDisabled={!dirty} isPending={profile.save.isPending}>{profile.save.isPending ? <Spinner size="sm" color="current" /> : <Save size={16} />}{t(profile.save.isPending ? 'saving' : 'save')}</Button></div>}
          <div className="mt-10 border-t border-border pt-8"><h3 className="text-sm">{t('identity')}</h3><p className="mt-2 text-xs leading-6 text-muted-foreground">{t('locked')}</p><dl className="mt-5 grid gap-x-10 gap-y-7 sm:grid-cols-2">{[[t('username'), data.username], [t('email'), data.email], [t('role'), data.roles.join(' · ')], ...(user?.roles.includes('DEALER') ? [[t('dealerId'), data.dealerId], [t('branchId'), data.branchId ?? t('headOffice')]] : [[t('employeeCode'), data.employeeCode]])].map(([label, value]) => <div key={String(label)}><dt className="text-xs text-muted-foreground">{label}</dt><dd className="mt-1 break-words text-sm font-medium">{value || t('notProvided')}</dd></div>)}</dl><p className="mt-7 text-xs leading-6 text-muted-foreground">{t(user?.roles.includes('DEALER') ? 'dealerNote' : 'scopeNote')}</p></div>
        </form>}
      </section>
    </div>
    <AppModal open={blocker.state === 'blocked' || !!nextSection || cancelEdit} onClose={() => { if (blocker.state === 'blocked') blocker.reset(); setNextSection(null); setCancelEdit(false) }} title={t('discard')}><p className="text-sm text-muted-foreground">{t('discardHelp')}</p><div className="mt-6 flex justify-end gap-3"><Button variant="outline" onPress={() => { if (blocker.state === 'blocked') blocker.reset(); setNextSection(null); setCancelEdit(false) }}>{t('cancel')}</Button><Button variant="primary" onPress={() => { resetForm(); if (nextSection) setSection(nextSection); setNextSection(null); setCancelEdit(false); if (blocker.state === 'blocked') blocker.proceed() }}>{t('discardConfirm')}</Button></div></AppModal>
  </>
}
