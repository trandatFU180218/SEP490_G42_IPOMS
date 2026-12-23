import { getVietnamToday, isValidIsoDate } from './dateOnly.mjs';
import { resolveBusinessPricing } from './businessPricing.mjs';

import { analyzeSmartThinMcomp } from './smartThinMcomp.mjs';
import { isSalesStaffMissing, SALES_STAFF_REQUIRED_MESSAGE } from './dealerOrderStaff.mjs';
import { getQuantityErrors, isEyeOmitted, withoutOmittedEyeValues } from './eyeQuantities.mjs';

/** BE SaveRxOrderRequest.customerPhone @Pattern ^[0-9+ ]{8,15}$. */
const phonePattern = /^[0-9+ ]{8,15}$/;
const signedDiopterPattern = /^(?:0(?:\.00)?|[+-]\d{1,2}\.\d{2})$/;
const positiveDiopterPattern = /^(?:0(?:\.00)?|\+\d{1,2}\.\d{2})$/;

/** Names of the bifocal / progressive lens types (lens_type BF, PAL), English or Vietnamese: ADD is required. */
const addRequiredLensPattern = /bifocal|progressive|hai tròng|đa tròng/i;

const isEmpty = (value) => value === '' || value === null || value === undefined;

/**
 * Whether `value` is a whole multiple of `step` (0.25 / 0.5). Compared in hundredths as integers, so binary float noise
 * (e.g. -1.75, 0.1 + 0.15) cannot pass or fail a value by accident; more than 2 decimals is never on step.
 */
export function isOnStep(value, step) {
  const hundredths = value * 100;
  const whole = Math.round(hundredths);
  if (Math.abs(hundredths - whole) > 1e-6) return false;
  return whole % Math.round(step * 100) === 0;
}

export function getOrderFieldErrors(data, { requireSalesStaff = false } = {}) {
  const errors = getQuantityErrors(data);
  data = withoutOmittedEyeValues(data);
  // Over the technical limit: the backend adds the over-limit service itself and answers 422
  // OVER_LIMIT_CONFIRMATION_REQUIRED (MSG-CM-06) until the user confirms; nothing to pick on the form (GBR-CM-02).
  const smartThin = analyzeSmartThinMcomp(data);
  if (smartThin.error && !errors.additional_services) errors.additional_services = smartThin.error;
  const setError = (field, message) => {
    if (!errors[field]) errors[field] = message;
  };
  if (requireSalesStaff && isSalesStaffMissing(data.sales_staff)) {
    setError('sales_staff', SALES_STAFF_REQUIRED_MESSAGE);
  }
  const validateNumber = (field, label, min, max, integer = false) => {
    if (isEmpty(data[field])) return;
    const value = Number(data[field]);
    if (!Number.isFinite(value)) {
      setError(field, `${label} phải là số hợp lệ.`);
    } else if (value < min || value > max) {
      setError(field, `${label} phải trong khoảng ${min}–${max}.`);
    } else if (integer && !Number.isInteger(value)) {
      setError(field, `${label} phải là số nguyên.`);
    }
  };
  const validateDiopter = (field, label, positiveOnly = false) => {
    if (isEmpty(data[field])) return;
    const value = String(data[field]).trim();
    const pattern = positiveOnly ? positiveDiopterPattern : signedDiopterPattern;
    if (!pattern.test(value)) {
      setError(
        field,
        positiveOnly
          ? `${label} nhập 0/0.00 hoặc số dương có dấu + và 2 số lẻ, ví dụ +2.00.`
          : `${label} nhập 0/0.00 hoặc số có dấu +/− và 2 số lẻ, ví dụ +2.00 hoặc -2.00.`,
      );
    }
  };

  // DB V11 order_eye CHECK: SPH / CYL / ADD in 0.25 steps, PD in 0.5 steps, AXIS empty when CYL is 0.
  const validateStep = (field, label, step) => {
    if (isEmpty(data[field]) || errors[field]) return;
    const value = Number(String(data[field]).trim());
    if (Number.isFinite(value) && !isOnStep(value, step)) setError(field, `${label} phải theo bước ${step}.`);
  };

  const storeName = String(data.store_name || data.customer_name || '').trim();
  const customerName = String(data.customer_name || '').trim();
  const phone = String(data.customer_phone || '').trim();
  const taxCode = String(data.tax_code || '').trim();
  if (!storeName) setError('store_name', 'Vui lòng chọn hoặc nhập tên cửa hàng / chi nhánh.');
  if (storeName.length > 255) setError('store_name', 'Tên cửa hàng / chi nhánh tối đa 255 ký tự.');
  if (customerName.length > 100) setError('customer_name', 'Tên khách hàng tối đa 100 ký tự.');
  if (!taxCode) setError('tax_code', 'Mã số thuế là bắt buộc.');
  if (phone && !phonePattern.test(phone)) {
    setError('customer_phone', 'Điện thoại phải dài 8–15 ký tự, chỉ gồm số, dấu + hoặc khoảng trắng.');
  }

  [
    ['agent_code', 'Mã đại lý', 100],
    ['tax_code', 'Mã số thuế', 50],
    ['tinting_color_code', 'Chọn màu', 100],
    ['service_code', 'Mã dịch vụ', 100],
    ['business_staff', 'Kinh Doanh phụ trách', 100],
    ['sales_staff', 'Nhân viên phụ trách lên đơn', 100],
  ].forEach(([field, label, max]) => {
    if (String(data[field] || '').trim().length > max) {
      setError(field, `${label} tối đa ${max} ký tự.`);
    }
  });

  validateNumber('retail_price', 'Giá bán lẻ', 0, 9999999999.99);
  // DB V11 discount_pct 0–100; above MAX_DISCOUNT_PERCENT the order is held for the Director (GBR-CM-19), not refused.
  if (!data.catalog_mode || !['amount', 'gift'].includes(data.business_price_mode)) validateNumber('discount_percent', 'Chiết khấu', 0, 100);
  if (data.catalog_mode) {
    for (const [field, error] of Object.entries(data.manual_price_errors || {})) setError(field, error);
    const business = resolveBusinessPricing(data.catalog_snapshot?.retail_pair_price, data);
    if (business.error) setError(data.business_price_mode === 'amount' ? 'business_pair_price' : 'discount_percent', business.error);
    if (data.catalog_snapshot && !business.error && business.pricing?.business_pair_price == null) {
      setError('business_pair_price', 'Đơn chưa có giá. Vui lòng nhập giá còn thiếu hoặc chọn tự nhập số tiền trước khi lưu.');
    }
  }
  if (data.catalog_mode && !data.catalog_snapshot) {
    setError('lens_type', data.catalog_error || 'Vui lòng chọn đủ cấu hình tròng hợp lệ trong bảng giá.');
  }

  const orderDate = String(data.order_date || '').trim();
  const deliveryDate = String(data.delivery_date || '').trim();
  const today = getVietnamToday();
  const orderDateIsValid = isValidIsoDate(orderDate);
  const deliveryDateIsValid = isValidIsoDate(deliveryDate);

  if (!orderDate) {
    setError('order_date', 'Ngày đặt là bắt buộc.');
  } else if (!orderDateIsValid) {
    setError('order_date', 'Ngày đặt không hợp lệ.');
  } else if (orderDate !== today) {
    setError('order_date', 'Ngày đặt phải là ngày hiện tại theo giờ Việt Nam.');
  }

  if (!deliveryDate) {
    setError('delivery_date', 'Ngày hẹn trả là bắt buộc.');
  } else if (!deliveryDateIsValid) {
    setError('delivery_date', 'Ngày hẹn trả không hợp lệ.');
  } else if (deliveryDate < today) {
    setError('delivery_date', 'Ngày hẹn trả không được trước ngày hiện tại.');
  } else if (orderDateIsValid && deliveryDate < orderDate) {
    setError('delivery_date', 'Ngày hẹn trả không được trước ngày đặt.');
  }

  ['r', 'l'].forEach((eye) => {
    validateDiopter(`${eye}_sph`, 'SPH');
    validateDiopter(`${eye}_cyl`, 'CYL');
    validateNumber(`${eye}_axis`, 'AXIS', 0, 180, true);
    validateDiopter(`${eye}_add`, 'ADD', true);
    validateStep(`${eye}_sph`, 'SPH', 0.25);
    validateStep(`${eye}_cyl`, 'CYL', 0.25);
    validateStep(`${eye}_add`, 'ADD', 0.25);
    validateStep(`${eye}_pd_far`, 'PD_FAR', 0.5);
    validateStep(`${eye}_pd_near`, 'PD_NEAR', 0.5);
    if (!isEmpty(data[`${eye}_axis`]) && (isEmpty(data[`${eye}_cyl`]) || Number(data[`${eye}_cyl`]) === 0)) {
      setError(`${eye}_axis`, 'AXIS để trống khi CYL bằng 0.');
    }
    // BE OrderEyeRequest: SPH and CYL are required on every ordered eye; AXIS is required when CYL is not 0 (MSG-CM-07).
    if (!isEyeOmitted(data, eye)) {
      if (isEmpty(data[`${eye}_sph`])) setError(`${eye}_sph`, 'SPH là bắt buộc (nhập 0 nếu không có độ).');
      if (isEmpty(data[`${eye}_cyl`])) setError(`${eye}_cyl`, 'CYL là bắt buộc (nhập 0 nếu không loạn).');
      if (!isEmpty(data[`${eye}_cyl`]) && Number(data[`${eye}_cyl`]) !== 0 && isEmpty(data[`${eye}_axis`])) {
        setError(`${eye}_axis`, 'AXIS là bắt buộc khi CYL khác 0.');
      }
      if (addRequiredLensPattern.test(String(data.lens_type || '')) && (isEmpty(data[`${eye}_add`]) || Number(data[`${eye}_add`]) === 0)) {
        setError(`${eye}_add`, 'ADD là bắt buộc (lớn hơn 0) với tròng hai tròng và đa tròng.');
      }
    }
    ['pd_far', 'pd_near', 'decentration', 'base_curve'].forEach((key) => {
      validateNumber(`${eye}_${key}`, key.toUpperCase(), 0, 999.9);
    });
    // BE OrderEyeRequest.dia is an Integer.
    validateNumber(`${eye}_dia`, 'DIA', 0, 999, true);
    // BE OrderEyeRequest: prism and its base direction are entered together (MSG-CM-02). The form keeps the four base
    // columns as numbers; the backend receives the Prism value with the first base column that has a number.
    // BE 5266d7f: prism and each base component 0–20; In with Out, or Up with Down, cannot be combined.
    validateNumber(`${eye}_prism`, 'Prism', 0, 20);
    ['bi', 'bo', 'bu', 'bd'].forEach((key) => {
      validateNumber(`${eye}_${key}`, `Đáy ${key.toUpperCase()}`, 0, 20);
    });
    if (!isEmpty(data[`${eye}_bi`]) && !isEmpty(data[`${eye}_bo`])) setError(`${eye}_bo`, 'Không nhập cùng lúc đáy B.I và B.O.');
    if (!isEmpty(data[`${eye}_bu`]) && !isEmpty(data[`${eye}_bd`])) setError(`${eye}_bd`, 'Không nhập cùng lúc đáy B.U và B.D.');
    const hasBase = ['bi', 'bo', 'bu', 'bd'].some((key) => !isEmpty(data[`${eye}_${key}`]));
    if (!isEmpty(data[`${eye}_prism`]) && !hasBase) setError(`${eye}_bi`, 'Nhập số ở ít nhất một cột đáy khi có Prism.');
    if (isEmpty(data[`${eye}_prism`]) && hasBase) setError(`${eye}_prism`, 'Prism là bắt buộc khi có số ở cột đáy.');
  });

  // BE OrderItemRequest: frame values @Digits(integer = 3, fraction = 1); tint density and corridor are whole numbers.
  const oneDecimal = (field, label) => {
    if (isEmpty(data[field]) || errors[field]) return;
    if (!/^-?\d{1,3}(\.\d)?$/.test(String(data[field]).trim())) setError(field, `${label} tối đa 3 chữ số và 1 số lẻ.`);
  };
  [['frame_a', 'A'], ['frame_b', 'B'], ['frame_c', 'C'], ['frame_d', 'D'], ['fh_r', 'FH (R)'], ['fh_l', 'FH (L)'], ['bvd', 'BVD']].forEach(([field, label]) => {
    validateNumber(field, label, 0, 999.9);
    oneDecimal(field, label);
  });
  validateNumber('panto', 'Panto', -999.9, 999.9);
  oneDecimal('panto', 'Panto');
  validateNumber('ztilt', 'Z-tilt', -999.9, 999.9);
  oneDecimal('ztilt', 'Z-tilt');
  validateNumber('tinting_density', 'Độ đậm màu', 0, 100, true);
  validateNumber('corridor', 'Corridor (mm)', 0, 127, true);

  const hasTintingDensity = /solid|gradient/i.test(String(data.tinting_type || ''));
  const hasTintingSelection = Boolean(
    String(data.tinting_type || '').trim()
    || !isEmpty(data.tinting_density)
    || String(data.tinting_color_code || '').trim()
    || /nhuộm màu/i.test(String(data.additional_services || '')),
  );
  if (data.photochromic_feature && hasTintingSelection) {
    const errorField = /nhuộm màu/i.test(String(data.additional_services || ''))
      ? 'additional_services'
      : 'tinting_type';
    setError(errorField, 'Đổi màu không thể đi cùng Mạ màu / Nhuộm màu.');
  }
  if (hasTintingDensity && isEmpty(data.tinting_density)) {
    setError('tinting_density', 'Vui lòng nhập độ đậm khi chọn nhuộm Solid hoặc Gradient.');
  }

  if (!data.catalog_mode) {
  if (!data.material && data.index_value) {
    setError('material', 'Vui lòng chọn vật liệu trước khi chọn chiết suất.');
  } else if (data.material && !data.index_value) {
    setError('index_value', 'Vui lòng chọn chiết suất phù hợp với vật liệu.');
  } else if (data.material && data.index_value
    && !getAvailableIndexes(data.material).includes(data.index_value)) {
    setError('index_value', 'Chiết suất không phù hợp với vật liệu đã chọn.');
  }
  if (!data.lens_type && data.lens_design) {
    setError('lens_type', 'Vui lòng chọn loại tròng trước khi chọn thiết kế.');
  } else if (data.lens_type && !data.lens_design) {
    setError('lens_design', 'Vui lòng chọn thiết kế phù hợp với loại tròng.');
  } else if (data.lens_type && data.lens_design
    && !getAvailableDesigns(data.lens_type).includes(data.lens_design)) {
    setError('lens_design', 'Thiết kế không phù hợp với loại tròng đã chọn.');
  }
  if (!data.photochromic_feature && data.photochromic_color) {
    setError('photochromic_feature', 'Vui lòng chọn tính năng đổi màu trước khi chọn màu.');
  } else if (data.photochromic_feature && !data.photochromic_color) {
    setError('photochromic_color', 'Vui lòng chọn màu sắc đổi màu.');
  }
  if (/transition gens/i.test(String(data.photochromic_feature || ''))
    && !/^1\.53\b/i.test(String(data.index_value || ''))) {
    setError('index_value', 'Transition GenS chỉ áp dụng với chiết suất 1.53.');
  }
  if (data.priority_vision_zone && !hasPriorityVisionZone(data.lens_type)) {
    setError('priority_vision_zone', 'Vùng nhìn ưu tiên chỉ áp dụng cho Đa tròng Freeform truyền thống.');
  }
  if (data.corridor && !hasCorridor(data.lens_type)) {
    setError('corridor', 'Vùng chuyển tiếp (Corridor) chỉ áp dụng cho các loại đa tròng.');
  }

  }

  if (hasTintingDensity && !String(data.tinting_color_code || '').trim()) {
    setError('tinting_color_code', 'Vui lòng chọn màu khi chọn nhuộm màu.');
  }
  if (/tráng gương/i.test(String(data.additional_services || ''))
    && !String(data.mirror_coating_color || '').trim()) {
    setError('mirror_coating_color', 'Vui lòng ghi màu tráng gương.');
  }
  if (/cắt tròng/i.test(String(data.additional_services || ''))
    && !String(data.service_code || '').trim()) {
    setError('service_code', 'Vui lòng nhập mã dịch vụ Daisy cho dịch vụ cắt tròng.');
  }
  if (/smart thin/i.test(String(data.additional_services || '').replace(SMART_THIN_MCOMP_SERVICE, ''))
    && !isSingleVisionLensType(data.lens_type)) {
    setError('additional_services', 'Smart Thin chỉ áp dụng cho Đơn tròng.');
  }
  if (/blue relax/i.test(String(data.additional_services || ''))
    && !data.photochromic_feature) {
    setError('additional_services', 'Phủ Blue Relax chỉ áp dụng khi đã chọn tròng đổi màu.');
  }

  return errors;
}

export function validateOrderForm(data) {
  return [...new Set(Object.values(getOrderFieldErrors(data)))];
}
import {
  getAvailableDesigns,
  getAvailableIndexes,
  hasCorridor,
  hasPriorityVisionZone,
  isSingleVisionLensType,
} from './rxOptions.mjs';
import { SMART_THIN_MCOMP_SERVICE } from './servicePricing.mjs';
