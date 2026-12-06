import { Button, Tabs } from '@heroui/react'
import { FileSpreadsheet } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { BlankRow, CatalogImportVersion, ConversionRow } from '@/types/catalog'
import { formatNumber } from '@/utils/format'
import { useBlankImport, useCatalogImports } from '@/domains/catalog/hooks/useCatalogAdmin'
import { ImportFileDialog } from '../components/ImportFileDialog'
import { DateTime } from '@/components/common/DateTime'

/**
 * Blank catalog and lens–blank conversion table (UC-SA-14, FILE-05): current version, earlier versions (read-only) and
 * the all-or-nothing import. The conversion table is the only source of the Lab Leader's blank suggestions (GBR-SA-01).
 */
export function BlankImportPage() {
  const { t } = useTranslation('admin')
  const errorMessage = useApiErrorMessage()
  const versions = useCatalogImports('BLANK')
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [tab, setTab] = useState<'blanks' | 'conversions'>('blanks')
  const [importing, setImporting] = useState(false)
  const current = versions.data?.find(row => row.isCurrent) ?? null
  const shownId = selectedId ?? current?.id ?? null
  const detail = useBlankImport(shownId)

  const versionColumns: DataTableColumn<CatalogImportVersion>[] = [
    {
      key: 'version',
      header: t('blanks.version'),
      cell: row => (
        <div className="flex items-center gap-2">
          <span className="font-semibold tabular-nums text-foreground">v{row.versionNo}</span>
          {row.isCurrent && <StatusBadge tone="success">{t('blanks.current')}</StatusBadge>}
        </div>
      ),
    },
    { key: 'file', header: t('blanks.file'), cell: row => row.fileName },
    {
      key: 'counts',
      header: t('blanks.counts'),
      className: 'text-right',
      cell: row => (
        <span className="tabular-nums">
          {formatNumber(row.blankCount)} / {formatNumber(row.conversionCount)}
        </span>
      ),
    },
    {
      key: 'by',
      header: t('blanks.importedBy'),
      cell: row => (
        <div className="grid">
          <span>{row.importedBy}</span>
          <small className="tabular-nums">
            <DateTime value={row.importedAt} />
          </small>
        </div>
      ),
    },
  ]
  const blankColumns: DataTableColumn<BlankRow>[] = [
    {
      key: 'code',
      header: t('blanks.blankCode'),
      cell: row => <span className="font-semibold tabular-nums text-foreground">{row.blankCode}</span>,
    },
    {
      key: 'index',
      header: t('products.index'),
      className: 'text-right',
      cell: row => <span className="tabular-nums">{row.refractiveIndex.toFixed(2)}</span>,
    },
    { key: 'material', header: t('products.material'), cell: row => `${row.materialName} · ${row.brandName}` },
    { key: 'base', header: 'Base', className: 'text-right', cell: row => <span className="tabular-nums">{row.base ?? '-'}</span> },
    { key: 'dia', header: 'Dia', className: 'text-right', cell: row => <span className="tabular-nums">{row.dia ?? '-'}</span> },
    { key: 'type', header: t('blanks.type'), cell: row => row.blankType },
  ]
  const conversionColumns: DataTableColumn<ConversionRow>[] = [
    {
      key: 'daisy',
      header: t('products.daisyCode'),
      cell: row => <span className="font-semibold tabular-nums text-foreground">{row.daisyCode}</span>,
    },
    { key: 'name', header: t('products.name'), wrap: true, cell: row => row.nameDaisy },
    { key: 'blank', header: t('blanks.blankCode'), cell: row => <span className="tabular-nums">{row.blankCode}</span> },
  ]
  const error = versions.error ?? detail.error

  return (
    <>
      <PageHeader
        title={t('blanks.title')}
        description={t('blanks.description')}
        actions={
          <Button variant="primary" onPress={() => setImporting(true)}>
            <FileSpreadsheet size={15} aria-hidden="true" />
            {t('blanks.import')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={versions.errorUpdatedAt} />}
      <Section title={t('blanks.currentVersion')}>
        {current ? (
          <DescriptionList columns={4}>
            <DescriptionItem label={t('blanks.version')}>
              <span className="tabular-nums">v{current.versionNo}</span>
            </DescriptionItem>
            <DescriptionItem label={t('blanks.importedBy')}>{current.importedBy}</DescriptionItem>
            <DescriptionItem label={t('blanks.importedAt')}>
              <span className="tabular-nums">
                <DateTime value={current.importedAt} />
              </span>
            </DescriptionItem>
            <DescriptionItem label={t('blanks.counts')}>
              <span className="tabular-nums">
                {formatNumber(current.blankCount)} / {formatNumber(current.conversionCount)}
              </span>
            </DescriptionItem>
          </DescriptionList>
        ) : (
          <p className="text-sm text-muted">{versions.isLoading ? t('loading') : t('blanks.noVersion')}</p>
        )}
      </Section>
      <Section title={t('blanks.versions')} flush>
        <DataTable
          columns={versionColumns}
          data={versions.data}
          getRowKey={row => row.id}
          isLoading={versions.isLoading}
          label={t('blanks.versions')}
          selectedKey={shownId}
          onRowClick={row => setSelectedId(row.id)}
        />
      </Section>
      {detail.data && (
        <Section
          title={t('blanks.versionDetail', { version: detail.data.versionNo })}
          description={detail.data.isCurrent ? undefined : t('blanks.readOnly')}
        >
          <Tabs selectedKey={tab} onSelectionChange={key => setTab(key as 'blanks' | 'conversions')}>
            <Tabs.ListContainer className="mb-4">
              <Tabs.List aria-label={t('blanks.versionDetail', { version: detail.data.versionNo })}>
                <Tabs.Tab id="blanks">
                  {t('blanks.blanksTab', { count: detail.data.blanks.length })}
                  <Tabs.Indicator />
                </Tabs.Tab>
                <Tabs.Tab id="conversions">
                  {t('blanks.conversionsTab', { count: detail.data.conversions.length })}
                  <Tabs.Indicator />
                </Tabs.Tab>
              </Tabs.List>
            </Tabs.ListContainer>
          </Tabs>
          {tab === 'blanks' ? (
            <DataTable
              columns={blankColumns}
              data={detail.data.blanks}
              getRowKey={row => row.blankCode}
              label={t('blanks.blanksTab', { count: detail.data.blanks.length })}
            />
          ) : (
            <DataTable
              columns={conversionColumns}
              data={detail.data.conversions}
              getRowKey={row => `${row.daisyCode}-${row.blankCode}`}
              label={t('blanks.conversionsTab', { count: detail.data.conversions.length })}
            />
          )}
        </Section>
      )}
      {importing && (
        <ImportFileDialog
          type="BLANK"
          onClose={() => {
            setImporting(false)
            setSelectedId(null)
          }}
        />
      )}
    </>
  )
}
