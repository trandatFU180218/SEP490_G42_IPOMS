import { Dropdown } from '@heroui/react'
import { Ellipsis } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { cn } from '@/utils/cn'

export interface RowMenuAction {
  id: string
  label: string
  onAction: () => void
  /** Destructive action (cancel, delete): red, listed last. It must still open a confirmation. */
  danger?: boolean
}

interface RowActionsProps {
  /** At most one primary button and one secondary button stay visible on the row. */
  children?: ReactNode
  /** Every other action goes into the "⋯" menu. Nothing is rendered for an empty list. */
  menu?: RowMenuAction[]
  /** Accessible name of the menu, e.g. "More actions for order 41001-2611-003". */
  menuLabel?: string
}

/**
 * Actions cell of a DataTable row: the visible buttons, then a "⋯" menu with the remaining actions, always in the last
 * position so the menus line up from row to row. Keeps the actions column from overflowing at 1440px.
 */
export function RowActions({ children, menu = [], menuLabel }: RowActionsProps) {
  const { t } = useTranslation()
  const items = [...menu.filter(item => !item.danger), ...menu.filter(item => item.danger)]
  return <div className="table-actions">
    {children}
    {items.length > 0 && <Dropdown>
      <Dropdown.Trigger aria-label={menuLabel ?? t('moreActions')}
        className="flex size-8 shrink-0 items-center justify-center rounded-[var(--radius-control)] border border-border bg-card text-foreground outline-none transition-colors hover:bg-ice focus-visible:ring-2 focus-visible:ring-brand">
        <Ellipsis size={16} aria-hidden="true" />
      </Dropdown.Trigger>
      <Dropdown.Popover placement="bottom end" className="min-w-52 p-1">
        <Dropdown.Menu aria-label={menuLabel ?? t('moreActions')} onAction={key => items.find(item => item.id === key)?.onAction()}>
          {items.map(({ id, label, danger }) => <Dropdown.Item key={id} id={id} textValue={label}
            className={cn('text-sm', danger
              ? 'text-destructive data-[hovered=true]:bg-destructive/10 data-[focused=true]:bg-destructive/10'
              : 'text-foreground data-[hovered=true]:bg-ice data-[focused=true]:bg-ice')}>
            {label}
          </Dropdown.Item>)}
        </Dropdown.Menu>
      </Dropdown.Popover>
    </Dropdown>}
  </div>
}
