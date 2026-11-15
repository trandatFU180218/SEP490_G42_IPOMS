// Reference snapshot: D:/Zenoptic/shared/smartThinMcomp.mjs (11/11/2026).
import { OVER_LIMIT_SERVICE, isOverLimitService } from './technicalLimits.mjs';
import { isEyeOmitted } from './eyeQuantities.mjs';

export const SMART_THIN_SERVICE = 'DV đánh mỏng rìa SMART THIN';
export const SMART_THIN_MCOMP_SERVICE = 'DV phụ phí SMART THIN vượt dải Mcomp';
const limits = { '1.60': -20, '1.67': -22, '1.74': -24 };
const number = value => value == null || String(value).trim() === '' || !/^[+-]?\d+(?:\.\d+)?$/.test(String(value).trim()) ? null : Number(value);

export function analyzeSmartThinMcomp(order) {
  const services = Array.isArray(order.additional_services) ? order.additional_services
    : String(order.additional_services || '').split(',').map(name => name.trim());
  const smartSelected = services.includes(SMART_THIN_SERVICE) || services.includes('Đánh SMART THIN (cho đơn tròng)');
  const selected = services.includes(SMART_THIN_MCOMP_SERVICE);
  const index = String(order.index_value || '').match(/^1\.\d{2}/)?.[0];
  const limit = limits[index];
  const eyes = [];
  if (smartSelected && limit != null) {
    for (const eye of ['r', 'l']) {
      if (isEyeOmitted(order, eye)) continue;
      const sph = number(order[`${eye}_sph`]);
      const cyl = number(order[`${eye}_cyl`]);
      // Exactly at the limit is in range; only more negative Mcomp incurs the surcharge.
      if (sph != null && cyl != null && Math.round((sph + cyl) * 100) < limit * 100) eyes.push(eye);
    }
  }
  const count = eyes.length;
  const error = selected && !count ? 'Chỉ chọn phụ phí SMART THIN vượt dải Mcomp khi đã chọn SMART THIN và có mắt vượt dải Mcomp.'
    : count && !selected ? `Có ${count} mắt vượt dải Mcomp SMART THIN. Cần chọn phụ phí SMART THIN vượt dải Mcomp.` : '';
  return { index, limit, eyes, count, selected, smartSelected, error };
}

export function syncSmartThinMcomp(order) {
  const analysis = analyzeSmartThinMcomp(order);
  const services = Array.isArray(order.additional_services) ? order.additional_services
    : String(order.additional_services || '').split(',').map(name => name.trim());
  const next = services.filter(name => name && name !== SMART_THIN_MCOMP_SERVICE);
  if (analysis.count) {
    next.push(SMART_THIN_MCOMP_SERVICE);
    if (!next.some(isOverLimitService)) next.push(OVER_LIMIT_SERVICE);
  }
  return { ...order, additional_services: next };
}
