import { Select } from 'antd'
import { useTranslation } from 'react-i18next'
import { DEFAULT_LANGUAGE, SUPPORTED_LANGUAGES, type AppLanguage } from '@/constants/languages'

/** Available before login and in both office and station layouts. */
export function LanguageSwitcher() {
  const { t, i18n } = useTranslation()
  return (
    <Select<AppLanguage>
      aria-label={t('language')}
      value={i18n.resolvedLanguage === 'en' ? 'en' : DEFAULT_LANGUAGE}
      options={[...SUPPORTED_LANGUAGES]}
      onChange={(language) => { void i18n.changeLanguage(language) }}
      className="w-32 shrink-0"
    />
  )
}
