import { Label, ListBox, Select } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { DEFAULT_LANGUAGE, SUPPORTED_LANGUAGES, isAppLanguage } from '@/constants/languages'

export function LanguageSwitcher() {
  const { t, i18n } = useTranslation()
  return <Select aria-label={t('language')} className="language-switcher w-32 shrink-0"
    value={i18n.resolvedLanguage === 'en' ? 'en' : DEFAULT_LANGUAGE}
    onChange={value => { if (isAppLanguage(value)) void i18n.changeLanguage(value) }}>
    <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
    <Select.Popover><ListBox aria-label={t('language')}>
      {SUPPORTED_LANGUAGES.map(language => <ListBox.Item key={language.value} id={language.value} textValue={language.label}>
        <Label>{language.label}</Label><ListBox.ItemIndicator />
      </ListBox.Item>)}
    </ListBox></Select.Popover>
  </Select>
}
