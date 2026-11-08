import viProfile from './vi/profile.json'
import enProfile from './en/profile.json'
import viCommon from './vi/common.json'
import viNavigation from './vi/navigation.json'
import viAuth from './vi/auth.json'
import viOrders from './vi/orders.json'
import viPages from './vi/pages.json'
import viProduction from './vi/production.json'
import viQuality from './vi/quality.json'
import enCommon from './en/common.json'
import enNavigation from './en/navigation.json'
import enAuth from './en/auth.json'
import enOrders from './en/orders.json'
import enPages from './en/pages.json'
import enProduction from './en/production.json'
import enQuality from './en/quality.json'

export const resources = {
  vi: { profile: viProfile, common: viCommon, navigation: viNavigation, auth: viAuth, orders: viOrders, pages: viPages, production: viProduction, quality: viQuality },
  en: { profile: enProfile, common: enCommon, navigation: enNavigation, auth: enAuth, orders: enOrders, pages: enPages, production: enProduction, quality: enQuality },
} as const
