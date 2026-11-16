import { Alert, Button, Spinner } from '@heroui/react'
import { ArrowLeft, ArrowRight, Check } from 'lucide-react'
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
import { BUSINESS_PRICE_MODES, CUSTOMER_NAME_MAX, CUSTOMER_PHONE_MAX, DISCOUNT_REASON_MAX, EDITABLE_RETURNED_STATUS, ORDER_NOTE_MAX, STORE_STAFF_MAX, ORDER_AMOUNT_MAX, returnedOrderChanges, salesDiscountMax, discountNeedsApproval, salesOrderTotal } from '@/constants/orderRules'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useGoBack } from '@/hooks/useGoBack'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { AdditionalServiceResponse, BusinessPriceMode, DealerContextResponse, LensCatalogItem, RxOrderResponse, TechnicalLimitResponse } from '@/types/order'
import { formatCurrency, formatDate, formatDateTime } from '@/utils/format'
import { getVietnamToday } from '@/utils/zenoptic/dateOnly.mjs'
import { SelectField, TextInput } from '../components/RxFormFields'
import { emptyForm, fromOrder, toRequest, type FormState, type ItemState } from '../components/rxOrderFormState'
import { LensItemCard } from '../components/RxLensItemCard'
import { RxAdditionalServices } from '../components/RxAdditionalServices'
import { OrderChangedFields } from '../components/OrderChangedFields'
import { referenceData, referenceMessage, serviceAnalysis, validateReference } from '../utils/referenceOrder'
import { LENS_LEVELS, resolveLens } from '../constants/rxOrderRules'
import { useOrder } from '../hooks/useOrders'
import { useOrderFormData, useResubmitOrder, useSaveDraft, useSubmitOrder } from '../hooks/useOrderForm'

/** "new" = create or continue a draft; "returned" = edit a returned order and resubmit it (UC-DE-13). A recall (UC-DE-03) is a
 * reason only, sent from the order detail (RecallRequestDialog). */
type FormMode = 'new' | 'returned'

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
  const mode: FormMode = orderParam ? 'returned' : 'new'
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
  // MSG-DE-23: the order is no longer returned.
  if (draft.data && mode === 'returned' && draft.data.status !== EDITABLE_RETURNED_STATUS) return <>
    <PageHeader title={t('returned.title', { code: draft.data.orderCode })} back={back} />
    <EmptyState title={t('returned.notReturned', { code: draft.data.orderCode, status: t(`status.${draft.data.status}`) })} />
  </>
  return <OrderForm key={`${mode}-${formKey}`} mode={mode} draft={draft.data ?? null} lenses={data.lenses} services={data.services ?? []} limits={data.limits ?? []}
    dealer={data.dealer} salesDealerId={salesDealerId} dealerSlot={dealerSlot} />
}

/** The 4 steps of the reference RX order editor; validation keys say which step holds the field. */
const STEPS=['general','lens','fitting','review'] as const
const GENERAL_KEYS=new Set(['agent_code','business_pair_price','business_staff','customer_name','customer_phone','delivery_date','order_date','sales_staff','store_name','tax_code','retail_price','discount_percent','amount'])
const FITTING_KEYS=new Set(['frame_a','frame_b','frame_c','frame_d','fh_r','fh_l','bvd','panto','ztilt','additional_services','tinting_type','tinting_density','tinting_color_code','mirror_coating_color','service_code','gift'])
const stepOf=(key:string)=>GENERAL_KEYS.has(key)?0:FITTING_KEYS.has(key)?2:1
/** Price fields shown in the summary card (Sales business price), not in a step. */
const SUMMARY_KEYS=new Set(['business_pair_price','retail_price','discount_percent','amount'])
/** R/L values listed on the review step. */
const REVIEW_EYE_FIELDS=['sph','cyl','axis','addPower','pdFar','pdNear','quantity'] as const
type StepState='done'|'current'|'todo'|'error'

/** Steps of the order editor, above the form: number (or check when done), "Step n · state" and the step name. Tabs of the
 * editor panel (role tab), drawn as a progress line rather than buttons. */
function OrderStepper({current,states,onSelect,label}:{current:number;states:StepState[];onSelect:(index:number)=>void;label:string}){
 const {t}=useTranslation('orders')
 return <nav id="rx-stepper" className="rx-stepper" aria-label={label}><ol role="tablist">
  {STEPS.map((key,index)=><li key={key} role="presentation" className="rx-stepper__item" data-state={states[index]}>
   <button type="button" role="tab" id={`rx-tab-${key}`} aria-selected={index===current} aria-controls="rx-step" className="rx-stepper__tab" onClick={()=>onSelect(index)}>
    <span className="rx-stepper__dot" aria-hidden="true">{states[index]==='done'?<Check size={16} strokeWidth={3}/>:index+1}</span>
    <span className="rx-stepper__text">
     <span className="rx-stepper__caption">{t('reference.stepCaption',{n:index+1})} · {t(`reference.stepState.${states[index]}`)}</span>
     <span className="rx-stepper__label">{t(`reference.steps.${key}`)}</span>
    </span>
   </button>
  </li>)}
 </ol></nav>
}

/** A titled group of fields in a step (blue title, short hint, responsive grid). */
function FormGroup({title,hint,children}:{title:string;hint?:string;children:ReactNode}){
 return <section className="rx-group"><div className="rx-group__head"><h3>{title}</h3>{hint&&<p>{hint}</p>}</div>
  <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">{children}</div></section>
}

/** One block of the review step with a link back to the step that holds it. */
function ReviewBlock({title,editLabel,onEdit,children}:{title:string;editLabel:string;onEdit:()=>void;children:ReactNode}){
 return <section className="rx-review"><div className="rx-review__head"><h3>{title}</h3><Button size="sm" variant="outline" onPress={onEdit}>{editLabel}</Button></div>{children}</section>
}
function ReviewItem({label,value}:{label:string;value:string}){
 const {t}=useTranslation('orders')
 return <div><dt>{label}</dt><dd data-empty={!value||undefined}>{value||t('reference.notEntered')}</dd></div>
}

interface OrderFormProps {
 draft:RxOrderResponse|null; lenses:LensCatalogItem[]; services:AdditionalServiceResponse[]
 limits:TechnicalLimitResponse[]; dealer:DealerContextResponse; mode:FormMode
 salesDealerId?:number; dealerSlot?:ReactNode
}
function OrderForm({draft,lenses,services,dealer,mode,salesDealerId,dealerSlot}:OrderFormProps){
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
 // Steps the user has opened; a draft or returned order opens with every step visited.
 const [visited,setVisited]=useState<number[]>(()=>draft?[0,1,2,3]:[0])
 const [creditOpen,setCreditOpen]=useState(false)
 // GBR-CM-19: reason of a Sales discount above the permitted maximum (MSG-CM-22), sent with the submission.
 const [discountOpen,setDiscountOpen]=useState(false)
 const [discountReason,setDiscountReason]=useState('')
 const [discountReasonError,setDiscountReasonError]=useState<string|null>(null)
 // Returned mode: header read only (GBR-DE-12), confirmation before sending.
 const editing=mode!=='new'
 const [confirmOpen,setConfirmOpen]=useState(false)
 const [discardOpen,setDiscardOpen]=useState(false)
 // Content when the form opened: Cancel asks before discarding only when something changed (MSG-DE-22).
 const [initialForm]=useState(form)
 const saveDraft=useSaveDraft();const submitOrder=useSubmitOrder();const resubmitOrder=useResubmitOrder()
 const busy=saveDraft.isPending||submitOrder.isPending||resubmitOrder.isPending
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
 const discountApprovalReason=needsApproval?discountReason.trim():undefined
 const send=(creditApprovalConfirmed=false)=>{
   if(mode==='returned'&&draft){resubmitOrder.mutate({id:draft.id,body:{...body(),version:draft.version,creditApprovalConfirmed,discountApprovalReason}},{onSuccess:order=>{
     setCreditOpen(false);setConfirmOpen(false);showFeedback({key:`resubmit:${order.id}`,status:'success',message:t(resubmittedMessage(order),{code:order.orderCode})});navigate(detailPath,{replace:true})
   },onError:error=>{setConfirmOpen(false);setCreditOpen(error instanceof ApiError&&error.code==='CREDIT_APPROVAL_CONFIRMATION_REQUIRED');setDiscountOpen(error instanceof ApiError&&error.code==='DISCOUNT_APPROVAL_REASON_REQUIRED')}});return}
   submitOrder.mutate({id:draftId,body:body(),submit:{creditApprovalConfirmed,discountApprovalReason}},{onSuccess:order=>{
   setCreditOpen(false);showFeedback({key:`submit:${order.id}`,status:'success',message:t(order.holdCredit||order.holdDiscount?'form.messages.submittedOnHold':'form.messages.submitted',{code:order.orderCode})});navigate(ROUTES.ORDERS,{replace:true})
 },onError:error=>{const id=(error as {draftId?:number}).draftId;if(id)remember(id);setCreditOpen(error instanceof ApiError&&error.code==='CREDIT_APPROVAL_CONFIRMATION_REQUIRED');setDiscountOpen(error instanceof ApiError&&error.code==='DISCOUNT_APPROVAL_REASON_REQUIRED')}})
 }
 const check=()=>{
   setShowErrors(true)
   if(branchError||pricingError||errors.some(row=>Object.keys(row).length)){
     setReviewed(null);showFeedback({key:`invalid:${++feedbackSequence.current}`,status:'danger',message:branchError??pricingError??referenceMessage(Object.values(errors.find(row=>Object.keys(row).length)??{})[0],i18n.language)??t('form.messages.fixErrors')})
     const firstKey=branchError?'store_name':pricingError?'discount_percent':Object.keys(errors.find(row=>Object.keys(row).length)??{})[0]??''
     setStep(firstKey?stepOf(firstKey):STEPS.length-1)
     window.setTimeout(()=>{const first=document.querySelector<HTMLElement>('[aria-invalid="true"], [data-invalid="true"]');first?.focus();first?.scrollIntoView({block:'center',behavior:window.matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth'})},60);return
   }
   if(!isReviewed){setReviewed({form,lenses,services});showFeedback({key:`review:${++feedbackSequence.current}`,status:'success',message:t('reference.reviewReady')});return}
   if(needsApproval&&!discountReason.trim()){setDiscountReasonError(null);setDiscountOpen(true);return}
   if(editing){setConfirmOpen(true);return}
   send()
 }
 // Cancel / Discard: back to the screen the form was opened from (the order detail when opened directly).
 const cancel=()=>{if(form!==initialForm)setDiscardOpen(true);else goBack(detailPath)}
 const reset=()=>{setForm({...emptyForm(dealer.branchId),contactAddress:dealer.branches.find(branch=>branch.id===dealer.branchId)?.address??dealer.address??'',contactPhone:dealer.phone??'',taxCode:dealer.taxCode??''});setReviewed(null);setShowErrors(false);setDraftId(null);setParams({}, {replace:true,state:{fromForm:true}})}
 const first=form.items[0]
 const reduceMotion=()=>window.matchMedia('(prefers-reduced-motion: reduce)').matches
 /** Changes step; scrolls back to the stepper only when it is out of view (e.g. "Next" at the bottom of a long step),
  * so clicking a step at the top does not move the page. */
 const goto=(next:number)=>{setDirection(next>=step?1:-1);setStep(next);setVisited(prev=>prev.includes(next)?prev:[...prev,next])
   const stepper=document.getElementById('rx-stepper');if(stepper&&stepper.getBoundingClientRect().top<0)stepper.scrollIntoView({block:'start',behavior:reduceMotion()?'auto':'smooth'})}
 const fieldError=(key:string)=>referenceMessage(header[key],i18n.language)
 const selectedBranch=dealer.branches.find(branch=>String(branch.id)===form.branchId)
 const unitLens=lensOf(first)
 const actionError=saveDraft.error??submitOrder.error??resubmitOrder.error
 const lensReady=form.items.every(item=>lensOf(item))
 const changes=mode==='returned'&&draft?.returnedContent?returnedOrderChanges(draft.returnedContent,body(),{
   lens:id=>lenses.find(lens=>lens.id===id)?.nameDaisy??String(id),service:id=>services.find(service=>service.id===id)?.serviceName??String(id),
   branch:id=>id===null?null:dealer.branches.find(branch=>branch.id===id)?.nameBranch??String(id),urgent:flag=>t(flag?'changed.urgentYes':'changed.urgentNo'),
 },sales):[]
 const returnInfo=draft?.returnInfo
 const branchName=(editing?draft?.branchName:undefined)??selectedBranch?.nameBranch??(headOffice&&dealer.branches.length>0?'':dealer.dealerName)
 const firstChoice=resolveLens(lenses,first.choice).choice
 // Step state: error after "Check" when a field of the step is invalid (prices live in the summary card, not a step);
 // done once visited and valid (the lens step also needs a decided lens; the review step needs the check).
 const stepHasError=(index:number)=>(index===0&&!!branchError)||Object.keys(header).some(key=>!SUMMARY_KEYS.has(key)&&stepOf(key)===index)
 const stepStates=STEPS.map((_,index):StepState=>showErrors&&stepHasError(index)?'error':index===step?'current'
   :visited.includes(index)&&(index===STEPS.length-1?isReviewed:!stepHasError(index)&&(index!==1||lensReady))?'done':'todo')
 return <>
  <PageHeader title={mode==='returned'?t('returned.title',{code:draft?.orderCode}):t(draft?'form.titleDraft':'form.title')}
    description={mode==='returned'?t('returned.description'):t('reference.description')} back={editing?{to:detailPath,label:t('returned.backToOrder')}:undefined}/>
  {actionError&&!creditOpen&&<FeedbackNotice status="danger" message={errorMessage(actionError)} eventKey={saveDraft.submittedAt+submitOrder.submittedAt+resubmitOrder.submittedAt}/>}
  {mode==='returned'&&<div className="mb-5 grid gap-3"><Alert status="warning"><Alert.Indicator/><Alert.Content><Alert.Title>{t('detail.returnedTitle')}</Alert.Title>
    <Alert.Description><span className="block whitespace-pre-line">{returnInfo?.reason??draft?.returnReason??'-'}</span>
     {returnInfo&&<span className="mt-1 block text-xs">{t(`changed.source.${returnInfo.source}`)} · {t('changed.returnedBy',{by:returnInfo.by,at:formatDateTime(returnInfo.at)})}</span>}</Alert.Description></Alert.Content></Alert>
   {draft?.returnedContent&&<Section title={t('changed.title')} description={changes.length?t('changed.count',{count:changes.length}):undefined}>
    <div aria-live="polite"><OrderChangedFields rows={changes} emptyText={t('changed.none')}/></div></Section>}</div>}
  <OrderStepper current={step} states={stepStates} onSelect={goto} label={t('reference.navigation')}/>
  <div className="rx-layout">
  <Section id="rx-editor" className="rx-editor">
   <motion.div key={step} id="rx-step" role="tabpanel" aria-labelledby={`rx-tab-${STEPS[step]}`} className="grid min-w-0 gap-8"
    initial={{opacity:0,x:18*direction}} animate={{opacity:1,x:0}} transition={{duration:0.36,ease:[0.16,1,0.3,1]}}>
   {/* User 16/11: one group as before (not split); the prices moved to the summary card. */}
   {step===0&&<div id="create-order-general"><FormGroup title={t('reference.general')} hint={t('reference.customerHint')}>
     <TextInput label={t('form.header.customer')} value={form.customerName} maxLength={CUSTOMER_NAME_MAX} forceError={showErrors} error={fieldError('customer_name')} onChange={value=>set('customerName',value)}/>
     {dealerSlot&&!editing?<div>{dealerSlot}</div>:<TextInput label={t('reference.assignedDealer')} value={dealer.dealerName} isReadOnly onChange={()=>{}}/>}
     <TextInput label={t('reference.dealerCode')} value={dealer.dealerCode} isReadOnly maxLength={100} onChange={()=>{}}/>
     {headOffice&&dealer.branches.length>0&&!editing?<SelectField label={t('form.header.branch')} value={form.branchId} isRequired placeholder={t('form.header.chooseBranch')} error={showErrors?branchError:undefined}
       options={dealer.branches.map(branch=>({id:String(branch.id),label:`${branch.nameBranch} (${branch.branchCode})`}))}
       onChange={value=>change({...form,branchId:value,contactAddress:dealer.branches.find(branch=>String(branch.id)===value)?.address??dealer.address??''})}/>
      :<TextInput label={t('reference.store')} value={branchName} isReadOnly isRequired onChange={()=>{}}/>}
     <div><TextInput label={t('form.header.address')} value={form.contactAddress} isReadOnly={!!(selectedBranch?.address??dealer.address)} forceError={showErrors} onChange={value=>set('contactAddress',value)}/></div>
     <TextInput label={t('form.header.phone')} value={form.contactPhone} maxLength={CUSTOMER_PHONE_MAX} isReadOnly={!!dealer.phone} forceError={showErrors} error={fieldError('customer_phone')} onChange={value=>set('contactPhone',value)}/>
     <TextInput label={t('form.header.taxCode')} value={form.taxCode} maxLength={50} isReadOnly={!!dealer.taxCode} isRequired forceError={showErrors} error={fieldError('tax_code')} onChange={value=>set('taxCode',value)}/>
     {/* Order date and due date side by side (user 16/11). */}
     <div className="flex flex-wrap items-start gap-5 sm:col-span-2">
       <DateInput label={t('form.header.orderDate')} value={getVietnamToday()} isDisabled isRequired onChange={()=>{}}/>
       <DateInput label={t('form.header.expectedDate')} value={form.expectedDate} min={getVietnamToday()} isRequired isInvalid={showErrors&&!!header.delivery_date} errorMessage={showErrors?fieldError('delivery_date'):undefined} onChange={value=>set('expectedDate',value)}/>
     </div>
     <TextInput label={t('form.header.sales')} value={dealer.salesName??''} isReadOnly maxLength={100} forceError={showErrors} error={fieldError('business_staff')} onChange={()=>{}}/>
     <TextInput label={t('form.header.storeStaff')} value={form.storeStaffName} maxLength={STORE_STAFF_MAX} isRequired={!sales&&dealer.dealerCode==='41001'} forceError={showErrors} error={fieldError('sales_staff')} placeholder={t('reference.staffPlaceholder')} onChange={value=>set('storeStaffName',value)}/>
   </FormGroup></div>}
   {/* User 16/11: one lens pair per order (MAX_ORDER_ITEMS = 1), no "add pair"; more pairs go into a new order. */}
   {(step===1||step===2)&&form.items.map((item,index)=><LensItemCard key={item.key} part={step===1?'lens':'fitting'} item={item} lenses={lenses} errors={errors[index]??{}} warnings={analysis.rows[index]?.technical.warnings??{}}
     showErrors={showErrors} onChange={item=>setItem(index,item)}/>)}
   {step===2&&<RxAdditionalServices form={form} services={services} analysis={analysis} errors={errors} showErrors={showErrors} setItem={setItem} setField={set} setServices={ids=>change({...form,serviceIds:ids,...(!ids.some(id=>services.find(s=>s.id===id)?.serviceCode==='MIRROR')?{mirrorColor:''}:{})})}/>}
   {step===3&&<div id="create-order-summary" className="grid gap-6">
    <ReviewBlock title={t('reference.reviewGeneral')} editLabel={t('reference.editStep')} onEdit={()=>goto(0)}>
     <dl className="rx-review-grid">
      <ReviewItem label={t('form.header.customer')} value={form.customerName}/>
      <ReviewItem label={t('reference.store')} value={branchName}/>
      <ReviewItem label={t('form.header.phone')} value={form.contactPhone}/>
      <ReviewItem label={t('form.header.address')} value={form.contactAddress}/>
      <ReviewItem label={t('form.header.orderDate')} value={formatDate(getVietnamToday())}/>
      <ReviewItem label={t('form.header.expectedDate')} value={form.expectedDate?formatDate(form.expectedDate):''}/>
      <ReviewItem label={t('form.header.sales')} value={dealer.salesName??''}/>
      <ReviewItem label={t('form.header.storeStaff')} value={form.storeStaffName}/>
     </dl>
    </ReviewBlock>
    <ReviewBlock title={t('reference.reviewLens')} editLabel={t('reference.editStep')} onEdit={()=>goto(1)}>
     <p className="rx-review__lens">{unitLens?unitLens.nameDaisy||unitLens.nameLw:t('reference.summaryNoLens')}</p>
     <dl className="rx-review-grid">
      {LENS_LEVELS.map(level=><ReviewItem key={level} label={t(`form.lens.${level}`)} value={firstChoice[level]===''?t('reference.notApplicable'):firstChoice[level]??''}/>)}
      {first.corridor&&<ReviewItem label={t('form.lens.corridor')} value={first.corridor}/>}
     </dl>
    </ReviewBlock>
    <ReviewBlock title={t('reference.reviewRx')} editLabel={t('reference.editStep')} onEdit={()=>goto(1)}>
     <div className="overflow-x-auto" role="region" aria-label={t('reference.reviewRx')} tabIndex={0}>
      <table className="power-table rx-review-table"><thead><tr><th scope="col">{t('form.eye.side')}</th>{REVIEW_EYE_FIELDS.map(field=><th key={field} scope="col">{t(`form.eye.${field}`)}</th>)}</tr></thead>
       <tbody>{(['R','L'] as const).map(side=><tr key={side}><th scope="row">{side}</th>
        {first.eyes[side].quantity==='0'?<td colSpan={REVIEW_EYE_FIELDS.length} className="text-muted">{t('reference.eyeSkipped')}</td>
         :REVIEW_EYE_FIELDS.map(field=><td key={field} className="tabular-nums">{first.eyes[side][field]||(field==='quantity'?'1':'-')}</td>)}
       </tr>)}</tbody></table>
     </div>
    </ReviewBlock>
    <ReviewBlock title={t('reference.reviewFitting')} editLabel={t('reference.editStep')} onEdit={()=>goto(2)}>
     <dl className="rx-review-grid">
      <ReviewItem label={t('form.frame.frameType')} value={first.frameType?t(`form.frameTypes.${first.frameType}`):''}/>
      <ReviewItem label={t('form.frame.lensShape')} value={first.lensShape?t(`form.shapes.${first.lensShape}`):''}/>
      <ReviewItem label={t('form.tint.type')} value={first.tintType?t(`form.tint.types.${first.tintType}`):t('form.tint.none')}/>
      <ReviewItem label={t('reference.serviceTotal')} value={analysis.lines.map(line=>line.service.serviceName).join(', ')||t('reference.noServices')}/>
     </dl>
    </ReviewBlock>
    <Section id="create-order-notes" title={t('reference.notes')}>
     {form.expectedDate&&Math.round((Date.parse(form.expectedDate)-Date.parse(getVietnamToday()))/86400000)<=2&&<div className="mb-4"><Alert status="warning"><Alert.Indicator/><Alert.Content><Alert.Description>{t('reference.dueSoon',{date:form.expectedDate})}</Alert.Description></Alert.Content></Alert></div>}
     <TextInput label={t('form.notes.note')} value={form.note} multiline maxLength={ORDER_NOTE_MAX} onChange={value=>set('note',value)}/>
    </Section>
   </div>}
   </motion.div>
   <div className="rx-step-nav">
    {step>0&&<Button variant="outline" onPress={()=>goto(step-1)}><ArrowLeft size={16} aria-hidden/>{t(`reference.steps.${STEPS[step-1]}`)}</Button>}
    <span className="flex-1"/>
    {step<STEPS.length-1&&<Button variant="primary" onPress={()=>goto(step+1)}>{t(`reference.steps.${STEPS[step+1]}`)}<ArrowRight size={16} aria-hidden/></Button>}
   </div>
  </Section>
  <aside className="rx-summary order-summary" aria-label={t('reference.summary')}>
   <Section title={t('reference.summary')}>
    <div className="rx-summary__lens">
     <span className="rx-summary__label">{t('reference.summaryLens')}</span>
     <strong>{unitLens?unitLens.nameDaisy||unitLens.nameLw:t('reference.summaryNoLens')}</strong>
     {unitLens&&<span className="text-sm tabular-nums text-muted">{t('reference.reviewEyes',{r:first.eyes.R.quantity||'1',l:first.eyes.L.quantity||'1'})}</span>}
    </div>
    <dl className="rx-summary__rows">
     <div><dt>{t('reference.pairPrice')}</dt><dd>{unitLens?formatCurrency(unitLens.unitPricePair):'-'}</dd></div>
     <div><dt>{t('reference.unitPrice')}</dt><dd>{unitLens?formatCurrency(unitLens.unitPriceSingle):'-'}</dd></div>
     {analysis.lines.length?analysis.lines.map(line=><div key={line.service.id}><dt>{line.service.serviceName}{line.quantity>1?` × ${line.quantity}`:''}</dt><dd>{formatCurrency(line.amount)}</dd></div>)
      :<div><dt>{t('reference.serviceTotal')}</dt><dd className="font-normal text-muted">{t('reference.noServices')}</dd></div>}
    </dl>
    <div className="rx-summary__total" aria-live="polite"><span>{t('reference.retailTotal')}</span><strong className="tabular-nums">{lensReady?formatCurrency(retailEstimate):'-'}</strong></div>
    {sales&&<div className="grid gap-4">
     <SelectField label={t('reference.businessMode')} value={form.businessMode} isRequired options={BUSINESS_PRICE_MODES.map(id=>({id,label:t(`reference.businessModes.${id}`)}))}
       onChange={value=>set('businessMode',(value||'PERCENT') as BusinessPriceMode)}/>
     {form.businessMode==='PERCENT'&&<TextInput label={t('reference.businessDiscount')} value={form.discountPercent} inputMode="decimal" maxLength={6} isRequired forceError={showErrors} error={pricingError} onChange={value=>set('discountPercent',value)}/>}
     {form.businessMode==='AMOUNT'&&<TextInput label={t('reference.netAmount')} value={form.netAmount} inputMode="numeric" maxLength={13} isRequired forceError={showErrors} error={pricingError} onChange={value=>set('netAmount',value.replace(/[\s.,]/g,''))}/>}
     {form.businessMode==='GIFT'&&<TextInput label={t('reference.giftLabel')} value={t('reference.giftValue')} isReadOnly onChange={()=>{}}/>}
     <dl className="rx-summary__rows">
      <div><dt>{t('reference.equivalentDiscount')}</dt><dd>{salesPrice?`${salesPrice.discountPercent}%`:'-'}</dd></div>
      <div className="rx-summary__strong"><dt>{t('reference.orderTotal')}</dt><dd>{salesPrice?formatCurrency(salesPrice.total):'-'}</dd></div>
     </dl>
     {needsApproval&&<Alert status="warning"><Alert.Indicator/><Alert.Content><Alert.Description>{t('reference.overMax',{max:salesDiscountMax()})}</Alert.Description></Alert.Content></Alert>}
    </div>}
    <p className="rx-summary__note">{t(sales?'reference.salesPriceNote':'reference.retailOnly')}</p>
    <dl className="rx-summary__rows rx-summary__meta">
     <div><dt>{t('reference.summaryBranch')}</dt><dd>{branchName||'-'}</dd></div>
     <div><dt>{t('reference.summaryDue')}</dt><dd>{form.expectedDate?formatDate(form.expectedDate):'-'}</dd></div>
    </dl>
    <div className="rx-summary__actions">
     <p className="text-xs text-muted">{t(isReviewed?'reference.reviewedHint':'reference.checkHint')}</p>
     <Button variant="primary" className="w-full" isDisabled={busy} isPending={submitOrder.isPending||resubmitOrder.isPending} onPress={check}>
      {t(!isReviewed?'reference.check':mode==='returned'?'returned.resubmit':'reference.saveOrder')}</Button>
     <div className="grid grid-cols-2 gap-2">
      {editing?<><Button variant="outline" className="w-full" isDisabled={busy} onPress={cancel}>{t('form.actions.cancel')}</Button>
       {mode==='returned'&&<Button variant="outline" className="w-full" isDisabled={busy} isPending={saveDraft.isPending} onPress={saveReturned}>{t('form.actions.saveDraft')}</Button>}</>:<>
       <Button variant="outline" className="w-full" isDisabled={busy} isPending={saveDraft.isPending} onPress={save}>{t('form.actions.saveDraft')}</Button>
       <Button variant="danger-soft" className="w-full" isDisabled={busy} onPress={reset}>{t('reference.resetForm')}</Button></>}
     </div>
    </div>
   </Section>
  </aside>
  </div>
  <AppModal open={confirmOpen} onClose={()=>!busy&&setConfirmOpen(false)} title={t('returned.confirmTitle')}>
   <p className="text-sm">{t('returned.confirm',{code:draft?.orderCode})}</p>
   <div className="mt-6 flex justify-end gap-3"><Button variant="outline" isDisabled={busy} onPress={()=>setConfirmOpen(false)}>{t('form.actions.back')}</Button>
    <Button variant="primary" isPending={busy} onPress={()=>send()}>{t('returned.resubmit')}</Button></div>
  </AppModal>
  <AppModal open={discardOpen} onClose={()=>setDiscardOpen(false)} title={t('returned.discardTitle')}>
   <p className="text-sm">{t('returned.discard',{code:draft?.orderCode})}</p>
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
