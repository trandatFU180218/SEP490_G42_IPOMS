// Reference snapshot: D:/Zenoptic/shared/legacyServices.mjs (11/11/2026).
import { OVER_LIMIT_FEE } from './technicalLimits.mjs';
import { SMART_THIN_MCOMP_SERVICE } from './smartThinMcomp.mjs';

// Historical fallback only; new orders use the database service catalog.
export const ADDITIONAL_SERVICE_CATALOG = [
  { value: 'DV nhuộm màu Mono-tone', label: 'Nhuộm màu Mono-tone', price: 300000, tinting: true },
  { value: 'DV Nhuộm màu Gradient', label: 'Nhuộm màu Gradient', price: 550000, tinting: true },
  { value: 'DV phủ tráng gương', label: 'Phủ tráng gương', price: 1500000 },
  { value: 'DV đánh mỏng rìa SMART THIN', label: 'Đánh mỏng rìa SMART THIN', price: 340000, charge_basis: 'eye' },
  { value: 'DV đánh lăng kính', label: 'Đánh lăng kính', price: 1000000 },
  { value: SMART_THIN_MCOMP_SERVICE, label: 'Phụ phí SMART THIN vượt dải Mcomp', price: 250000, charge_basis: 'eye' },
  { value: 'DV phủ Blue Relax cho Tròng đổi màu', label: 'Phủ Blue Relax cho Tròng đổi màu', price: 500000 },
  { value: 'DV đánh vượt thông số Kỹ thuật', label: 'Đánh vượt thông số Kỹ thuật', price: OVER_LIMIT_FEE, charge_basis: 'eye' },
];
export const ADDITIONAL_SERVICE_BY_VALUE = {
  ...Object.fromEntries(ADDITIONAL_SERVICE_CATALOG.map(service => [service.value, service])),
  'DV đánh láng kính': { label: 'Đánh lăng kính', price: 1000000 },
  'DV đánh vớt thông số Kỹ thuật': { label: 'Đánh vượt thông số Kỹ thuật', price: OVER_LIMIT_FEE },
};
