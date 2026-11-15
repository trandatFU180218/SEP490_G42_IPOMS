// Reference snapshot: D:/Zenoptic/shared/technicalLimits.mjs (11/11/2026).
import { isEyeOmitted } from './eyeQuantities.mjs';
export const OVER_LIMIT_SERVICE = 'DV đánh vượt thông số Kỹ thuật';
export const OVER_LIMIT_FEE = 275000;
export const isOverLimitService = name => [OVER_LIMIT_SERVICE, 'DV đánh vớt thông số Kỹ thuật'].includes(name);
const limits = {
  single: { '1.50': [6, -10, -6], '1.53': [6, -10, -6], '1.56': [6, -12, -6], '1.60': [10, -13, -6], '1.67': [8, -16, -6], '1.70': [12, -18, -6], '1.74': [16, -20, -6] },
  bifocal: { '1.50': [4, -6, -4], '1.53': [6, -8, -4], '1.56': [6, -8, -4], '1.60': [6, -8, -4] },
  progressive: { '1.50': [6, -10, -6], '1.53': [6, -10, -6], '1.56': [6, -10, -6], '1.60': [8, -12, -6], '1.67': [9, -14, -6], '1.70': [10, -16, -6], '1.74': [13, -20, -6] },
};
const number = value => value == null || String(value).trim() === '' || !/^[+-]?\d+(?:\.\d+)?$/.test(String(value).trim()) ? null : Number(value);
const display = value => `${value > 0 ? '+' : ''}${value.toFixed(2)}`;
export function analyzeTechnicalLimits(order) {
  const type = String(order.lens_type || '').toLowerCase().normalize('NFC');
  const group = type.startsWith('đơn tròng') ? 'single' : type.startsWith('hai tròng') ? 'bifocal' : type.startsWith('đa tròng') ? 'progressive' : null;
  const index = String(order.index_value || '').match(/^1\.\d{2}/)?.[0];
  const limit = limits[group]?.[index];
  const warnings = {};
  const eyes = [];
  if (limit) {
    const [maxSph, minSph, minCyl] = limit;
    for (const eye of ['r', 'l']) {
      if (isEyeOmitted(order, eye)) continue;
      const sph = number(order[`${eye}_sph`]);
      const cyl = number(order[`${eye}_cyl`]);
      if (sph != null && (sph < minSph || sph > maxSph)) warnings[`${eye}_sph`] = `SPH ${display(sph)} vượt khoảng ${display(minSph)} đến ${display(maxSph)}.`;
      const cylWarnings = [];
      if (cyl != null && (cyl < minCyl || cyl > 0)) cylWarnings.push(`CYL ${display(cyl)} vượt khoảng ${display(minCyl)} đến 0.00.`);
      if (sph != null && cyl != null && Math.round((sph + cyl) * 100) < minSph * 100) cylWarnings.push(`Mcomp (SPH + CYL) = ${display(sph + cyl)}, thấp hơn giới hạn ${display(minSph)}.`);
      if (cylWarnings.length) warnings[`${eye}_cyl`] = cylWarnings.join(' ');
      if (warnings[`${eye}_sph`] || warnings[`${eye}_cyl`]) eyes.push(eye);
    }
  }
  const services = Array.isArray(order.additional_services) ? order.additional_services : String(order.additional_services || '').split(',').map(value => value.trim());
  const selected = services.some(isOverLimitService);
  return { warnings, eyes, count: eyes.length, selected, fee: selected ? eyes.length * OVER_LIMIT_FEE : 0,
    error: eyes.length && !selected ? `Có ${eyes.length} mắt vượt giới hạn kỹ thuật. Chọn dịch vụ Đánh vượt thông số kỹ thuật để lưu đơn (${(eyes.length * OVER_LIMIT_FEE).toLocaleString('vi-VN')} VNĐ).`
      : !eyes.length && selected ? 'Chỉ được chọn dịch vụ Đánh vượt thông số kỹ thuật khi có mắt vượt giới hạn SPH, CYL hoặc Mcomp.' : '' };
}
