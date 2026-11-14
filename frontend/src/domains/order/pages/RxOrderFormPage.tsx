import { Alert, Button, Spinner } from '@heroui/react'
import { motion } from 'motion/react'
import { useRef, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useLocation, useNavigate, useParams, useSearchParams } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { DateInput } from '@/components/common/DateInput'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { BUSINESS_PRICE_MODES, DISCOUNT_REASON_MAX, EDITABLE_RETURNED_STATUS, ORDER_AMOUNT_MAX, ORDER_CHANGE_ALLOWED_STATUSES, ORDER_CHANGE_REASON_MAX, returnedOrderChanges, salesDiscountMax, discountNeedsApproval, salesOrderTotal } from '@/constants/orderRules'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useGoBack } from '@/hooks/useGoBack'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { AdditionalServiceResponse, BusinessPriceMode, DealerContextResponse, LensCatalogItem, PriorityResponse, RxOrderResponse, TechnicalLimitResponse } from '@/types/order'
import { formatCurrency, formatDateTime } from '@/utils/format'
import { getVietnamToday } from '@/utils/zenoptic/dateOnly.mjs'
import { SelectField, TextInput } from '../components/RxFormFields'
import { emptyForm, emptyItem, fromOrder, toRequest, type FormState, type ItemState } from '../components/rxOrderFormState'
import { LensItemCard } from '../components/RxLensItemCard'
import { RxAdditionalServices } from '../components/RxAdditionalServices'
import { OrderChangedFields } from '../components/OrderChangedFields'
import { referenceData, referenceMessage, serviceAnalysis, validateReference } from '../utils/referenceOrder'
import { resolveLens } from '../constants/rxOrderRules'
import { useOrder } from '../hooks/useOrders'
import { useOrderFormData, useRequestOrderChange, useResubmitOrder, useSaveDraft, useSubmitOrder } from '../hooks/useOrderForm'

/** "new" = create or continue a draft; "returned" = edit a returned order and resubmit it (UC-DE-13); "change" = propose
 * changes to a submitted order (Request Order Change, file 00 §2). */
type FormMode = 'new' | 'returned' | 'change'

/**
 * Create RX Order (UC-DE-01) for a Dealer Head Office or Branch account; also continues a saved draft (`?draft=id`,
 * flow 10.1). Head Office picks the branch, a Branch account is fixed to its own; everything else is the same form.
 * The same form edits a returned order (/orders/:id/edit) and proposes a change (/orders/:id/change), header read only.
 * A Sales uses the same form for an assigned dealer (UC-DE-01 flow 1.1): `salesDealerId` loads that dealer's header and adds
 * the business price (GBR-CM-15: discount % or net amount of the order; gift = Zenoptic "hàng tặng"); above the permitted
 * maximum the Sales enters a reason (MSG-CM-22) and the order is held for the Director (GBR-CM-19). `dealerSlot` is the
 * dealer picker the Sales role puts in step 1.
 */
export function RxOrderFormPage({ salesDealerId, dealerSlot }: { salesDealerId?: number; dealerSlot?: ReactNode } = {}) {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const orderParam = Number(useParams().orderId) || null
  const { pathname } = useLocation()
  const mode: FormMode = orderParam ? (pathname.endsWith('/change') ? 'change' : 'returned') : 'new'
  const draftParam = Number(useSearchParams()[0].get('draft')) || null
  const draftId = orderParam ?? draftParam
  // Saving a new draft puts its id in the URL (state fromForm): keep the same form mounted. Opening another draft or a
  // blank form from the menu remounts it.
  const fromForm = !!(useLocation().state as { fromForm?: boolean } | null)?.fromForm
  const [formKey, setFormKey] = useState(String(draftId ?? 'new'))
  const [seenDraft, setSeenDraft] = useState(draftId)
  if (draftId !== seenDraft) { setSeenDraft(draftId); if (!fromForm) setFormKey(String(draftId ?? 'new')) }
  const data = useOrderFormData(salesDealerId)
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
  const back = orderParam ? { to: generatePath(ROUTES.ORDER_DETAIL, { orderId: String(orderParam) }), label: t('returned.backToOrder') } : undefined
  if (draft.data && mode === 'new' && draft.data.status !== 'DRAFT') return <>
    <PageHeader title={t('form.titleDraft')} />
    <p className="text-sm text-muted-foreground">{t('form.messages.notDraft', { code: draft.data.orderCode })}</p>
  </>
  // MSG-DE-23: the order is no longer returned. Change: not allowed in this status, or a request is already pending.
  if (draft.data && mode === 'returned' && draft.data.status !== EDITABLE_RETURNED_STATUS) return <>
    <PageHeader title={t('returned.title', { code: draft.data.orderCode })} back={back} />
    <EmptyState title={t('returned.notReturned', { code: draft.data.orderCode, status: t(`status.${draft.data.status}`) })} />
  </>
  if (draft.data && mode === 'change' && (!ORDER_CHANGE_ALLOWED_STATUSES.includes(draft.data.status) || draft.data.changeRequests?.some(request => request.status === 'PENDING'))) return <>
    <PageHeader title={t('change.formTitle', { code: draft.data.orderCode })} back={back} />
    <EmptyState title={draft.data.changeRequests?.some(request => request.status === 'PENDING') ? t('change.alreadyPending', { code: draft.data.orderCode }) : t('change.notAllowed', { code: draft.data.orderCode })} />
  </>
  return <OrderForm key={`${mode}-${formKey}`} mode={mode} draft={draft.data ?? null} lenses={data.lenses} services={data.services ?? []} limits={data.limits ?? []}
    priorities={data.priorities ?? []} dealer={data.dealer} salesDealerId={salesDealerId} dealerSlot={dealerSlot} />
}

/** The 4 steps of the reference RX order editor; validation keys say which step holds the field. */
const STEPS=['general','lens','fitting','review'] as const
const GENERAL_KEYS=new Set(['agent_code','business_pair_price','business_staff','customer_name','customer_phone','delivery_date','order_date','sales_staff','store_name','tax_code','retail_price','discount_percent','amount'])
const FITTING_KEYS=new Set(['frame_a','frame_b','frame_c','frame_d','fh_r','fh_l','bvd','panto','ztilt','additional_services','tinting_type','tinting_density','tinting_color_code','mirror_coating_color','service_code','gift'])
const stepOf=(key:string)=>GENERAL_KEYS.has(key)?0:FITTING_KEYS.has(key)?2:1

interface OrderFormProps {
 draft:RxOrderResponse|null; lenses:LensCatalogItem[]; services:AdditionalServiceResponse[]
 limits:TechnicalLimitResponse[]; priorities:PriorityResponse[]; dealer:DealerContextResponse; mode:FormMode
 salesDealerId?:number; dealerSlot?:ReactNode
}
function OrderForm({draft,lenses,services,priorities,dealer,mode,salesDealerId,dealerSlot}:OrderFormProps){
 const {t,i18n}=useTranslation('orders');const errorMessage=useApiErrorMessage();const navigate=useNavigate();const goBack=useGoBack();const [,setParams]=useSearchParams()
 const makeInitial=()=>draft?fromOrder(draft,lenses):{...emptyForm(dealer.branchId),contactAddress:dealer.branches.find(branch=>branch.id===dealer.branchId)?.address??dealer.address??'',contactPhone:dealer.phone??'',taxCode:dealer.taxCode??''}
 const [form,setForm]=useState<FormState>(makeInitial)
 const [draftId,setDraftId]=useState<number|null>(draft?.id??null)
 const [showErrors,setShowErrors]=useState(false)
 const [reviewed,setReviewed]=useState<{form:FormState;lenses:LensCatalogItem[];services:AdditionalServiceResponse[]}|null>(null)
 const feedbackSequence=useRef(0)
 const [step,setStep]=useState(0)
 // Direction of the last step change, so the next step slides in from that side.
 const [direction,setDirection]=useState(1)
 const [creditOpen,setCreditOpen]=useState(false)
 // GBR-CM-19: reason of a Sales discount above the permitted maximum (MSG-CM-22), sent with the submission.
 const [discountOpen,setDiscountOpen]=useState(false)
 const [discountReason,setDiscountReason]=useState('')
 const [discountReasonError,setDiscountReasonError]=useState<string|null>(null)
 // Returned / change mode: header read only (GBR-DE-12), confirmation before sending, reason for a change request.
 const editing=mode!=='new'
 const [confirmOpen,setConfirmOpen]=useState(false)
 const [discardOpen,setDiscardOpen]=useState(false)
 const [changeReason,setChangeReason]=useState('')
 // Content when the form opened: Cancel asks before discarding only when something changed (MSG-DE-22).
 const [initialForm]=useState(form)
 const saveDraft=useSaveDraft();const submitOrder=useSubmitOrder();const resubmitOrder=useResubmitOrder();const requestChange=useRequestOrderChange()
 const busy=saveDraft.isPending||submitOrder.isPending||resubmitOrder.isPending||requestChange.isPending
 const headOffice=dealer.branchId==null
 const analysis=serviceAnalysis(form,lenses,services,dealer)
 const lensOf=(item:ItemState)=>resolveLens(lenses,item.choice).lens
 const scope={...dealer,taxCode:form.taxCode}
 // Sales order: business price (GBR-CM-15/19); store staff not required.
 // Business discount only on the Sales' own orders: new ones, or saved ones that carry a Sales code (a dealer's own order keeps its terms).
 const sales=!!salesDealerId&&(!draft||!!draft.sourceCode)
 const data=form.items.map(item=>referenceData(form,item,lensOf(item),services,scope))
 const errors=data.map(row=>validateReference(row,scope,sales))
 const header=errors[0]??{}
 const branchError=headOffice&&dealer.branches.length>0&&!form.branchId?t('form.errors.required',{field:t('form.header.branch')}):undefined
 const isReviewed=reviewed?.form===form&&reviewed.lenses===lenses&&reviewed.services===services
 const lensTotal=form.items.reduce((sum,item)=>sum+(lensOf(item)?.unitPriceSingle??0)*(Number(item.eyes.R.quantity||1)+Number(item.eyes.L.quantity||1)),0)
 // Sales business price (GBR-CM-15): estimated on the retail total of the form (lenses + services); the server recalculates.
 const allLenses=form.items.every(item=>lensOf(item))
 const retailEstimate=lensTotal+analysis.total
 const priceInput=form.businessMode==='AMOUNT'?form.netAmount.trim():form.discountPercent.trim().replace(',','.')
 const pricingError=!sales||form.businessMode==='GIFT'?undefined
   :form.businessMode==='PERCENT'
     ?(!priceInput?t('form.errors.required',{field:t('reference.businessDiscount')}):!/^\d+(\.\d{1,2})?$/.test(priceInput)||Number(priceInput)>100?t('reference.discountRange'):undefined)
     :(!priceInput?t('form.errors.required',{field:t('reference.netAmount')}):!/^\d+$/.test(priceInput)||Number(priceInput)>ORDER_AMOUNT_MAX?t('reference.netAmountInvalid')
       :allLenses&&Number(priceInput)>retailEstimate?t('reference.netAboveRetail',{amount:formatCurrency(retailEstimate)}):undefined)
 const salesPrice=sales&&!pricingError&&allLenses?salesOrderTotal(form.businessMode,retailEstimate,form.businessMode==='GIFT'?null:Number(priceInput)):null
 const needsApproval=!!salesPrice&&discountNeedsApproval(salesPrice.discountPercent)
 const change=(next:FormState)=>{
   const normalized=serviceAnalysis(next,lenses,services,dealer)
   setForm({...next,serviceIds:normalized.normalizedIds})
 }
 const set=<K extends keyof FormState>(key:K,value:FormState[K])=>change({...form,[key]:value})
 const setItem=(index:number,item:ItemState)=>change({...form,items:form.items.map((row,i)=>i===index?item:row)})
 const remember=(id:number)=>{setDraftId(id);setParams({draft:String(id)},{replace:true,state:{fromForm:true}})}
 const body=()=>toRequest({...form,serviceIds:analysis.normalizedIds},lensOf,salesDealerId,sales)
 // UC-DE-13: save the corrections of a returned order; it stays Returned (not in the credit used) until it is resubmitted.
 const saveReturned=()=>{if(draft)saveDraft.mutate({id:draft.id,body:{...body(),version:draft.version}},{onSuccess:order=>showFeedback({key:`returned-draft:${order.id}:${Date.now()}`,status:'success',message:t('returned.savedDraft',{code:order.orderCode})})})}
 const resubmittedMessage=(order:RxOrderResponse)=>order.holdCredit&&order.holdDiscount?'returned.resubmittedHeldBoth':order.holdCredit?'returned.resubmittedHeldCredit':order.holdDiscount?'returned.resubmittedHeldDiscount':'returned.resubmitted'
 const save=()=>{saveDraft.mutate({id:draftId,body:body()},{onSuccess:order=>{remember(order.id);showFeedback({key:`draft:${order.id}`,status:'success',message:t('form.messages.draftSaved')})}})}
 const detailPath=draft?generatePath(ROUTES.ORDER_DETAIL,{orderId:String(draft.id)}):ROUTES.ORDERS
 const reasonError=mode==='change'&&showErrors?(!changeReason.trim()?t('form.errors.required',{field:t('change.reason')}):changeReason.length>ORDER_CHANGE_REASON_MAX?t('change.reasonTooLong',{max:ORDER_CHANGE_REASON_MAX}):undefined):undefined
 const discountApprovalReason=needsApproval?discountReason.trim():undefined
 const send=(creditApprovalConfirmed=false)=>{
   if(mode==='returned'&&draft){resubmitOrder.mutate({id:draft.id,body:{...body(),version:draft.version,creditApprovalConfirmed,discountApprovalReason}},{onSuccess:order=>{
     setCreditOpen(false);setConfirmOpen(false);showFeedback({key:`resubmit:${order.id}`,status:'success',message:t(resubmittedMessage(order),{code:order.orderCode})});navigate(detailPath,{replace:true})
   },onError:error=>{setConfirmOpen(false);setCreditOpen(error instanceof ApiError&&error.code==='CREDIT_APPROVAL_CONFIRMATION_REQUIRED');setDiscountOpen(error instanceof ApiError&&error.code==='DISCOUNT_APPROVAL_REASON_REQUIRED')}});return}
   if(mode==='change'&&draft){requestChange.mutate({id:draft.id,body:{reason:changeReason.trim(),order:body()}},{onSuccess:()=>{
     setConfirmOpen(false);showFeedback({key:`change:${draft.id}:${Date.now()}`,status:'success',message:t('change.sent',{code:draft.orderCode})});navigate(detailPath,{replace:true})
   },onError:()=>setConfirmOpen(false)});return}
   submitOrder.mutate({id:draftId,body:body(),submit:{creditApprovalConfirmed,discountApprovalReason}},{onSuccess:order=>{
   setCreditOpen(false);showFeedback({key:`submit:${order.id}`,status:'success',message:t(order.holdCredit||order.holdDiscount?'form.messages.submittedOnHold':'form.messages.submitted',{code:order.orderCode})});navigate(ROUTES.ORDERS,{replace:true})
 },onError:error=>{const id=(error as {draftId?:number}).draftId;if(id)remember(id);setCreditOpen(error instanceof ApiError&&error.code==='CREDIT_APPROVAL_CONFIRMATION_REQUIRED');setDiscountOpen(error instanceof ApiError&&error.code==='DISCOUNT_APPROVAL_REASON_REQUIRED')}})
 }
 const check=()=>{
   setShowErrors(true)
   const reasonMissing=mode==='change'&&(!changeReason.trim()||changeReason.length>ORDER_CHANGE_REASON_MAX)
   if(branchError||pricingError||errors.some(row=>Object.keys(row).length)||reasonMissing){
     setReviewed(null);showFeedback({key:`invalid:${++feedbackSequence.current}`,status:'danger',message:branchError??pricingError??referenceMessage(Object.values(errors.find(row=>Object.keys(row).length)??{})[0],i18n.language)??(reasonMissing?t('change.reasonRequired'):t('form.messages.fixErrors'))})
     const firstKey=branchError?'store_name':pricingError?'discount_percent':Object.keys(errors.find(row=>Object.keys(row).length)??{})[0]??''
     setStep(firstKey?stepOf(firstKey):STEPS.length-1)
     window.setTimeout(()=>{const first=document.querySelector<HTMLElement>('[aria-invalid="true"], [data-invalid="true"]');first?.focus();first?.scrollIntoView({block:'center',behavior:window.matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth'})},60);return
   }
   if(!isReviewed){setReviewed({form,lenses,services});showFeedback({key:`review:${++feedbackSequence.current}`,status:'success',message:t('reference.reviewReady')});return}
   // PENDING: approval of a discount above the maximum through a change request has no rule yet (file 00 §2): not allowed.
   if(needsApproval&&mode==='change'){showFeedback({key:`over-max:${++feedbackSequence.current}`,status:'danger',message:t('reference.changeOverMax',{max:salesDiscountMax()})});return}
   if(needsApproval&&!discountReason.trim()){setDiscountReasonError(null);setDiscountOpen(true);return}
   if(editing){setConfirmOpen(true);return}
   send()
 }
 // Cancel / Discard: back to the screen the form was opened from (the order detail when opened directly).
 const cancel=()=>{if(form!==initialForm||changeReason)setDiscardOpen(true);else goBack(detailPath)}
 const reset=()=>{setForm({...emptyForm(dealer.branchId),contactAddress:dealer.branches.find(branch=>branch.id===dealer.branchId)?.address??dealer.address??'',contactPhone:dealer.phone??'',taxCode:dealer.taxCode??''});setReviewed(null);setShowErrors(false);setDraftId(null);setParams({}, {replace:true,state:{fromForm:true}})}
 const first=form.items[0]
 const reduceMotion=()=>window.matchMedia('(prefers-reduced-motion: reduce)').matches
 const goto=(next:number)=>{setDirection(next>=step?1:-1);setStep(next);document.getElementById('rx-editor')?.scrollIntoView({block:'start',behavior:reduceMotion()?'auto':'smooth'})}
 const fieldError=(key:string)=>referenceMessage(header[key],i18n.language)
 const selectedBranch=dealer.branches.find(branch=>String(branch.id)===form.branchId)
 const unitLens=lensOf(first)
 const actionError=saveDraft.error??submitOrder.error??resubmitOrder.error??requestChange.error
 const lensReady=form.items.every(item=>lensOf(item))
 const changes=mode==='returned'&&draft?.returnedContent?returnedOrderChanges(draft.returnedContent,body(),{
   lens:id=>lenses.find(lens=>lens.id===id)?.nameDaisy??String(id),service:id=>services.find(service=>service.id===id)?.serviceName??String(id),
   branch:id=>id===null?null:dealer.branches.find(branch=>branch.id===id)?.nameBranch??String(id),priority:id=>id===null?null:priorities.find(priority=>priority.id===id)?.priorityName??String(id),
 },sales):[]
 const returnInfo=draft?.returnInfo
 return <>
  <PageHeader title={mode==='returned'?t('returned.title',{code:draft?.orderCode}):mode==='change'?t('change.formTitle',{code:draft?.orderCode}):t(draft?'form.titleDraft':'form.title')}
    description={mode==='returned'?t('returned.description'):mode==='change'?t('change.description'):t('reference.description')} back={editing?{to:detailPath,label:t('returned.backToOrder')}:undefined}/>
  {actionError&&!creditOpen&&<FeedbackNotice status="danger" message={errorMessage(actionError)} eventKey={saveDraft.submittedAt+submitOrder.submittedAt+resubmitOrder.submittedAt+requestChange.submittedAt}/>}
  {mode==='returned'&&<div className="mb-5 grid gap-3"><Alert status="warning"><Alert.Indicator/><Alert.Content><Alert.Title>{t('detail.returnedTitle')}</Alert.Title>
    <Alert.Description><span className="block whitespace-pre-line">{returnInfo?.reason??draft?.returnReason??'-'}</span>
     {returnInfo&&<span className="mt-1 block text-xs">{t(`changed.source.${returnInfo.source}`)} · {t('changed.returnedBy',{by:returnInfo.by,at:formatDateTime(returnInfo.at)})}</span>}</Alert.Description></Alert.Content></Alert>
   {draft?.returnedContent&&<Section title={t('changed.title')} description={changes.length?t('changed.count',{count:changes.length}):undefined}>
    <div aria-live="polite"><OrderChangedFields rows={changes} emptyText={t('changed.none')}/></div></Section>}</div>}
  {mode==='change'&&<div className="mb-5"><Alert status="accent"><Alert.Indicator/><Alert.Content><Alert.Description>{t('change.info')}</Alert.Description></Alert.Content></Alert></div>}
  <Section id="rx-editor" className="rx-editor scroll-mt-6">
   <div className="workflow-steps" role="tablist" aria-label={t('reference.navigation')}>
    {STEPS.map((key,index)=><button key={key} type="button" role="tab" aria-selected={step===index} aria-controls="rx-step" className={step===index?'active':undefined} onClick={()=>goto(index)}>{index+1}. {t(`reference.steps.${key}`)}</button>)}
   </div>
   <motion.div key={step} id="rx-step" role="tabpanel" className="grid min-w-0 gap-6"
    initial={{opacity:0,x:18*direction}} animate={{opacity:1,x:0}} transition={{duration:0.36,ease:[0.16,1,0.3,1]}}>
   {step===0&&<Section id="create-order-general" title={t('reference.general')}>
    <div className="grid gap-8 lg:grid-cols-2">
     <div className="grid content-start gap-5 sm:grid-cols-2">
      <div className="sm:col-span-2"><h3 className="text-base font-medium">{t('reference.customerGroup')}</h3><p className="mt-1 text-sm text-muted">{t('reference.customerHint')}</p></div>
      <TextInput label={t('form.header.customer')} value={form.customerName} maxLength={255} forceError={showErrors} error={fieldError('customer_name')} onChange={value=>set('customerName',value)}/>
      {dealerSlot&&!editing?<div>{dealerSlot}</div>:<TextInput label={t('reference.assignedDealer')} value={dealer.dealerName} isReadOnly onChange={()=>{}}/>}
      <TextInput label={t('reference.dealerCode')} value={dealer.dealerCode} isReadOnly maxLength={100} onChange={()=>{}}/>
      {headOffice&&dealer.branches.length>0&&!editing?<SelectField label={t('form.header.branch')} value={form.branchId} isRequired placeholder={t('form.header.chooseBranch')} error={showErrors?branchError:undefined}
        options={dealer.branches.map(branch=>({id:String(branch.id),label:`${branch.nameBranch} (${branch.branchCode})`}))}
        onChange={value=>change({...form,branchId:value,contactAddress:dealer.branches.find(branch=>String(branch.id)===value)?.address??dealer.address??''})}/>
       :<TextInput label={t('reference.store')} value={(editing?draft?.branchName:undefined)??selectedBranch?.nameBranch??dealer.dealerName} isReadOnly isRequired onChange={()=>{}}/>}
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
      {sales&&<>
       <SelectField label={t('reference.businessMode')} value={form.businessMode} isRequired options={BUSINESS_PRICE_MODES.map(id=>({id,label:t(`reference.businessModes.${id}`)}))}
         onChange={value=>set('businessMode',(value||'PERCENT') as BusinessPriceMode)}/>
       {form.businessMode==='PERCENT'&&<TextInput label={t('reference.businessDiscount')} value={form.discountPercent} inputMode="decimal" maxLength={6} isRequired forceError={showErrors} error={pricingError} onChange={value=>set('discountPercent',value)}/>}
       {form.businessMode==='AMOUNT'&&<TextInput label={t('reference.netAmount')} value={form.netAmount} inputMode="numeric" maxLength={13} isRequired forceError={showErrors} error={pricingError} onChange={value=>set('netAmount',value.replace(/[\s.,]/g,''))}/>}
       {form.businessMode==='GIFT'&&<TextInput label={t('reference.giftLabel')} value={t('reference.giftValue')} isReadOnly onChange={()=>{}}/>}
       <TextInput label={t('reference.orderTotal')} value={salesPrice?formatCurrency(salesPrice.total):''} isReadOnly placeholder={t('reference.pricePlaceholder')} onChange={()=>{}}/>
       <TextInput label={t('reference.equivalentDiscount')} value={salesPrice?`${salesPrice.discountPercent}%`:''} isReadOnly placeholder="-" onChange={()=>{}}/>
       {needsApproval&&<div className="sm:col-span-2"><Alert status="warning"><Alert.Indicator/><Alert.Content><Alert.Description>{t('reference.overMax',{max:salesDiscountMax()})}</Alert.Description></Alert.Content></Alert></div>}
      </>}
      <div className="sm:col-span-2"><Alert status={unitLens?'success':'accent'}><Alert.Indicator/><Alert.Content><Alert.Description>{t(sales?'reference.salesPriceNote':'reference.retailOnly')}</Alert.Description></Alert.Content></Alert></div>
      <TextInput label={t('form.header.sales')} value={dealer.salesName??''} isReadOnly maxLength={100} forceError={showErrors} error={fieldError('business_staff')} onChange={()=>{}}/>
      <TextInput label={t('form.header.storeStaff')} value={form.storeStaffName} maxLength={100} isRequired={!sales&&dealer.dealerCode==='41001'} forceError={showErrors} error={fieldError('sales_staff')} placeholder={t('reference.staffPlaceholder')} onChange={value=>set('storeStaffName',value)}/>
     </div>
    </div>
   </Section>}
   {(step===1||step===2)&&form.items.map((item,index)=><LensItemCard key={item.key} part={step===1?'lens':'fitting'} multiple={form.items.length>1} index={index} item={item} lenses={lenses} errors={errors[index]??{}} warnings={analysis.rows[index]?.technical.warnings??{}}
     showErrors={showErrors} onChange={item=>setItem(index,item)} onRemove={form.items.length>1?()=>set('items',form.items.filter((_,i)=>i!==index)):undefined}/>)}
   {step===1&&<div><Button variant="outline" onPress={()=>set('items',[...form.items,emptyItem()])}>{t('form.item.add')}</Button></div>}
   {step===2&&<RxAdditionalServices form={form} services={services} analysis={analysis} errors={errors} showErrors={showErrors} setItem={setItem} setField={set} setServices={ids=>change({...form,serviceIds:ids,...(!ids.some(id=>services.find(s=>s.id===id)?.serviceCode==='MIRROR')?{mirrorColor:''}:{})})}/>}
   {step===3&&<>
    <Section id="create-order-summary" title={t('reference.summary')}>
     <ul className="review-list">{form.items.map((item,index)=>{const lens=lensOf(item);const r=item.eyes.R.quantity||'1';const l=item.eyes.L.quantity||'1';return <li key={item.key} className="review-item">
      <strong>{t('form.item.title',{n:index+1})}: {lens?lens.nameDaisy||lens.nameLw:t('reference.summaryNoLens')}</strong>
      <span className="tabular-nums">{t('reference.reviewEyes',{r,l})}</span>
      <strong className="tabular-nums">{lens?formatCurrency(lens.unitPriceSingle*(Number(r)+Number(l))):'-'}</strong>
     </li>})}</ul>
     <p className="mt-4 text-xs text-muted">{sales&&salesPrice?t('reference.businessTotalLine',{percent:salesPrice.discountPercent,amount:formatCurrency(salesPrice.total)}):t('reference.retailOnly')}</p>
    </Section>
    {mode==='change'&&<Section id="order-change-reason" title={t('change.reason')}>
     <TextInput label={t('change.reason')} value={changeReason} multiline maxLength={ORDER_CHANGE_REASON_MAX} forceError={showErrors} error={reasonError} onChange={setChangeReason}/>
    </Section>}
    <Section id="create-order-notes" title={t('reference.notes')}>
     {form.expectedDate&&Math.round((Date.parse(form.expectedDate)-Date.parse(getVietnamToday()))/86400000)<=2&&<div className="mb-4"><Alert status="warning"><Alert.Indicator/><Alert.Content><Alert.Description>{t('reference.dueSoon',{date:form.expectedDate})}</Alert.Description></Alert.Content></Alert></div>}
     <TextInput label={t('form.notes.note')} value={form.note} multiline onChange={value=>set('note',value)}/>
    </Section>
   </>}
   </motion.div>
   <div className="rx-footer">
    <div aria-live="polite"><strong className="tabular-nums">{t('reference.retailTotalLine',{amount:lensReady?formatCurrency(lensTotal):'-'})}</strong>
     {sales&&salesPrice&&<p className="text-sm tabular-nums">{t('reference.businessTotalLine',{percent:salesPrice.discountPercent,amount:formatCurrency(salesPrice.total)})}</p>}
     <p className="text-xs text-muted">{t(isReviewed?'reference.reviewedHint':'reference.checkHint')}</p></div>
    <span className="flex-1"/>
    {editing?<><Button variant="outline" isDisabled={busy} onPress={cancel}>{t('form.actions.cancel')}</Button>
     {mode==='returned'&&<Button variant="outline" isDisabled={busy} isPending={saveDraft.isPending} onPress={saveReturned}>{t('form.actions.saveDraft')}</Button>}</>:<>
    <Button variant="outline" isDisabled={busy} onPress={reset}>{t('reference.resetForm')}</Button>
    <Button variant="outline" isDisabled={busy} isPending={saveDraft.isPending} onPress={save}>{t('form.actions.saveDraft')}</Button></>}
    {step>0&&<Button variant="outline" isDisabled={busy} onPress={()=>goto(step-1)}>{t('reference.previous')}</Button>}
    {step<STEPS.length-1
      ?<Button variant="primary" onPress={()=>goto(step+1)}>{t('reference.next')}</Button>
      :<Button variant="primary" isDisabled={busy} isPending={submitOrder.isPending||resubmitOrder.isPending||requestChange.isPending} onPress={check}>
        {t(!isReviewed?'reference.check':mode==='returned'?'returned.resubmit':mode==='change'?'change.send':'reference.saveOrder')}</Button>}
   </div>
  </Section>
  <AppModal open={confirmOpen} onClose={()=>!busy&&setConfirmOpen(false)} title={t(mode==='change'?'change.confirmTitle':'returned.confirmTitle')}>
   <p className="text-sm">{t(mode==='change'?'change.confirm':'returned.confirm',{code:draft?.orderCode})}</p>
   <div className="mt-6 flex justify-end gap-3"><Button variant="outline" isDisabled={busy} onPress={()=>setConfirmOpen(false)}>{t('form.actions.back')}</Button>
    <Button variant="primary" isPending={busy} onPress={()=>send()}>{t(mode==='change'?'change.send':'returned.resubmit')}</Button></div>
  </AppModal>
  <AppModal open={discardOpen} onClose={()=>setDiscardOpen(false)} title={t('returned.discardTitle')}>
   <p className="text-sm">{t(mode==='change'?'change.discard':'returned.discard',{code:draft?.orderCode})}</p>
   <div className="mt-6 flex justify-end gap-3"><Button variant="outline" onPress={()=>setDiscardOpen(false)}>{t('form.actions.keepEditing')}</Button>
    <Button variant="danger" onPress={()=>goBack(detailPath)}>{t('form.actions.discard')}</Button></div>
  </AppModal>
  <AppModal open={discountOpen} onClose={()=>!busy&&setDiscountOpen(false)} title={t('reference.discountReasonTitle')}>
   <p className="mb-4 text-sm">{t('reference.discountReasonMessage',{max:salesDiscountMax(),percent:salesPrice?.discountPercent??'-'})}</p>
   <TextInput label={t('reference.discountReason')} value={discountReason} isRequired multiline maxLength={DISCOUNT_REASON_MAX} forceError error={discountReasonError} onChange={value=>{setDiscountReason(value);setDiscountReasonError(null)}}/>
   <div className="mt-6 flex justify-end gap-3"><Button variant="outline" isDisabled={busy} onPress={()=>setDiscountOpen(false)}>{t('form.actions.back')}</Button>
    <Button variant="primary" isPending={busy} onPress={()=>{
      if(!discountReason.trim()){setDiscountReasonError(t('form.errors.required',{field:t('reference.discountReason')}));return}
      setDiscountOpen(false);if(editing)setConfirmOpen(true);else send()
    }}>{t('form.actions.continue')}</Button></div>
  </AppModal>
  <AppModal open={creditOpen} onClose={()=>!busy&&setCreditOpen(false)} title={t('form.dialogs.creditTitle')}><p className="text-sm">{t('form.dialogs.credit')}</p><div className="mt-6 flex justify-end gap-3"><Button variant="outline" onPress={()=>setCreditOpen(false)}>{t('form.actions.back')}</Button><Button variant="primary" isPending={busy} onPress={()=>send(true)}>{t('form.actions.continue')}</Button></div></AppModal>
 </>
}
