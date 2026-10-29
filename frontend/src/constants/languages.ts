export const DEFAULT_LANGUAGE = 'vi'
export const LANGUAGE_STORAGE_KEY = 'ipoms.language'
export const SUPPORTED_LANGUAGES = [
  { value: 'vi', label: 'Tiếng Việt' },
  { value: 'en', label: 'English' },
] as const
export type AppLanguage = (typeof SUPPORTED_LANGUAGES)[number]['value']

export function isAppLanguage(value: unknown): value is AppLanguage {
  return value === 'vi' || value === 'en'
}
