import { Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { Section } from '@/components/common/Section'
import type { EyeSide, FrameType, LensCatalogItem } from '@/types/order'
import { LENS_LEVELS, levelOptions, resolveLens, supportsCorridor, type EyeInput, type LensLevel, type RxField } from '../constants/rxOrderRules'
import { EYE_FIELDS, FRAME_KEYS, photochromic, referenceMessage } from '../utils/referenceOrder'
import { SelectField, TextInput } from './RxFormFields'
import { FRAME_FIELDS, type ItemState } from './rxOrderFormState'

const RX:readonly RxField[]=['sph','cyl','axis','addPower','pdFar','pdNear','decentration','base','dia','quantity']
const PRISM:readonly RxField[]=['prism','prismBaseIn','prismBaseOut','prismBaseUp','prismBaseDown']
const SIDES:readonly EyeSide[]=['R','L']
interface Props {
 index:number; item:ItemState; lenses:LensCatalogItem[]; errors:Record<string,string>; warnings:Record<string,string>
 showErrors:boolean; onChange:(item:ItemState)=>void; onRemove?:()=>void
 /** Which step of the order wizard: lens choice + R/L values, or frame and fitting. */
 part:'lens'|'fitting'
 /** The order has several pairs: show "Cặp tròng n" above each one. */
 multiple:boolean
}
export function LensItemCard({index,item,lenses,errors,warnings,showErrors,onChange,onRemove,part,multiple}:Props){
 const {t,i18n}=useTranslation('orders')
 const {choice,lens}=resolveLens(lenses,item.choice)
 const error=(key:string)=>referenceMessage(errors[key],i18n.language)
 const choose=(level:LensLevel,value:string)=>{
   const next={...choice,[level]:value ? value==='__none__'?'':value : undefined}
   const resolved=resolveLens(lenses,next)
   const nextLens=resolved.lens
   const nextType=resolved.choice.lensTypeName??''
   onChange({...item,choice:resolved.choice,corridor:/đa tròng|progressive|freeform/i.test(nextType)?item.corridor:'',
     ...(photochromic(nextLens??{polarxName:resolved.choice.polarxName??null})?{tintType:'',tintDensity:'',tintColor:''}:{})})
 }
 const setEye=(side:EyeSide,field:keyof EyeInput,value:string)=>{
   if(field==='quantity'&&value!==''&&!/^[0-3]$/.test(value))return
   onChange({...item,eyes:{...item.eyes,[side]:{...item.eyes[side],[field]:value}}})
 }
 const firstOpen=LENS_LEVELS.findIndex(level=>choice[level]===undefined)
 const config=(level:LensLevel)=>{
   const step=LENS_LEVELS.indexOf(level)
   const options=levelOptions(lenses,choice,level)
   const disabled=firstOpen>=0&&step>firstOpen
   const automatic=options.length===1&&choice[level]!==undefined
   const missing=LENS_LEVELS.find(key=>choice[key]===undefined)
   return <div key={level} className="min-w-0"><SelectField label={`${step+1}. ${t(`form.lens.${level}`)}`} value={choice[level]===''?'__none__':choice[level]??''}
     isRequired={!automatic} isDisabled={disabled||!options.length} allowClear clearLabel={t('reference.clearField',{field:t(`form.lens.${level}`)})}
     placeholder={disabled&&missing?t('reference.chooseFirst',{field:t(`form.lens.${missing}`)}):t('form.lens.choose')}
     options={options.map(value=>({id:value||'__none__',label:value||t(level==='coatingName'?'reference.fixedCoating':'reference.notApplicable')}))}
     error={showErrors&&level==='lensTypeName'?error('lens_type'):undefined} onChange={value=>choose(level,value)}/>
     <p className="mt-1 text-xs text-muted">{disabled&&missing?t('reference.chooseFirst',{field:t(`form.lens.${missing}`)}):automatic?t('reference.automatic'):t('reference.configHint')}</p>
   </div>
 }
 /** R/L values as a table: one row per eye, one column per value; flat inputs inside the grid (.power-table__input),
  * the column name is each input's accessible name together with the eye. Errors and warnings show under the input. */
 const eyeTable=(fields:readonly RxField[],label:string)=><div className="overflow-x-auto" role="region" aria-label={label} tabIndex={0}>
  <table className="power-table rx-eye-table"><thead><tr>
   <th scope="col">{t('form.eye.side')}</th>
   {fields.map(field=><th key={field} scope="col">{t(`form.eye.${field}`)}</th>)}
  </tr></thead><tbody>{SIDES.map(side=><tr key={side}>
   <th scope="row" aria-label={t(side==='R'?'reference.eyeR':'reference.eyeL')}>{side}</th>
   {fields.map(field=>{const key=`${side.toLowerCase()}_${EYE_FIELDS[field]}`;return <td key={field} className="power-table__input">
    <TextInput hideLabel label={`${side} ${t(`form.eye.${field}`)}`} value={item.eyes[side][field]}
     inputMode={['sph','cyl','addPower','prism'].includes(field)?'text':field==='quantity'||field==='axis'?'numeric':'decimal'} forceError={showErrors}
     maxLength={field==='quantity'?1:field==='prism'?50:field==='sph'||field==='cyl'||field==='addPower'?6:8} isDisabled={field!=='quantity'&&item.eyes[side].quantity==='0'}
     placeholder={['sph','cyl','addPower'].includes(field)?'0 / +2.00':undefined} error={error(key)} onChange={value=>setEye(side,field,value)}/>
    {warnings[key]&&!errors[key]&&<p className="px-2 pb-1 text-xs text-warning">{referenceMessage(warnings[key],i18n.language)}</p>}</td>})}
  </tr>)}</tbody></table></div>
 const frameTypes:FrameType[]=['FULL_RIM','RIMLESS','HALF_RIM','WRAP']
 const prefix=`rx-${item.key}`
 return <div className="grid min-w-0 gap-6">
   {multiple&&<div className="flex items-center justify-between"><h3>{t('form.item.title',{n:index+1})}</h3>{part==='lens'&&onRemove&&<Button variant="danger-soft" size="sm" onPress={onRemove}>{t('form.item.remove')}</Button>}</div>}
   {part==='lens'?<>
   <Section id={`${prefix}-design`} className="scroll-mt-36" title={t('reference.design')} actions={<Button size="sm" variant="outline" onPress={()=>onChange({...item,choice:{},corridor:''})}>{t('reference.resetConfig')}</Button>}>
    <p className="mb-4 text-sm text-muted">{t('reference.configProgress',{count:LENS_LEVELS.filter(level=>choice[level]!==undefined).length})}</p>
    <div className="grid gap-5 md:grid-cols-3">{(['lensTypeName','designName','visualPriorityName'] as const).map(config)}</div>
    <div className="mt-5 max-w-md"><TextInput label={t('form.lens.corridor')} value={item.corridor} isDisabled={!supportsCorridor(lens)&&!/đa tròng|progressive|freeform/i.test(choice.lensTypeName??'')} maxLength={50} placeholder={t('form.lens.corridorHint')} onChange={value=>onChange({...item,corridor:value})}/></div>
   </Section>
   <Section id={`${prefix}-material`} className="scroll-mt-36" title={t('reference.material')}><div className="grid gap-5 md:grid-cols-3">{(['refractiveIndex','materialName','coatingName','polarxName','colorName'] as const).map(config)}</div></Section>
   <Section id={`${prefix}-rx`} className="scroll-mt-36" title={t('reference.rx')}>
    <p className="mb-4 text-sm text-muted">{t('form.eye.hint')}</p>{eyeTable(RX,t('form.eye.title'))}
    <h3 className="mb-3 mt-6">{t('form.eye.prismTitle')}</h3>{eyeTable(PRISM,t('form.eye.prismTitle'))}
   </Section>
   </>:<>
   <Section id={`${prefix}-frame`} className="scroll-mt-36" title={t('reference.fitting')}>
    <div className="mb-6 grid gap-5 sm:grid-cols-2 lg:grid-cols-5">
     <SelectField label={t('form.frame.frameType')} value={item.frameType} allowClear clearLabel={t('reference.clearField',{field:t('form.frame.frameType')})} placeholder={t('form.lens.choose')} options={frameTypes.map(id=>({id,label:t(`form.frameTypes.${id}`)}))} onChange={value=>onChange({...item,frameType:value as FrameType|''})}/>
     <SelectField label={t('form.frame.lensShape')} value={item.lensShape} allowClear clearLabel={t('reference.clearField',{field:t('form.frame.lensShape')})} placeholder={t('form.lens.choose')} options={['ROUND','OVAL','SQUARE','POLYGON','CAT_EYE'].map(id=>({id,label:t(`form.shapes.${id}`)}))} onChange={value=>onChange({...item,lensShape:value})}/>
     {(['pantoscopicTilt','zTilt','bvd'] as const).map(field=><TextInput key={field} label={t(`form.frame.${field}`)} value={item.frame[field]} forceError={showErrors} error={error(FRAME_KEYS[field])} inputMode={field==='bvd'?'decimal':'text'} onChange={value=>onChange({...item,frame:{...item.frame,[field]:value}})}/>)}
    </div>
    {/* Frame measurements: one table row of flat inputs, same look as the R/L tables (column name = accessible name). */}
    <div className="overflow-x-auto" role="region" aria-label={t('form.frame.title',{defaultValue:t('reference.fitting')})} tabIndex={0}>
     <table className="power-table rx-eye-table"><thead><tr>{FRAME_FIELDS.slice(0,6).map(field=><th key={field} scope="col">{t(`form.frame.${field}`)}</th>)}</tr></thead>
      <tbody><tr>{FRAME_FIELDS.slice(0,6).map(field=><td key={field} className="power-table__input">
       <TextInput hideLabel label={t(`form.frame.${field}`)} value={item.frame[field]} inputMode="decimal" forceError={showErrors} error={error(FRAME_KEYS[field])}
        isDisabled={(field==='fhR'&&item.eyes.R.quantity==='0')||(field==='fhL'&&item.eyes.L.quantity==='0')} onChange={value=>onChange({...item,frame:{...item.frame,[field]:value}})}/></td>)}</tr></tbody>
     </table>
    </div>
   </Section>
   </>}
 </div>
}
