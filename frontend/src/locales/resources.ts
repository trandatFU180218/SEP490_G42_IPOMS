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
import viReports from './vi/reports.json'
import enReports from './en/reports.json'
import viWarranty from './vi/warranty.json'
import viDealer from './vi/dealer.json'
import enDealer from './en/dealer.json'
import viFinance from './vi/finance.json'
import enFinance from './en/finance.json'
import enWarranty from './en/warranty.json'

export const resources = {
  vi: { profile: viProfile, common: viCommon, navigation: viNavigation, auth: viAuth, orders: viOrders, pages: viPages, production: viProduction, quality: viQuality, reports: viReports, warranty: viWarranty, dealer: viDealer, finance: viFinance },
  en: { profile: enProfile, common: enCommon, navigation: enNavigation, auth: enAuth, orders: enOrders, pages: enPages, production: enProduction, quality: enQuality, reports: enReports, warranty: enWarranty, dealer: enDealer, finance: enFinance },
} as const
