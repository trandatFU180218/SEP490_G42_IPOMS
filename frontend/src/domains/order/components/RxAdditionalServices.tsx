import { TINT_COLOR_MAX } from '@/constants/orderRules'
import { Checkbox } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { Section } from '@/components/common/Section'
import type { AdditionalServiceResponse } from '@/types/order'
import { referenceMessage, type serviceAnalysis } from '../utils/referenceOrder'
import type { FormState, ItemState } from './rxOrderFormState'
import { SelectField, TextInput } from './RxFormFields'

interface Props {
 form:FormState; services:AdditionalServiceResponse[]; analysis:ReturnType<typeof serviceAnalysis>
 errors:Record<string,string>[]; showErrors:boolean
 setItem:(index:number,item:ItemState)=>void; setServices:(ids:number[])=>void
 setField:(field:'serviceCode'|'mirrorColor',value:string)=>void
}
export function RxAdditionalServices({form,services,analysis,errors,showErrors,setItem,setServices,setField}:Props){
 const {t,i18n}=useTranslation('orders')
 const hasMirror=services.some(service=>form.serviceIds.includes(service.id)&&service.serviceCode==='MIRROR')
 const hasEdging=services.some(service=>form.serviceIds.includes(service.id)&&/cắt tròng/i.test(service.referenceName??service.serviceName))
 const serviceError=errors.map(e=>e.additional_services).find(Boolean)
 return <Section id="create-order-services" className="scroll-mt-36" title={t('reference.services')}>
  <div className="grid gap-6">
   {form.items.map((item,index)=>{
    const blocked=analysis.rows[index]?.photo
    const needsDetails=['SOLID','GRADIENT'].includes(item.tintType)
    const error=(field:string)=>referenceMessage(errors[index]?.[field],i18n.language)
    return <div key={item.key}>
     {form.items.length>1&&<h3 className="mb-4 text-sm font-medium">{t('form.item.title',{n:index+1})}</h3>}
     <div className="grid gap-5 md:grid-cols-3">
      <SelectField label={t('form.tint.type')} value={item.tintType} allowClear clearLabel={t('reference.clearField',{field:t('form.tint.type')})} isDisabled={blocked}
       placeholder={blocked?t('reference.tintBlocked'):t('reference.selectTint')} options={['SOLID','GRADIENT','SAMPLE','PHOTO'].map(id=>({id,label:t(`form.tint.types.${id}`)}))}
       onChange={value=>setItem(index,{...item,tintType:value,...(!['SOLID','GRADIENT'].includes(value)?{tintColor:'',tintDensity:''}:{})})}/>
      <TextInput label={t('form.tint.density')} value={item.tintDensity} isDisabled={blocked||!needsDetails} isRequired={needsDetails} forceError={showErrors||needsDetails} inputMode="decimal"
       error={error('tinting_density')} placeholder={needsDetails?'%':t('reference.solidOnly')} onChange={value=>setItem(index,{...item,tintDensity:value})}/>
      <TextInput label={t('form.tint.color')} value={item.tintColor} isDisabled={blocked||!needsDetails} isRequired={needsDetails} forceError={showErrors||needsDetails} maxLength={TINT_COLOR_MAX}
       error={error('tinting_color_code')} placeholder={needsDetails?'TINT-001':t('reference.solidOnly')} onChange={value=>setItem(index,{...item,tintColor:value})}/>
     </div>
    </div>
   })}
   <fieldset>
    <legend className="mb-4 text-sm font-medium">{t('form.services.title')}</legend>
    <div className="grid items-start gap-x-8 gap-y-4 md:grid-cols-2">
     {services.map(service=>{
      const selected=form.serviceIds.includes(service.id)
      const disabled=!!service.tinting&&analysis.rows.some(row=>row.photo)
       ||service.serviceCode==='BLUE_RELAX'&&analysis.rows.some(row=>!row.photo)
       ||service.serviceCode==='OVER_LIMIT'&&!analysis.overCount||service.serviceCode==='SMART_MCOMP'&&!analysis.smartCount
      return <div key={service.id} className="min-w-0">
       <Checkbox isSelected={selected} isDisabled={disabled} onChange={checked=>setServices(checked?[...form.serviceIds,service.id]:form.serviceIds.filter(id=>id!==service.id))}>
        <Checkbox.Content><Checkbox.Control><Checkbox.Indicator/></Checkbox.Control><span className="text-sm">{t(`reference.serviceNames.${service.serviceCode}`,{defaultValue:service.serviceName})}</span></Checkbox.Content>
       </Checkbox>
       <p className="ml-7 mt-1 text-xs leading-relaxed text-muted">{t(`reference.serviceHints.${service.serviceCode}`)}</p>
       {(service.serviceCode==='OVER_LIMIT'&&selected||service.serviceCode==='SMART_MCOMP'&&selected)&&<p className="ml-7 mt-1 text-xs text-muted tabular-nums">{t('reference.affectedEyes',{count:service.serviceCode==='OVER_LIMIT'?analysis.overCount:analysis.smartCount})}</p>}
      </div>
     })}
    </div>
    {serviceError&&(showErrors||form.serviceIds.length>0)&&<p className="mt-4 text-sm text-danger" role="alert">{referenceMessage(serviceError,i18n.language)}</p>}
   </fieldset>
   <div className="grid gap-5 md:grid-cols-3">
    <TextInput label={t('form.services.mirrorColor')} value={form.mirrorColor} isDisabled={!hasMirror} isRequired={hasMirror} forceError={showErrors||hasMirror} maxLength={100}
      error={referenceMessage(errors.map(e=>e.mirror_coating_color).find(Boolean),i18n.language)} onChange={value=>setField('mirrorColor',value)}/>
    {hasEdging&&<TextInput label={t('form.services.daisyCode')} value={form.serviceCode} isRequired forceError={showErrors||hasEdging} maxLength={100}
      error={referenceMessage(errors.map(e=>e.service_code).find(Boolean),i18n.language)} onChange={value=>setField('serviceCode',value)}/>}
   </div>
   <p className="text-xs text-muted">{t('reference.serviceRetailNote')}</p>
  </div>
 </Section>
}
