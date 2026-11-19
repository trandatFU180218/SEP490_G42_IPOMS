import { Button } from '@heroui/react'
import { X } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect, type FilterOption } from '@/components/common/FilterSelect'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { FilterBar } from '@/components/common/Toolbar'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { BlankType, LensProductResponse } from '@/types/catalog'
import type { BlankSuggestionResponse } from '@/types/production'
import { formatCurrency, formatNumber } from '@/utils/format'
import { BLANK_TYPES, LOOKUP_DIAS, LOOKUP_KEYWORD_MAX, lookupTag, parseBlankDecimal } from '../constants/catalogPolicy'
import { useLookupAttributes, useLookupBlanks, useLookupLenses, useMappedBlanks } from '../hooks/useLensBlankLookup'

const ALL = 'ALL'
const PAGE_SIZE = 20
type Shared = { index: string; material: string; color: string; feature: string }
type LensFilters = { keyword: string; lensType: string; design: string; coating: string }
type BlankFilters = { keyword: string; dia: string; base: string; add: string; brand: string; blankType: string }
const SHARED: Shared = { index: ALL, material: ALL, color: ALL, feature: ALL }
const LENS: LensFilters = { keyword: '', lensType: ALL, design: ALL, coating: ALL }
const BLANK: BlankFilters = { keyword: '', dia: ALL, base: '', add: '', brand: ALL, blankType: ALL }
const idOf = (value: string) => (value === ALL ? undefined : Number(value))
const changed = <T extends object>(value: T, initial: T) => (Object.keys(initial) as (keyof T)[]).some(key => value[key] !== initial[key])

/**
 * Look Up Finished Lenses and Blanks (UC-DR-09, GBR-DR-12), internal roles only (Director, Accountant, CS, Lab Leader;
 * dealers get 403). Shared filters (index, material, colour, feature) apply to both lists, finished-lens filters to the
 * finished lenses, blank filters to the blanks. Selecting a finished lens shows the blanks mapped to it in the current
 * version of the conversion table. Tags: "No price" (cannot be ordered) and "Not for sale" (price but no blank).
 * `showPrice`: false for the Lab Leader (file 00 §2: factory roles never see prices; the server omits them too).
 * PENDING: the blank table (DB V11) has no colour / feature, so those two shared filters apply to finished lenses only.
 */
export function LensBlankLookupPage({ showPrice = true }: { showPrice?: boolean }) {
  const { t } = useTranslation('catalog'); const errorMessage = useApiErrorMessage()
  const [shared, setShared] = useState(SHARED)
  const [lens, setLens] = useState(LENS)
  const [blank, setBlank] = useState(BLANK)
  const [lensPage, setLensPage] = useState(0)
  const [blankPage, setBlankPage] = useState(0)
  const [selected, setSelected] = useState<LensProductResponse | null>(null)
  const attributes = useLookupAttributes()
  // User 19/11: the label of each filter is hidden, so its first option names it ("Tất cả chiết suất", not "Tất cả").
  const allOf = (label: string) => t('allOf', { field: label.toLocaleLowerCase('vi') })
  const options = (rows: { id: number; name: string }[] | undefined, allLabel: string): FilterOption[] =>
    [{ id: ALL, label: allLabel }, ...(rows ?? []).map(row => ({ id: String(row.id), label: row.name }))]

  // Changing a filter returns its list (both for a shared filter) to page 1 (GBR-CM-21).
  const updateShared = (patch: Partial<Shared>) => { setShared(value => ({ ...value, ...patch })); setLensPage(0); setBlankPage(0); setSelected(null) }
  const updateLens = (patch: Partial<LensFilters>) => { setLens(value => ({ ...value, ...patch })); setLensPage(0); setSelected(null) }
  const updateBlank = (patch: Partial<BlankFilters>) => { setBlank(value => ({ ...value, ...patch })); setBlankPage(0) }
  const clearAll = () => { setShared(SHARED); setLens(LENS); setBlank(BLANK); setLensPage(0); setBlankPage(0); setSelected(null) }

  const baseValue = parseBlankDecimal(blank.base), addValue = parseBlankDecimal(blank.add)
  const baseError = blank.base.trim() && baseValue === undefined ? t('validation.decimal') : undefined
  const addError = blank.add.trim() && addValue === undefined ? t('validation.decimal') : undefined
  const lenses = useLookupLenses({
    keyword: lens.keyword.trim() || undefined, lensTypeId: idOf(lens.lensType), designId: idOf(lens.design), coatingId: idOf(lens.coating),
    refractiveIndexId: idOf(shared.index), materialId: idOf(shared.material), colorId: idOf(shared.color), colorFeatureId: idOf(shared.feature),
    page: lensPage, size: PAGE_SIZE,
  })
  const blanks = useLookupBlanks({
    keyword: blank.keyword.trim() || undefined, refractiveIndexId: idOf(shared.index), materialId: idOf(shared.material),
    dia: idOf(blank.dia), base: baseValue, addPower: addValue, brandId: idOf(blank.brand),
    blankType: blank.blankType === ALL ? undefined : blank.blankType as BlankType, page: blankPage, size: PAGE_SIZE,
  })
  const mapped = useMappedBlanks(selected?.id ?? null)
  const anyChanged = changed(shared, SHARED) || changed(lens, LENS) || changed(blank, BLANK)
  const error = attributes.error ?? lenses.error ?? blanks.error ?? mapped.error

  const lensColumns: DataTableColumn<LensProductResponse>[] = [
    { key: 'code', header: t('lenses.code'), cell: row => <div className="grid"><span className="font-semibold tabular-nums text-foreground">{row.daisyCode}</span>
      {row.lwCode && <small className="tabular-nums">{row.lwCode}</small>}</div> },
    { key: 'name', header: t('lenses.name'), wrap: true, cell: row => <div className="grid gap-1"><span>{row.nameDaisy}</span>
      {lookupTag(row) && <span><StatusBadge tone={lookupTag(row) === 'NO_PRICE' ? 'warning' : 'neutral'}>{t(`tag.${lookupTag(row)}`)}</StatusBadge></span>}</div> },
    { key: 'type', header: t('lenses.lensType'), cell: row => row.lensTypeName },
    { key: 'design', header: t('lenses.design'), cell: row => row.designName },
    { key: 'index', header: t('shared.index'), cell: row => <span className="tabular-nums">{row.refractiveIndexName}</span> },
    { key: 'material', header: t('shared.material'), cell: row => row.materialName },
    { key: 'color', header: t('shared.color'), cell: row => row.colorName ?? '-' },
    { key: 'feature', header: t('shared.feature'), cell: row => row.colorFeatureName ?? '-' },
    { key: 'coating', header: t('lenses.coating'), cell: row => row.coatingName ?? '-' },
    ...(showPrice ? [{ key: 'price', header: t('lenses.price'), className: 'text-right',
      cell: (row: LensProductResponse) => <span className="tabular-nums">{formatCurrency(row.retailPricePair)}</span> }] : []),
  ]
  const blankColumns: DataTableColumn<BlankSuggestionResponse>[] = [
    { key: 'code', header: t('blanks.code'), cell: row => <span className="font-semibold tabular-nums text-foreground">{row.blankCode}</span> },
    { key: 'index', header: t('shared.index'), cell: row => <span className="tabular-nums">{row.refractiveIndex?.toFixed(2) ?? '-'}</span> },
    { key: 'material', header: t('shared.material'), cell: row => row.material ?? '-' },
    { key: 'dia', header: t('blanks.dia'), className: 'text-right', cell: row => <span className="tabular-nums">{row.dia || '-'}</span> },
    { key: 'base', header: t('blanks.base'), className: 'text-right', cell: row => <span className="tabular-nums">{row.base == null ? '-' : formatNumber(row.base)}</span> },
    { key: 'add', header: t('blanks.add'), className: 'text-right', cell: row => <span className="tabular-nums">{row.addPower == null ? '-' : `+${row.addPower.toFixed(2)}`}</span> },
    { key: 'brand', header: t('blanks.brand'), cell: row => row.brand ?? '-' },
    { key: 'type', header: t('blanks.blankType'), cell: row => row.blankType ? t(`blankType.${row.blankType}`) : '-' },
  ]

  return <>
    <PageHeader title={t('title')} description={t('description')}
      actions={anyChanged ? <Button variant="ghost" onPress={clearAll}>{t('clearAll')}</Button> : undefined} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} />}
    <FilterBar label={t('shared.title')}>
      <FilterSelect label={t('shared.index')} value={shared.index} onChange={index => updateShared({ index })}
        options={[{ id: ALL, label: allOf(t('shared.index')) }, ...(attributes.data?.refractiveIndexes ?? []).map(row => ({ id: String(row.id), label: row.name }))]} />
      <FilterSelect label={t('shared.material')} value={shared.material} onChange={material => updateShared({ material })} options={options(attributes.data?.materials, allOf(t('shared.material')))} />
      <FilterSelect label={t('shared.color')} value={shared.color} onChange={color => updateShared({ color })} options={options(attributes.data?.colors, allOf(t('shared.color')))} />
      <FilterSelect label={t('shared.feature')} value={shared.feature} onChange={feature => updateShared({ feature })} options={options(attributes.data?.colorFeatures, allOf(t('shared.feature')))} />
      <p className="basis-full text-sm text-muted-foreground">{t('shared.hint')}</p>
    </FilterBar>

    <Section title={t('lenses.title')} description={t('lenses.description')} flush>
      <FilterBar label={t('lenses.filters')}>
        <SearchField className="flex-1 basis-[220px]" label={t('lenses.search')} maxLength={LOOKUP_KEYWORD_MAX} value={lens.keyword}
          onChange={event => updateLens({ keyword: event.target.value })} />
        <FilterSelect label={t('lenses.lensType')} value={lens.lensType} onChange={lensType => updateLens({ lensType })} options={options(attributes.data?.lensTypes, allOf(t('lenses.lensType')))} />
        <FilterSelect label={t('lenses.design')} value={lens.design} onChange={design => updateLens({ design })} options={options(attributes.data?.designs, allOf(t('lenses.design')))} />
        <FilterSelect label={t('lenses.coating')} value={lens.coating} onChange={coating => updateLens({ coating })} options={options(attributes.data?.coatings, allOf(t('lenses.coating')))} />
      </FilterBar>
      <DataTable columns={lensColumns} data={lenses.data?.content} getRowKey={row => row.id} isLoading={lenses.isLoading || lenses.isFetching} label={t('lenses.title')}
        emptyText={t('noMatches')} selectedKey={selected?.id ?? null} onRowClick={row => setSelected(current => (current?.id === row.id ? null : row))} />
      {lenses.data && <Pagination page={lenses.data.page} totalPages={lenses.data.totalPages} totalElements={lenses.data.totalElements} onPageChange={setLensPage} />}
    </Section>

    {selected && <Section title={t('mapped.title', { code: selected.daisyCode })} description={t('mapped.description')} flush
      actions={<Button variant="ghost" size="sm" onPress={() => setSelected(null)}><X className="size-4" aria-hidden="true" />{t('mapped.close')}</Button>}>
      <DataTable columns={blankColumns} data={mapped.data} getRowKey={row => row.id} isLoading={mapped.isLoading} label={t('mapped.title', { code: selected.daisyCode })}
        emptyText={lookupTag(selected) === 'NOT_FOR_SALE' ? t('mapped.notForSale') : t('mapped.empty')} />
    </Section>}

    <Section title={t('blanks.title')} description={t('blanks.description')} flush>
      <FilterBar label={t('blanks.filters')} className="items-start">
        <SearchField className="flex-1 basis-[200px]" label={t('blanks.search')} maxLength={30} value={blank.keyword}
          onChange={event => updateBlank({ keyword: event.target.value })} />
        <FilterSelect label={t('blanks.dia')} value={blank.dia} onChange={dia => updateBlank({ dia })}
          options={[{ id: ALL, label: allOf(t('blanks.dia')) }, ...LOOKUP_DIAS.map(value => ({ id: String(value), label: String(value) }))]} />
        <TextInput className="sm:w-28" hideLabel placeholder={t('blanks.base')} label={t('blanks.base')} value={blank.base} inputMode="decimal" maxLength={5} error={baseError} forceError={!!baseError}
          onChange={base => updateBlank({ base })} />
        <TextInput className="sm:w-28" hideLabel placeholder={t('blanks.add')} label={t('blanks.add')} value={blank.add} inputMode="decimal" maxLength={5} error={addError} forceError={!!addError}
          onChange={add => updateBlank({ add })} />
        <FilterSelect label={t('blanks.brand')} value={blank.brand} onChange={brand => updateBlank({ brand })} options={options(attributes.data?.brands, allOf(t('blanks.brand')))} />
        <FilterSelect label={t('blanks.blankType')} value={blank.blankType} onChange={blankType => updateBlank({ blankType })}
          options={[{ id: ALL, label: allOf(t('blanks.blankType')) }, ...BLANK_TYPES.map(id => ({ id, label: t(`blankType.${id}`) }))]} />
      </FilterBar>
      <DataTable columns={blankColumns} data={blanks.data?.content} getRowKey={row => row.id} isLoading={blanks.isLoading || blanks.isFetching} label={t('blanks.title')}
        emptyText={t('noMatches')} />
      {blanks.data && <Pagination page={blanks.data.page} totalPages={blanks.data.totalPages} totalElements={blanks.data.totalElements} onPageChange={setBlankPage} />}
    </Section>
  </>
}
