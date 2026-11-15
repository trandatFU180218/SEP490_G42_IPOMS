// Reference snapshot: D:/Zenoptic/shared/servicePricing.mjs (11/11/2026).
import { analyzeTechnicalLimits, isOverLimitService, OVER_LIMIT_SERVICE } from './technicalLimits.mjs';
import { getBusinessPairPrice, isGiftOrder } from './businessPricing.mjs';
import { isDiscountExemptService } from './rushService.mjs';
import { getLensQuantity, getQuantityErrors } from './eyeQuantities.mjs';
import { SMART_THIN_SERVICE, SMART_THIN_MCOMP_SERVICE, analyzeSmartThinMcomp } from './smartThinMcomp.mjs';
export { SMART_THIN_MCOMP_SERVICE } from './smartThinMcomp.mjs';

export function getServiceQuantity(order, service) {
  if (service.value === SMART_THIN_SERVICE && service.charge_basis === 'eye') {
    return getLensQuantity(order);
  }
  if (service.value === SMART_THIN_MCOMP_SERVICE) {
    return analyzeSmartThinMcomp(order).count;
  }
  return service.charge_basis === 'eye' ? analyzeTechnicalLimits(order).count : 1;
}

export function normalizeServiceName(name) {
  if (isOverLimitService(name)) return OVER_LIMIT_SERVICE;
  if (name === 'DV đánh láng kính') return 'DV đánh lăng kính';
  if (name === 'Đánh SMART THIN (cho đơn tròng)') return 'DV đánh mỏng rìa SMART THIN';
  return name;
}

export function selectedServiceNames(value) {
  const names = Array.isArray(value) ? value : String(value || '').split(',');
  return [...new Set(names.map(name => normalizeServiceName(String(name).trim())).filter(Boolean))];
}

const money = value => Math.round((value + Number.EPSILON) * 100) / 100;

export function getServiceDiscountPercent(order) {
  const snapshot = order?.catalog_snapshot;
  if (isGiftOrder(order)) return 0;
  if ((snapshot?.business_price_mode || order?.business_price_mode) === 'amount') return 0;
  const percent = Number(snapshot?.business_discount_percent ?? order?.discount_percent ?? 0);
  // Inputs may be incomplete while typing; API validation enforces saved values.
  return Number.isFinite(percent) ? Math.min(100, Math.max(0, percent)) : 0;
}

// Service lines keep gross tariffs. lens_total has already been discounted.
export function applyServiceDiscount(pricing, order) {
  if (pricing.version === 2) return pricing;
  const services_subtotal = Number(pricing.services_total);
  if (!Number.isFinite(services_subtotal) || services_subtotal < 0) throw new Error('Tổng phí dịch vụ không hợp lệ.');
  const service_discount_percent = getServiceDiscountPercent(order);
  const services_discount_exempt = money((pricing.services || [])
    .filter(line => isDiscountExemptService(line.value)).reduce((sum, line) => sum + Number(line.amount), 0));
  const services_discountable_subtotal = money(services_subtotal - services_discount_exempt);
  const services_total = money(services_discountable_subtotal * (1 - service_discount_percent / 100) + services_discount_exempt);
  return { ...pricing, version: 2, services_subtotal, service_discount_percent, services_discount_exempt, services_discountable_subtotal,
    services_discount: money(services_subtotal - services_total), services_total,
    total: pricing.lens_total == null ? null : money(Number(pricing.lens_total) + services_total) };
}

// Catalog must be supplied by the database on the server, never by the request.
export function calculateOrderPricing(order, catalog) {
  const quantityError = Object.values(getQuantityErrors(order))[0];
  if (quantityError) throw new Error(quantityError);
  const smartThin = analyzeSmartThinMcomp(order);
  if (smartThin.error) throw new Error(smartThin.error);
  const services = selectedServiceNames(order.additional_services).map(value => {
    const service = catalog.find(item => item.value === value);
    if (!service || service.is_active === false) throw new Error(`Dịch vụ không hợp lệ hoặc đã ngừng áp dụng: ${value}`);
    const unit_price = Number(service.price);
    if (!Number.isFinite(unit_price) || unit_price < 0) throw new Error('Giá dịch vụ không hợp lệ.');
    const quantity = getServiceQuantity(order, service);
    return { value, label: service.label, charge_basis: service.charge_basis,
      ...(isDiscountExemptService(value) ? { discount_exempt: true } : {}),
      unit_price, quantity, amount: money(unit_price * quantity) };
  });
  const gift = isGiftOrder(order);
  const chargedServices = gift ? services.map(line => ({ ...line,
    catalog_unit_price: line.unit_price, catalog_amount: line.amount, unit_price: 0, amount: 0 })) : services;
  const pairPrice = gift ? 0 : order.catalog_snapshot ? getBusinessPairPrice(order.catalog_snapshot) : null;
  const quantity = getLensQuantity(order);
  const lens_total = pairPrice == null ? null : money(Number(pairPrice) * quantity / 2);
  const services_total = money(chargedServices.reduce((sum, line) => sum + line.amount, 0));
  return applyServiceDiscount({ version: 1, currency: 'VND', is_gift: gift, services: chargedServices, services_total, lens_total }, order);
}
