// Reference snapshot: D:/Zenoptic/shared/businessPricing.mjs (11/11/2026).
const empty = value => value == null || (typeof value === 'string' && value.trim() === '');
const roundMoney = value => Math.round((value + Number.EPSILON) * 100) / 100;
// TODO(CHECK): 'gift' (hàng tặng) has no DB V11 value nor Report 3 source (docs/be-missing-for-review.md § D).
export const isGiftOrder = order => (order?.business_price_mode ?? order?.catalog_snapshot?.business_price_mode) === 'gift';

// Both the form and API use the same calculation; the API supplies trusted retail prices.
export function resolveBusinessPricing(retailPairPrice, input = {}) {
  const mode = input.business_price_mode || 'percent';
  if (!['percent', 'amount', 'gift'].includes(mode)) return { error: 'Cách nhập giá kinh doanh không hợp lệ.' };
  if (mode === 'gift') return { pricing: { business_price_mode: 'gift', business_pair_price: 0, business_discount_percent: null } };
  if (mode === 'amount') {
    if (empty(input.business_pair_price)) return { error: 'Vui lòng nhập số tiền khi chọn tự nhập giá kinh doanh.' };
    const amount = empty(input.business_pair_price) ? null : Number(input.business_pair_price);
    if (amount != null && (!Number.isFinite(amount) || amount < 0 || amount > 9999999999.99)) {
      return { error: 'Giá buôn kinh doanh phải từ 0 đến 9.999.999.999,99 VNĐ.' };
    }
    return { pricing: { business_price_mode: mode, business_pair_price: amount, business_discount_percent: null } };
  }
  const percent = empty(input.discount_percent) ? 60 : Number(input.discount_percent);
  if (!Number.isFinite(percent) || percent < 60 || percent > 65) {
    return { error: 'Chiết khấu kinh doanh phải từ 60% đến 65%.' };
  }
  return { pricing: {
    business_price_mode: mode,
    business_discount_percent: percent,
    business_pair_price: retailPairPrice == null ? null : roundMoney(retailPairPrice * (1 - percent / 100)),
  } };
}

// Older snapshots store per-lens amounts. Convert only for display/calculation,
// without rewriting historical orders or turning unknown prices into zero.
export function getSystemPairPrice(snapshot) {
  if (Object.hasOwn(snapshot, 'wholesale_pair_price')) return snapshot.wholesale_pair_price;
  return snapshot.wholesale_unit_price == null ? null : Number(snapshot.wholesale_unit_price) * 2;
}

export function getBusinessPairPrice(snapshot) {
  if (Object.hasOwn(snapshot, 'business_pair_price')) return snapshot.business_pair_price;
  if (Object.hasOwn(snapshot, 'business_unit_price')) {
    return snapshot.business_unit_price == null ? null : Number(snapshot.business_unit_price) * 2;
  }
  return getSystemPairPrice(snapshot);
}
