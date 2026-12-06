import { Alert, Button } from '@heroui/react'
import { Download, FileSpreadsheet, X } from 'lucide-react'
import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { StatusBadge } from '@/components/common/StatusBadge'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { CatalogImportResult, CatalogImportType, ImportRowResult } from '@/types/catalog'
import { AvailabilityBadge } from '@/domains/catalog/components/CatalogBadges'
import { IMPORT_FILE_MAX_BYTES } from '@/domains/catalog/constants/catalogPolicy'
import { useCatalogImport, useLensTemplateDownload } from '@/domains/catalog/hooks/useCatalogAdmin'

const ACTION_TONE = { ADD: 'success', CHANGE: 'info', REMOVE: 'warning', UNCHANGED: 'neutral' } as const

/**
 * Excel import wizard: pick a .xlsx file → Validate (dry run: row results, availability) → Import.
 * LENS (UC-SA-12, FILE-01): rows with errors are rejected, the valid rows are imported. PENDING: column mapping (step 3)
 * waits for the FILE-01 layout; the file is read with the fixed template.
 * BLANK (UC-SA-14, FILE-05): all-or-nothing; any row error (MSG-CM-19) disables Import; afterwards the priced lenses
 * without a blank are listed (MSG-CM-20).
 */
export function ImportFileDialog({ type, onClose }: { type: CatalogImportType; onClose: () => void }) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const run = useCatalogImport(type)
  const input = useRef<HTMLInputElement>(null)
  const [file, setFile] = useState<File | null>(null)
  const [fileError, setFileError] = useState<string | null>(null)
  const [preview, setPreview] = useState<CatalogImportResult | null>(null)
  const [done, setDone] = useState<CatalogImportResult | null>(null)
  const result = done ?? preview
  const hasErrors = !!preview?.rejected
  const nothing = !!preview && preview.added + preview.changed + preview.removed === 0
  const lensLive = type === 'LENS'
  const canImport = !!preview && !done && (type === 'BLANK' ? !hasErrors : !nothing) && (!lensLive || !hasErrors)

  // UC-SA-12: the FILE-01 template to fill (lens catalog only; the blank file FILE-05 has no template endpoint).
  const template = useLensTemplateDownload()
  const pick = (picked: File | undefined) => {
    setPreview(null)
    setDone(null)
    if (!picked) return
    if (!/\.xlsx$/i.test(picked.name)) {
      setFile(null)
      setFileError(t('import.fileType'))
      return
    }
    if (picked.size > IMPORT_FILE_MAX_BYTES) {
      setFile(null)
      setFileError(t('import.fileSize'))
      return
    }
    setFile(picked)
    setFileError(null)
  }
  const send = (dryRun: boolean) => {
    if (!file) {
      setFileError(t('import.fileRequired'))
      return
    }
    run.mutate(
      { file, dryRun },
      {
        onSuccess: value => {
          if (dryRun) {
            setPreview(value)
            return
          }
          setDone(value)
          notify('success', t('import.done', { version: value.version?.versionNo ?? '-' }))
        },
        onError: error => setFileError(errorMessage(error)),
      },
    )
  }

  const columns: DataTableColumn<ImportRowResult>[] = [
    {
      key: 'row',
      header: t('import.row'),
      cell: row => (
        <span className="tabular-nums">
          {row.sheet}
          {row.row ? ` · ${row.row}` : ''}
        </span>
      ),
    },
    {
      key: 'code',
      header: t('import.code'),
      cell: row => <span className="font-semibold tabular-nums text-foreground">{row.code || '-'}</span>,
    },
    { key: 'name', header: t('import.name'), cell: row => row.name },
    {
      key: 'action',
      header: t('import.action'),
      cell: row => <StatusBadge tone={ACTION_TONE[row.action]}>{t(`import.actions.${row.action}`)}</StatusBadge>,
    },
    ...(type === 'LENS'
      ? [
          {
            key: 'availability',
            header: t('products.availability'),
            wrap: true,
            cell: (row: ImportRowResult) =>
              row.availability ? (
                <div className="grid gap-1">
                  <AvailabilityBadge value={row.availability} />
                  {!!row.unavailableReasons?.length && (
                    <small>{row.unavailableReasons.map(reason => t(`unavailableReason.${reason}`)).join(', ')}</small>
                  )}
                </div>
              ) : (
                '-'
              ),
          },
        ]
      : []),
    {
      key: 'errors',
      header: t('import.errors'),
      wrap: true,
      cell: row => (row.errors.length ? <span className="text-danger">{row.errors.join(' ')}</span> : '-'),
    },
  ]

  return (
    <AppModal
      open
      size="lg"
      form
      dirty={!!file && !done}
      busy={run.isPending}
      onClose={onClose}
      title={t(`import.title.${type}`)}
      footer={
        <>
          <Button variant="outline" isDisabled={run.isPending} onPress={onClose}>
            {done ? t('close') : tc('cancel')}
          </Button>
          {!done && (
            <Button
              variant={preview ? 'outline' : 'primary'}
              isPending={run.isPending && !preview}
              isDisabled={!file || run.isPending}
              onPress={() => send(true)}
            >
              {t('import.validate')}
            </Button>
          )}
          {!done && preview && (
            <Button variant="primary" isPending={run.isPending} isDisabled={!canImport || run.isPending} onPress={() => send(false)}>
              {t('import.import')}
            </Button>
          )}
        </>
      }
    >
      <div className="grid gap-4">
        <p className="text-sm text-muted">{t(`import.requirements.${type}`)}</p>
        <div className="flex flex-wrap items-center gap-3">
          <input
            ref={input}
            type="file"
            accept=".xlsx,application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            className="sr-only"
            onChange={event => {
              pick(event.target.files?.[0])
              event.target.value = ''
            }}
          />
          <Button variant="outline" isDisabled={run.isPending || !!done} onPress={() => input.current?.click()}>
            <FileSpreadsheet size={15} aria-hidden="true" />
            {t('import.chooseFile')}
          </Button>
          {type === 'LENS' && (
            <Button
              variant="ghost"
              isPending={template.isPending}
              isDisabled={template.isPending}
              onPress={() => template.mutate(undefined, { onError: error => setFileError(errorMessage(error)) })}
            >
              <Download size={15} aria-hidden="true" />
              {t('import.downloadTemplate')}
            </Button>
          )}
          {file && (
            <span className="inline-flex items-center gap-2 text-sm">
              {file.name}
              {!done && (
                <Button
                  size="sm"
                  variant="ghost"
                  isIconOnly
                  aria-label={t('import.removeFile')}
                  onPress={() => {
                    setFile(null)
                    setPreview(null)
                  }}
                >
                  <X size={14} />
                </Button>
              )}
            </span>
          )}
        </div>
        {fileError && (
          <Alert status="danger">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{fileError}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        {result && (
          <>
            <DescriptionList columns={4}>
              <DescriptionItem label={t('import.actions.ADD')}>
                <span className="tabular-nums">{result.added}</span>
              </DescriptionItem>
              <DescriptionItem label={t('import.actions.CHANGE')}>
                <span className="tabular-nums">{result.changed}</span>
              </DescriptionItem>
              <DescriptionItem label={t('import.actions.REMOVE')}>
                <span className="tabular-nums">{result.removed}</span>
              </DescriptionItem>
              <DescriptionItem label={t('import.rejected')}>
                <span className="tabular-nums">{result.rejected}</span>
              </DescriptionItem>
            </DescriptionList>
            {preview && !done && hasErrors && (
              <Alert status={type === 'BLANK' ? 'danger' : 'warning'}>
                <Alert.Indicator />
                <Alert.Content>
                  <Alert.Description>{type === 'BLANK' ? t('import.blankHasErrors') : t('import.lensHasErrors')}</Alert.Description>
                </Alert.Content>
              </Alert>
            )}
            {preview && !done && nothing && !hasErrors && (
              <Alert status="accent">
                <Alert.Indicator />
                <Alert.Content>
                  <Alert.Description>{t('import.nothing')}</Alert.Description>
                </Alert.Content>
              </Alert>
            )}
            <DataTable
              columns={columns}
              data={result.rows}
              getRowKey={row => `${row.sheet}-${row.row}-${row.code}-${row.action}`}
              label={t(`import.title.${type}`)}
              emptyText={t('import.noChanges')}
            />
            {type === 'BLANK' && (done || preview) && (
              <div className="grid gap-2 text-sm">
                <span className="font-medium">{t('import.withoutBlank', { count: result.lensesWithoutBlank.length })}</span>
                {result.lensesWithoutBlank.length > 0 && (
                  <ul className="grid gap-1 text-muted">
                    {result.lensesWithoutBlank.map(lens => (
                      <li key={lens.id}>
                        <span className="tabular-nums">{lens.daisyCode}</span> · {lens.nameDaisy}
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            )}
          </>
        )}
      </div>
    </AppModal>
  )
}
