// Reference snapshot: D:/Zenoptic/shared/eyeQuantities.mjs (11/11/2026).
const empty = value => value == null || (typeof value === 'string' && value.trim() === '');
// Decision 15/11 (cô My, DB V11): order_item.quantity is removed; a line is one pair or one eye (pair_type PAIR / SINGLE),
// so each eye is ordered (1) or not (0). The Zenoptic reference allowed 0–3.
export const MAX_EYE_QUANTITY = 1;
// Missing quantities retain the historical default; explicit zero must stay zero.
export const getEyeQuantity = (order, eye) => empty(order?.[`${eye}_qty`]) ? 1 : Number(order[`${eye}_qty`]);
export const getLensQuantity = order => getEyeQuantity(order, 'r') + getEyeQuantity(order, 'l');
export const isEyeOmitted = (order, eye) => getEyeQuantity(order, eye) === 0;

export function getQuantityErrors(order) {
  const errors = {};
  for (const eye of ['r', 'l']) {
    const field = `${eye}_qty`, value = order[field], quantity = getEyeQuantity(order, eye);
    if ((!empty(value) && !['number','string'].includes(typeof value))
      || !Number.isInteger(quantity) || quantity < 0 || quantity > MAX_EYE_QUANTITY) {
      errors[field] = 'Mỗi mắt chỉ đặt 0 hoặc 1 tròng (một dòng là một cặp hoặc một mắt).';
    }
  }
  if (!Object.keys(errors).length && getLensQuantity(order) === 0) {
    errors.r_qty = errors.l_qty = 'Cần đặt ít nhất 1 tròng cho mắt phải hoặc mắt trái.';
  }
  return errors;
}

// Ignore leftover draft values for an eye that is not ordered.
export function withoutOmittedEyeValues(order) {
  const next = { ...order };
  for (const eye of ['r', 'l']) if (isEyeOmitted(order, eye)) {
    for (const key of Object.keys(next)) if (key.startsWith(`${eye}_`) && key !== `${eye}_qty`) next[key] = null;
    next[`fh_${eye}`] = null;
  }
  return next;
}
