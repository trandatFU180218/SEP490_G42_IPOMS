import { Alert, Button, Spinner } from '@heroui/react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useSearchParams } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { DateInput } from '@/components/common/DateInput'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { AdditionalServiceResponse, DealerContextResponse, LensCatalogItem, PriorityResponse, RxOrderResponse, TechnicalLimitResponse } from '@/types/order'
import { formatCurrency } from '@/utils/format'
import { getVietnamToday } from '@/utils/zenoptic/dateOnly.mjs'
import { SelectField, TextInput } from '../components/RxFormFields'
import { emptyForm, emptyItem, fromOrder, toRequest, type FormState, type ItemState } from '../components/rxOrderFormState'
import { LensItemCard } from '../components/RxLensItemCard'
import { RxAdditionalServices } from '../components/RxAdditionalServices'
import { referenceData, referenceMessage, serviceAnalysis, validateReference } from '../utils/referenceOrder'
import { resolveLens } from '../constants/rxOrderRules'
import { useOrder } from '../hooks/useOrders'
import { useOrderFormData, useSaveDraft, useSubmitOrder } from '../hooks/useOrderForm'

/**
 * Create RX Order (UC-DE-01) for a Dealer Head Office or Branch account; also continues a saved draft (`?draft=id`,
 * flow 10.1). Head Office picks the branch, a Branch account is fixed to its own; everything else is the same form.
 */
export function RxOrderFormPage() {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const draftId = Number(useSearchParams()[0].get('draft')) || null
  // Saving a new draft puts its id in the URL (state fromForm): keep the same form mounted. Opening another draft or a
  // blank form from the menu remounts it.
  const fromForm = !!(useLocation().state as { fromForm?: boolean } | null)?.fromForm
  const [formKey, setFormKey] = useState(String(draftId ?? 'new'))
  const [seenDraft, setSeenDraft] = useState(draftId)
  if (draftId !== seenDraft) { setSeenDraft(draftId); if (!fromForm) setFormKey(String(draftId ?? 'new')) }
  const data = useOrderFormData()
  const draft = useOrder(draftId ?? 0)

  if (data.isLoading || (draftId && draft.isLoading && !fromForm)) return <>
    <PageHeader title={t(draftId ? 'form.titleDraft' : 'form.title')} />
    <div className="flex items-center gap-3 text-sm text-muted-foreground"><Spinner size="sm" />{t('form.loading')}</div>
  </>
  const failure = data.error ?? (draftId ? draft.error : null)
  if (failure || !data.lenses || !data.dealer) return <>
    <PageHeader title={t(draftId ? 'form.titleDraft' : 'form.title')} />
    {failure && <FeedbackNotice status="danger" message={errorMessage(failure)} />}
    <Button variant="outline" onPress={() => { data.refetch(); void draft.refetch() }}>{t('form.retry')}</Button>
  </>
  if (draft.data && draft.data.status !== 'DRAFT') return <>
    <PageHeader title={t('form.titleDraft')} />
    <p className="text-sm text-muted-foreground">{t('form.messages.notDraft', { code: draft.data.orderCode })}</p>
  </>
  return <OrderForm key={formKey} draft={draft.data ?? null} lenses={data.lenses} services={data.services ?? []} limits={data.limits ?? []}
    priorities={data.priorities ?? []} dealer={data.dealer} />
}

interface OrderFormProps {
 draft:RxOrderResponse|null; lenses:LensCatalogItem[]; services:AdditionalServiceResponse[]
 limits:TechnicalLimitResponse[]; priorities:PriorityResponse[]; dealer:DealerContextResponse
}
function OrderForm({draft,lenses,services,dealer}:OrderFormProps){
 const {t,i18n}=useTranslation('orders');const errorMessage=useApiErrorMessage();const navigate=useNavigate();const [,setParams]=useSearchParams()
 const makeInitial=()=>draft?fromOrder(draft,lenses):{...emptyForm(dealer.branchId),contactAddress:dealer.branches.find(branch=>branch.id===dealer.branchId)?.address??dealer.address??'',contactPhone:dealer.phone??'',taxCode:dealer.taxCode??''}
 const [form,setForm]=useState<FormState>(makeInitial)
 const [draftId,setDraftId]=useState<number|null>(draft?.id??null)
 const [showErrors,setShowErrors]=useState(false)
 const [reviewed,setReviewed]=useState<{form:FormState;lenses:LensCatalogItem[];services:AdditionalServiceResponse[]}|null>(null)
 const feedbackSequence=useRef(0)
 const [active,setActive]=useState('general')
 const [creditOpen,setCreditOpen]=useState(false)
 const saveDraft=useSaveDraft();const submitOrder=useSubmitOrder();const busy=saveDraft.isPending||submitOrder.isPending
 const headOffice=dealer.branchId==null
 const analysis=serviceAnalysis(form,lenses,services,dealer)
 const lensOf=(item:ItemState)=>resolveLens(lenses,item.choice).lens
 const scope={...dealer,taxCode:form.taxCode}
 const data=form.items.map(item=>referenceData(form,item,lensOf(item),services,scope))
 const errors=data.map(row=>validateReference(row,scope))
 const header=errors[0]??{}
 const branchError=headOffice&&dealer.branches.length>0&&!form.branchId?t('form.errors.required',{field:t('form.header.branch')}):undefined
 const isReviewed=reviewed?.form===form&&reviewed.lenses===lenses&&reviewed.services===services
 const lensTotal=form.items.reduce((sum,item)=>sum+(lensOf(item)?.unitPriceSingle??0)*(Number(item.eyes.R.quantity||1)+Number(item.eyes.L.quantity||1)),0)
 const change=(next:FormState)=>{
   const normalized=serviceAnalysis(next,lenses,services,dealer)
   setForm({...next,serviceIds:normalized.normalizedIds})
 }
 const set=<K extends keyof FormState>(key:K,value:FormState[K])=>change({...form,[key]:value})
 const setItem=(index:number,item:ItemState)=>change({...form,items:form.items.map((row,i)=>i===index?item:row)})
 const remember=(id:number)=>{setDraftId(id);setParams({draft:String(id)},{replace:true,state:{fromForm:true}})}
 const body=()=>toRequest({...form,serviceIds:analysis.normalizedIds},lensOf)
 const save=()=>{saveDraft.mutate({id:draftId,body:body()},{onSuccess:order=>{remember(order.id);showFeedback({key:`draft:${order.id}`,status:'success',message:t('form.messages.draftSaved')})}})}
 const send=(creditApprovalConfirmed=false)=>{submitOrder.mutate({id:draftId,body:body(),submit:{creditApprovalConfirmed}},{onSuccess:order=>{
   setCreditOpen(false);showFeedback({key:`submit:${order.id}`,status:'success',message:t(order.holdCredit||order.holdDiscount?'form.messages.submittedOnHold':'form.messages.submitted',{code:order.orderCode})});navigate(ROUTES.ORDERS)
 },onError:error=>{const id=(error as {draftId?:number}).draftId;if(id)remember(id);setCreditOpen(error instanceof ApiError&&error.code==='CREDIT_APPROVAL_CONFIRMATION_REQUIRED')}})}
 const check=()=>{
   setShowErrors(true)
   if(branchError||errors.some(row=>Object.keys(row).length)){
     setReviewed(null);showFeedback({key:`invalid:${++feedbackSequence.current}`,status:'danger',message:branchError??referenceMessage(Object.values(errors.find(row=>Object.keys(row).length)??{})[0],i18n.language)??t('form.messages.fixErrors')})
     requestAnimationFrame(()=>{const first=document.querySelector<HTMLElement>('[aria-invalid="true"], [data-invalid="true"]');first?.focus();first?.scrollIntoView({block:'center',behavior:window.matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth'})});return
   }
   if(!isReviewed){setReviewed({form,lenses,services});showFeedback({key:`review:${++feedbackSequence.current}`,status:'success',message:t('reference.reviewReady')});jump('general');return}
   send()
 }
 const reset=()=>{setForm({...emptyForm(dealer.branchId),contactAddress:dealer.branches.find(branch=>branch.id===dealer.branchId)?.address??dealer.address??'',contactPhone:dealer.phone??'',taxCode:dealer.taxCode??''});setReviewed(null);setShowErrors(false);setDraftId(null);setParams({}, {replace:true,state:{fromForm:true}})}
 const first=form.items[0]
 const ids={general:'create-order-general',design:`rx-${first.key}-design`,material:`rx-${first.key}-material`,rx:`rx-${first.key}-rx`,fitting:`rx-${first.key}-frame`,services:'create-order-services',summary:'create-order-summary',notes:'create-order-notes'}
 useEffect(()=>{
   const targets=['create-order-general',`rx-${first.key}-design`,`rx-${first.key}-material`,`rx-${first.key}-rx`,`rx-${first.key}-frame`,'create-order-services','create-order-summary','create-order-notes']
   const keys=['general','design','material','rx','fitting','services','summary','notes']
   const observer=new IntersectionObserver(entries=>{
     const visible=entries.filter(entry=>entry.isIntersecting).sort((a,b)=>a.boundingClientRect.top-b.boundingClientRect.top)[0]
     if(visible)setActive(keys[targets.indexOf(visible.target.id)])
   },{rootMargin:'-144px 0px -55% 0px',threshold:0})
   targets.forEach(id=>{const node=document.getElementById(id);if(node)observer.observe(node)})
   return ()=>observer.disconnect()
 },[first.key])
 const jump=(key:keyof typeof ids)=>{setActive(key);document.getElementById(ids[key])?.scrollIntoView({block:'start',behavior:window.matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth'})}
 const fieldError=(key:string)=>referenceMessage(header[key],i18n.language)
 const selectedBranch=dealer.branches.find(branch=>String(branch.id)===form.branchId)
 const unitLens=lensOf(first)
 const actionError=saveDraft.error??submitOrder.error
 return <>
  <PageHeader title={t(draft?'form.titleDraft':'form.title')} description={t('reference.description')}/>
  {actionError&&!creditOpen&&<FeedbackNotice status="danger" message={errorMessage(actionError)} eventKey={saveDraft.submittedAt+submitOrder.submittedAt}/>}
  <nav className="rx-section-nav sticky z-20 mb-6 flex gap-1 overflow-x-auto rounded-xl border border-border bg-surface p-2 shadow-sm" aria-label={t('reference.navigation')}>
   {(Object.keys(ids) as (keyof typeof ids)[]).map((key,index)=><Button key={key} size="sm" variant={active===key?'secondary':'ghost'} className="shrink-0" aria-controls={ids[key]} aria-current={active===key?'step':undefined} onPress={()=>jump(key)}>{index+1}. {t(`reference.nav.${key}`)}</Button>)}
  </nav>
  <div className="grid min-w-0 gap-6 pb-6">
   <Section id="create-order-general" className="scroll-mt-36" title={`I. ${t('reference.general')}`}>
    <div className="grid gap-8 lg:grid-cols-2">
     <div className="grid content-start gap-5 sm:grid-cols-2">
      <div className="sm:col-span-2"><h3 className="text-base font-medium">{t('reference.customerGroup')}</h3><p className="mt-1 text-sm text-muted">{t('reference.customerHint')}</p></div>
      <TextInput label={t('form.header.customer')} value={form.customerName} maxLength={255} forceError={showErrors} error={fieldError('customer_name')} onChange={value=>set('customerName',value)}/>
      <TextInput label={t('reference.assignedDealer')} value={dealer.dealerName} isReadOnly onChange={()=>{}}/>
      <TextInput label={t('reference.dealerCode')} value={dealer.dealerCode} isReadOnly maxLength={100} onChange={()=>{}}/>
      {headOffice&&dealer.branches.length>0?<SelectField label={t('form.header.branch')} value={form.branchId} isRequired placeholder={t('form.header.chooseBranch')} error={showErrors?branchError:undefined}
        options={dealer.branches.map(branch=>({id:String(branch.id),label:`${branch.nameBranch} (${branch.branchCode})`}))}
        onChange={value=>change({...form,branchId:value,contactAddress:dealer.branches.find(branch=>String(branch.id)===value)?.address??dealer.address??''})}/>
       :<TextInput label={t('reference.store')} value={selectedBranch?.nameBranch??dealer.dealerName} isReadOnly isRequired onChange={()=>{}}/>}
      <TextInput label={t('form.header.address')} value={form.contactAddress} isReadOnly={!!(selectedBranch?.address??dealer.address)} forceError={showErrors} onChange={value=>set('contactAddress',value)}/>
      <TextInput label={t('form.header.phone')} value={form.contactPhone} maxLength={20} isReadOnly={!!dealer.phone} forceError={showErrors} error={fieldError('customer_phone')} onChange={value=>set('contactPhone',value)}/>
      <TextInput label={t('form.header.taxCode')} value={form.taxCode} maxLength={50} isReadOnly={!!dealer.taxCode} isRequired forceError={showErrors} error={fieldError('tax_code')} onChange={value=>set('taxCode',value)}/>
      <DateInput label={t('form.header.orderDate')} value={getVietnamToday()} isDisabled isRequired onChange={()=>{}}/>
      <DateInput label={t('form.header.expectedDate')} value={form.expectedDate} min={getVietnamToday()} isRequired isInvalid={showErrors&&!!header.delivery_date} errorMessage={showErrors?fieldError('delivery_date'):undefined} onChange={value=>set('expectedDate',value)}/>
     </div>
     <div className="grid content-start gap-5 sm:grid-cols-2">
      <div className="sm:col-span-2"><h3 className="text-base font-medium">{t('reference.priceGroup')}</h3><p className="mt-1 text-sm text-muted">{t('reference.priceHint')}</p></div>
      <TextInput label={t('reference.pairPrice')} value={unitLens?formatCurrency(unitLens.unitPricePair):''} isReadOnly placeholder={t('reference.pricePlaceholder')} onChange={()=>{}}/>
      <TextInput label={t('reference.unitPrice')} value={unitLens?formatCurrency(unitLens.unitPriceSingle):''} isReadOnly placeholder={t('reference.pricePlaceholder')} onChange={()=>{}}/>
      <div className="sm:col-span-2"><Alert status={unitLens?'success':'accent'}><Alert.Indicator/><Alert.Content><Alert.Description>{t('reference.retailOnly')}</Alert.Description></Alert.Content></Alert></div>
      <TextInput label={t('form.header.sales')} value={dealer.salesName??''} isReadOnly maxLength={100} forceError={showErrors} error={fieldError('business_staff')} onChange={()=>{}}/>
      <TextInput label={t('form.header.storeStaff')} value={form.storeStaffName} maxLength={100} isRequired={dealer.dealerCode==='41001'} forceError={showErrors} error={fieldError('sales_staff')} placeholder={t('reference.staffPlaceholder')} onChange={value=>set('storeStaffName',value)}/>
     </div>
    </div>
   </Section>
   {form.items.map((item,index)=><LensItemCard key={item.key} index={index} item={item} lenses={lenses} errors={errors[index]??{}} warnings={analysis.rows[index]?.technical.warnings??{}}
     showErrors={showErrors} onChange={item=>setItem(index,item)} onRemove={form.items.length>1?()=>set('items',form.items.filter((_,i)=>i!==index)):undefined}/>)}
   <div><Button variant="outline" onPress={()=>set('items',[...form.items,emptyItem()])}>{t('form.item.add')}</Button></div>
   <RxAdditionalServices form={form} services={services} analysis={analysis} errors={errors} showErrors={showErrors} setItem={setItem} setField={set} setServices={ids=>change({...form,serviceIds:ids,...(!ids.some(id=>services.find(s=>s.id===id)?.serviceCode==='MIRROR')?{mirrorColor:''}:{})})}/>
   <Section id="create-order-summary" className="scroll-mt-36" title={`VII. ${t('reference.summary')}`}>
    <dl className="flex items-center justify-between gap-4"><dt className="text-sm text-muted">{t('reference.lensTotal')}</dt><dd className="text-xl font-semibold tabular-nums">{form.items.every(item=>lensOf(item))?formatCurrency(lensTotal):'—'}</dd></dl>
    <p className="mt-5 text-xs text-muted">{t('reference.retailOnly')}</p>
   </Section>
   <Section id="create-order-notes" className="scroll-mt-36" title={`VIII. ${t('reference.notes')}`}>
    {form.expectedDate&&Math.round((Date.parse(form.expectedDate)-Date.parse(getVietnamToday()))/86400000)<=2&&<div className="mb-4"><Alert status="warning"><Alert.Indicator/><Alert.Content><Alert.Description>{t('reference.dueSoon',{date:form.expectedDate})}</Alert.Description></Alert.Content></Alert></div>}
    <TextInput label={t('form.notes.note')} value={form.note} multiline onChange={value=>set('note',value)}/>
   </Section>
  </div>
  <div className="sticky bottom-0 z-20 -mx-2 flex flex-wrap items-center justify-between gap-4 rounded-xl border border-border bg-surface p-4 shadow-sm">
   <div aria-live="polite"><p className="text-xs text-muted">{t('reference.lensTotal')}</p><strong className="text-xl tabular-nums">{form.items.every(item=>lensOf(item))?formatCurrency(lensTotal):'—'}</strong><p className="text-xs text-muted">{t(isReviewed?'reference.reviewedHint':'reference.checkHint')}</p></div>
   <div className="flex flex-wrap gap-2"><Button variant="outline" isDisabled={busy} onPress={reset}>{t('reference.resetForm')}</Button><Button variant="outline" isDisabled={busy} isPending={saveDraft.isPending} onPress={save}>{t('form.actions.saveDraft')}</Button><Button variant="primary" isDisabled={busy} isPending={submitOrder.isPending} onPress={check}>{t(isReviewed?'reference.saveOrder':'reference.check')}</Button></div>
  </div>
  <AppModal open={creditOpen} onClose={()=>!busy&&setCreditOpen(false)} title={t('form.dialogs.creditTitle')}><p className="text-sm">{t('form.dialogs.credit')}</p><div className="mt-6 flex justify-end gap-3"><Button variant="outline" onPress={()=>setCreditOpen(false)}>{t('form.actions.back')}</Button><Button variant="primary" isPending={busy} onPress={()=>send(true)}>{t('form.actions.continue')}</Button></div></AppModal>
 </>
}
