// Reference snapshot: D:/Zenoptic/shared/dealerOrderStaff.mjs (11/11/2026).
export const DEALER_41001_BUSINESS_STAFF = 'Bùi Thị Thanh Phượng';
export const SALES_STAFF_PLACEHOLDER = 'Nhập tên NV lên đơn';
export const SALES_STAFF_REQUIRED_MESSAGE = 'Vui lòng nhập tên NV lên đơn.';

// Match the authenticated assignment, not a username format or editable agent_code.
export const usesDealer41001StaffPolicy = user =>
  user?.role === 'dealer' && user.dealer_code === '41001';

export function getDealerOrderStaffDefaults(user) {
  return usesDealer41001StaffPolicy(user)
    ? { business_staff: DEALER_41001_BUSINESS_STAFF, sales_staff: '' }
    : {};
}

export const isSalesStaffMissing = value => typeof value !== 'string' || !value.trim();
