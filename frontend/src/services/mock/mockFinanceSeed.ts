import database from '@/data/mock-data.json'
import { factoryDate } from '@/constants/creditRules'
import type { DealerAccountStatus, DealerCodeStatus, DealerHistoryEntry, SalesAssignment } from '@/types/dealer'
import type { ApprovalRequestResponse, CreditRequestResponse, PaymentRequestResponse } from '@/types/finance'

/**
 * Finance sample data for `npm run dev:mock` (dealers, payment / credit / approval requests). **Entirely made up**: names,
 * tax codes, addresses and amounts are invented, never taken from the Accountant's real debt file. Dates are relative to
 * today so the credit statuses stay the same whatever day the demo runs:
 *   41001 Overdue · 41002 Over limit · 41003 Near limit + order held for credit · TMP41004 Pending approval ·
 *   41005 Inactive · 41006 Near limit · TMP41007 code to verify · 41008 Rejected · 41009 prepayment (paid more) ·
 *   TMP41010 Near limit + an order with both hold flags.
 * Delivered orders that make the debt are in mockRxOrder (FINANCE_ORDER_SEED) and the production seed (orders 101–122).
 */

export interface MockBranch { id: number; branchCode: string; nameBranch: string; address: string; contact: string; status: string; receiverName: string | null; email: string | null }
export interface MockDealer {
  id: number; dealerCode: string; codeStatus: DealerCodeStatus; dealerName: string; codeTax: string | null; status: DealerAccountStatus; address: string
  discountPercent: number; contactPerson: string | null; phone: string | null; email: string | null
  /** Display only // PENDING(UC-SL-12). */
  tierCode: string | null
  discountNote: string | null; salesEmployeeId: number; salesName: string | null; createdBy: string | null; createdAt: string | null; branches: MockBranch[]
  creditLimit: number; paymentTermDays: number | null; businessLicenseUrl: string | null; version: number
  salesAssignments: SalesAssignment[]; history: DealerHistoryEntry[]
}
export type MockPaymentRequest = Omit<PaymentRequestResponse, 'dealerCode' | 'dealerName' | 'dealerStatus' | 'salesName' | 'salesPhone' | 'bankAccount' | 'evidenceSubmittedAt'>
export type MockCreditRequest = Omit<CreditRequestResponse, 'dealerCode' | 'dealerName'>
export type MockApprovalRequest = Omit<ApprovalRequestResponse, 'dealerCode' | 'dealerName'>

export const daysAgo = (days: number, hour = 9) => {
  const date = new Date()
  date.setDate(date.getDate() - days)
  date.setHours(hour, 0, 0, 0)
  return date.toISOString()
}
const dayOnly = (days: number) => factoryDate(daysAgo(days))

/**
 * Sample people, one constant each. Staff with a sample account use that account's fullName, which is also the actor
 * name of what they do on the mock (createdBy, submittedBy, decidedBy...), so seeded and new records read the same.
 * `name` of a Sales = how dealers show the Sales in charge (with the Sales code of the order code, GBR-CM-16);
 * `person` = the actor name.
 */
const accountName = (username: string) => (database.accounts as { username: string; fullName: string }[]).find(account => account.username === username)!.fullName
export const ACCOUNTANT = accountName('accountant')
export const DIRECTOR = accountName('director')
export const CS_STAFF = accountName('cs')
export const SALES_A = { id: 4, name: `${accountName('sales')} (KD001)`, person: accountName('sales') }
export const SALES_B = { id: 99, name: 'Trần Quốc Bảo (KD002)', person: 'Trần Quốc Bảo' }
const SYSTEM = 'Hệ thống'

const assignment = (sales: { id: number; name: string }, startedDays: number, endedDays: number | null = null, reason: string | null = null, by: string | null = null): SalesAssignment =>
  ({ salesEmployeeId: sales.id, salesName: sales.name, startedAt: daysAgo(startedDays), endedAt: endedDays === null ? null : daysAgo(endedDays), reason, assignedBy: by })
const created = (days: number, by: string): DealerHistoryEntry => ({ at: daysAgo(days), by, action: 'CREATED', field: null, oldValue: null, newValue: null, reason: null })

function dealer(input: Partial<MockDealer> & Pick<MockDealer, 'id' | 'dealerCode' | 'dealerName' | 'creditLimit'>, sales = SALES_A, createdDays = 200): MockDealer {
  return {
    codeStatus: input.dealerCode.startsWith('TMP') ? 'TO_VERIFY' : 'VERIFIED', codeTax: null, status: 'ACTIVE', address: '', discountPercent: 25,
    contactPerson: null, phone: null, email: null, tierCode: null, discountNote: null, salesEmployeeId: sales.id, salesName: sales.name,
    createdBy: sales.person, createdAt: daysAgo(createdDays), branches: [], paymentTermDays: null, businessLicenseUrl: null, version: 1,
    salesAssignments: [assignment(sales, createdDays)], history: [created(createdDays, sales.person)], ...input,
  }
}

export const DEALER_SEED: MockDealer[] = [
  dealer({
    id: 1, dealerCode: '41001', dealerName: 'Kính Mắt Bình Minh', codeTax: '9900000101', address: '12 Đường Số 7, Phường Tân Định, TP.HCM',
    discountPercent: 30, contactPerson: 'Lê Bình Minh', phone: '0900000101', email: 'hq@binhminh-optical.example', tierCode: 'B',
    creditLimit: 80_000_000, paymentTermDays: 30, version: 3,
    branches: [
      { id: 1, branchCode: '179', nameBranch: 'District 3', address: '45 Đường Số 3, Quận 3, TP.HCM', contact: '0900 000 179', status: 'ACTIVE', receiverName: 'Phạm Thu Trang', email: 'district3@binhminh-optical.example' },
      { id: 2, branchCode: '182', nameBranch: 'Thu Duc', address: '8 Đường Số 12, TP. Thủ Đức', contact: '0900 000 182', status: 'ACTIVE', receiverName: 'Đỗ Minh Quân', email: 'thuduc@binhminh-optical.example' },
      { id: 3, branchCode: '185', nameBranch: 'Binh Thanh', address: '102 Đường Số 9, Quận Bình Thạnh, TP.HCM', contact: '0900 000 185', status: 'INACTIVE', receiverName: 'Lâm Ngọc Hân', email: 'binhthanh@binhminh-optical.example' },
    ],
    salesAssignments: [assignment(SALES_B, 250, 160), assignment(SALES_A, 160, null, 'Phân lại đại lý theo khu vực phụ trách.', ACCOUNTANT)],
    history: [
      created(250, SALES_B.person),
      { at: daysAgo(160), by: ACCOUNTANT, action: 'SALES_REASSIGNED', field: 'sales', oldValue: SALES_B.name, newValue: SALES_A.name, reason: 'Phân lại đại lý theo khu vực phụ trách.' },
      { at: daysAgo(40), by: ACCOUNTANT, action: 'CREDIT_TERMS', field: 'creditLimit', oldValue: '50.000.000', newValue: '80.000.000', reason: 'Duyệt đề xuất nâng hạn mức HM-2610-003.' },
    ],
  }, SALES_A, 250),
  dealer({
    id: 2, dealerCode: '41002', dealerName: 'Kính Mắt Hải Đăng', codeTax: '9900000102', address: '210 Đường Số 1, Quận 1, TP.HCM', discountPercent: 25,
    contactPerson: 'Phan Hải Đăng', phone: '0900000102', email: 'contact@haidang-eyewear.example', tierCode: 'A', creditLimit: 17_000_000, paymentTermDays: 45,
  }, SALES_B, 210),
  dealer({
    id: 3, dealerCode: '41003', dealerName: 'Kính Mắt Thảo Nguyên', codeTax: '9900000103', address: '5 Đường Số 2, Hà Đông, Hà Nội', discountPercent: 20,
    contactPerson: 'Hoàng Thảo Nguyên', phone: '0900000103', email: 'thaonguyen.optic@example.com', tierCode: 'A', creditLimit: 17_000_000,
    discountNote: 'Đại lý mới, chiết khấu theo chương trình khai trương',
  }, SALES_A, 85),
  dealer({
    id: 4, dealerCode: 'TMP41004', dealerName: 'Kính Mắt Phương Đông', codeTax: '9900000104', status: 'PENDING_APPROVAL', address: '220 Đường Số 5, Quận 5, TP.HCM',
    discountPercent: 68, contactPerson: 'Vũ Phương Đông', phone: '0900000104', email: 'phuongdong.optical@example.com', creditLimit: 20_000_000,
    businessLicenseUrl: '/mock/business-license-sample.svg',
  }, SALES_A, 1),
  dealer({
    id: 5, dealerCode: '41005', dealerName: 'Kính Mắt Sông Hàn', codeTax: '9900000105', status: 'INACTIVE', address: '15 Đường Số 4, Hải Châu, Đà Nẵng',
    discountPercent: 25, contactPerson: 'Đặng Sông Hàn', phone: '0900000105', email: 'songhan.eyecare@example.com', creditLimit: 30_000_000, paymentTermDays: 30,
  }, SALES_A, 340),
  dealer({
    id: 6, dealerCode: '41006', dealerName: 'Kính Mắt An Khang', codeTax: '9900000106', address: '33 Đường Số 6, Ninh Kiều, Cần Thơ', discountPercent: 30,
    contactPerson: 'Trịnh An Khang', phone: '0900000106', email: 'ankhang.optical@example.com', creditLimit: 24_000_000, paymentTermDays: 30,
  }, SALES_A, 150),
  dealer({
    id: 7, dealerCode: 'TMP41007', dealerName: 'Kính Mắt Ngọc Lan', codeTax: '9900000107', address: '77 Đường Số 8, Biên Hòa, Đồng Nai', discountPercent: 66,
    contactPerson: 'Mai Ngọc Lan', phone: '0900000107', email: 'ngoclan.optical@example.com', creditLimit: 30_000_000,
    businessLicenseUrl: '/mock/business-license-sample.svg',
  }, SALES_A, 25),
  dealer({
    id: 8, dealerCode: '41008', dealerName: 'Kính Mắt Trường Sơn', codeTax: '9900000108', status: 'REJECTED', address: '9 Đường Số 10, TP. Vinh, Nghệ An',
    discountPercent: 70, contactPerson: 'Ngô Trường Sơn', phone: '0900000108', email: 'truongson.optical@example.com', creditLimit: 20_000_000,
  }, SALES_A, 60),
  dealer({
    id: 9, dealerCode: '41009', dealerName: 'Kính Mắt Phú Quý', codeTax: '9900000109', address: '18 Đường Số 11, TP. Thủ Dầu Một, Bình Dương', discountPercent: 25,
    contactPerson: 'Lý Phú Quý', phone: '0900000109', email: 'phuquy.optical@example.com', creditLimit: 50_000_000, paymentTermDays: 60,
  }, SALES_B, 120),
  dealer({
    id: 10, dealerCode: 'TMP41010', dealerName: 'Kính Mắt Hòa Bình', codeTax: '9900000110', address: '4 Đường Số 14, TP. Vũng Tàu', discountPercent: 30,
    contactPerson: 'Tạ Hòa Bình', phone: '0900000110', email: 'hoabinh.optical@example.com', creditLimit: 8_000_000, paymentTermDays: 15,
    businessLicenseUrl: '/mock/business-license-sample.svg',
  }, SALES_A, 12),
]

const evidence = (id: number, by: string, days: number, reference: string, extra: Partial<PaymentRequestResponse['evidences'][number]> = {}) => ({
  id, submittedBy: by, submittedAt: daysAgo(days, 14), transferDate: dayOnly(days), bankReference: reference, note: null,
  files: [{ id: id * 10, name: `uy-nhiem-chi-${reference}.jpg`, type: 'IMAGE' as const, url: '' }], rejectedBy: null, rejectedAt: null, rejectReason: null, ...extra,
})
function payment(id: number, dealerId: number, code: string, amount: number, createdDays: number, by: string, extra: Partial<MockPaymentRequest> = {}): MockPaymentRequest {
  const dealerCode = DEALER_SEED.find(item => item.id === dealerId)!.dealerCode
  return {
    id, dealerId, requestCode: code, amount, note: null, transferContent: `${code} ${dealerCode} THANH TOAN CONG NO`, status: 'WAITING_FOR_EVIDENCE',
    createdBy: by, createdAt: daysAgo(createdDays), debtAtCreation: null, confirmedAmount: null, receivedDate: null, confirmedBy: null, confirmedAt: null,
    cancelledBy: null, cancelledAt: null, cancelReason: null, evidences: [], ...extra,
  }
}
const confirmed = (amount: number, days: number) => ({ status: 'CONFIRMED' as const, confirmedAmount: amount, receivedDate: dayOnly(days), confirmedBy: ACCOUNTANT, confirmedAt: daysAgo(days - 1, 10) })

export const PAYMENT_SEED: MockPaymentRequest[] = [
  payment(1, 1, 'YC-2610-011', 3_000_000, 33, SALES_A.person, { ...confirmed(3_000_000, 30), evidences: [evidence(1, SALES_A.person, 31, 'FT26100311')] }),
  payment(2, 1, 'YC-2611-014', 4_500_000, 4, SALES_A.person, { status: 'EVIDENCE_SUBMITTED', evidences: [evidence(2, SALES_A.person, 2, 'FT26110922')] }),
  // Evidence submitted by the sample Accountant account: that account must not confirm or reject it.
  payment(3, 1, 'YC-2611-015', 2_000_000, 3, SALES_A.person, { status: 'EVIDENCE_SUBMITTED', note: 'Chứng từ do Kế toán nộp hộ (thử chặn tự xác nhận).', evidences: [evidence(3, ACCOUNTANT, 1, 'FT26111033')] }),
  payment(4, 1, 'YC-2611-016', 5_000_000, 1, SALES_A.person, { note: 'Thanh toán đợt 2 tháng 11' }),
  payment(5, 1, 'YC-2611-009', 4_300_000, 9, SALES_A.person, { status: 'REJECTED', evidences: [evidence(5, SALES_A.person, 8, 'FT26110344', { rejectedBy: ACCOUNTANT, rejectedAt: daysAgo(7), rejectReason: 'Không tìm thấy giao dịch với mã tham chiếu này trên sao kê ngân hàng.' })] }),
  payment(6, 1, 'YC-2610-020', 3_000_000, 20, SALES_A.person, { status: 'CANCELLED', cancelledBy: SALES_A.person, cancelledAt: daysAgo(19), cancelReason: 'Đại lý đổi sang thanh toán gộp cuối tháng.' }),
  payment(7, 2, 'YC-2611-012', 5_400_000, 5, SALES_B.person),
  payment(8, 3, 'YC-2510-003', 1_696_000, 385, SALES_A.person, { ...confirmed(1_696_000, 380), evidences: [evidence(8, SALES_A.person, 381, 'FT25100155')] }),
  payment(9, 3, 'YC-2611-013', 3_900_000, 4, SALES_A.person),
  payment(10, 5, 'YC-2605-004', 2_212_500, 175, SALES_A.person, { ...confirmed(2_212_500, 170), evidences: [evidence(10, SALES_A.person, 171, 'FT26050466')] }),
  payment(11, 6, 'YC-2611-017', 10_000_000, 2, SALES_A.person, { status: 'EVIDENCE_SUBMITTED', evidences: [evidence(11, SALES_A.person, 1, 'FT26111177')] }),
  // Paid more than the delivered order: the rest is a prepayment for orders delivered later.
  payment(12, 9, 'YC-2610-025', 10_000_000, 17, SALES_B.person, { ...confirmed(10_000_000, 15), note: 'Đại lý chuyển trước cho đơn tiếp theo.', evidences: [evidence(12, SALES_B.person, 16, 'FT26102788')] }),
  payment(13, 7, 'YC-2611-018', 1_003_000, 4, SALES_A.person, { ...confirmed(1_003_000, 3), evidences: [evidence(13, SALES_A.person, 3, 'FT26110899')] }),
]

const decision = (by: string, days: number, note: string, status: 'APPROVED' | 'REJECTED' = 'APPROVED') => ({ status, decidedBy: by, decidedAt: daysAgo(days, 15), decisionNote: note })
const open = { status: 'PENDING' as const, decidedBy: null, decidedAt: null, decisionNote: null, closedReason: null }
const snapshot = (creditLimit: number, currentDebt: number, openOrders: number, overdueCount = 0, overdueAmount = 0) =>
  ({ creditLimit, currentDebt, openOrders, creditUsed: currentDebt + openOrders, availableCredit: creditLimit - currentDebt - openOrders, overdueCount, overdueAmount })

export const CREDIT_REQUEST_SEED: MockCreditRequest[] = [
  {
    id: 1, requestCode: 'HM-2610-003', type: 'RAISE_CREDIT_LIMIT', dealerId: 1, requestedBy: SALES_A.person, requestedAt: daysAgo(42),
    reason: 'Doanh số 3 tháng gần nhất tăng 40%, mở thêm chi nhánh Thủ Đức.', snapshot: { ...snapshot(50_000_000, 21_500_000, 18_200_000), tierCode: 'A' },
    requestedLimit: 80_000_000, approvedLimit: 80_000_000, requestedTierCode: 'B', heldOrder: null, closedReason: null,
    ...decision(ACCOUNTANT, 40, 'Đồng ý, đại lý thanh toán đúng hạn 6 tháng gần nhất.'),
  },
  {
    id: 2, requestCode: 'HM-2611-005', type: 'RELEASE_HELD_ORDER', dealerId: 3, requestedBy: SYSTEM, requestedAt: daysAgo(3), reason: null,
    snapshot: snapshot(17_000_000, 12_672_000, 3_104_000), requestedLimit: null, approvedLimit: null,
    heldOrder: { orderId: 105, orderCode: '41003-2611-005', total: 1_552_000, holdReasons: ['OVER_LIMIT'] }, ...open,
  },
  {
    id: 3, requestCode: 'HM-2611-006', type: 'RELEASE_HELD_ORDER', dealerId: 10, requestedBy: SYSTEM, requestedAt: daysAgo(1), reason: null,
    snapshot: snapshot(8_000_000, 6_580_000, 0), requestedLimit: null, approvedLimit: null,
    heldOrder: { orderId: 9019, orderCode: 'TMP41010-KD001-2611-034', total: 2_070_000, holdReasons: ['OVER_LIMIT'] }, ...open,
  },
  {
    id: 4, requestCode: 'HM-2611-007', type: 'RAISE_CREDIT_LIMIT', dealerId: 6, requestedBy: SALES_A.person, requestedAt: daysAgo(2),
    reason: 'Đại lý mở thêm cửa hàng thứ hai, sản lượng dự kiến tăng gấp đôi.', snapshot: snapshot(24_000_000, 17_990_000, 1_440_000),
    requestedLimit: 40_000_000, approvedLimit: null, heldOrder: null, ...open,
  },
  {
    id: 5, requestCode: 'HM-2611-002', type: 'RELEASE_HELD_ORDER', dealerId: 2, requestedBy: SYSTEM, requestedAt: daysAgo(6), reason: null,
    snapshot: snapshot(17_000_000, 12_225_000, 4_110_000), requestedLimit: null, approvedLimit: null,
    heldOrder: { orderId: 9020, orderCode: '41002-2611-029', total: 1_475_000 + 1_475_000 - Math.round(2_950_000 * 0.25), holdReasons: ['OVER_LIMIT'] },
    status: 'CLOSED', decidedBy: null, decidedAt: null, decisionNote: null, closedReason: 'Đơn đã bị huỷ.',
  },
]

export const APPROVAL_REQUEST_SEED: MockApprovalRequest[] = [
  {
    id: 1, requestCode: 'CK-2611-002', type: 'NEW_DEALER_TERMS', dealerId: 4, requestedBy: SALES_A.person, requestedAt: daysAgo(1),
    reason: 'Chuỗi 3 cửa hàng, cam kết doanh số 40 triệu/tháng.', currentDiscount: null, maxDiscount: 65, requestedDiscount: 68, order: null, warranty: null, ...open,
  },
  {
    id: 2, requestCode: 'CK-2609-001', type: 'DEALER_DISCOUNT', dealerId: 1, requestedBy: SALES_A.person, requestedAt: daysAgo(60), reason: 'Đối thủ chào giá thấp hơn 5%.',
    currentDiscount: 30, maxDiscount: 65, requestedDiscount: 35, order: null, warranty: null, closedReason: null,
    ...decision(DIRECTOR, 58, 'Chưa đủ doanh số để tăng chiết khấu, xem lại sau quý 4.', 'REJECTED'),
  },
  {
    id: 3, requestCode: 'CK-2609-004', type: 'NEW_DEALER_TERMS', dealerId: 8, requestedBy: SALES_A.person, requestedAt: daysAgo(59), reason: 'Đại lý yêu cầu chiết khấu như đối thủ.',
    currentDiscount: null, maxDiscount: 65, requestedDiscount: 70, order: null, warranty: null, closedReason: null,
    ...decision(DIRECTOR, 57, 'Chiết khấu 70% không phù hợp chính sách cho đại lý mới.', 'REJECTED'),
  },
  {
    id: 4, requestCode: 'CK-2611-005', type: 'ORDER_DISCOUNT', dealerId: 10, requestedBy: SALES_A.person, requestedAt: daysAgo(1),
    reason: 'Đơn khai trương cửa hàng, chiết khấu đặc biệt theo chương trình.', currentDiscount: 30, maxDiscount: 65, requestedDiscount: 70,
    order: { orderId: 9019, orderCode: 'TMP41010-KD001-2611-034', total: 2_070_000 }, warranty: null, ...open,
  },
  // Preferential prices of warranty remakes: the proposals live on the warranty requests (mockWarrantySeed 7 and 14).
  {
    id: 5, requestCode: 'CK-2611-006', type: 'WARRANTY_REMAKE_PRICE', dealerId: 1, requestedBy: SALES_A.person, requestedAt: daysAgo(1, 18),
    reason: 'Khách quen, đề nghị giảm 30% cho tròng làm lại.', currentDiscount: null, maxDiscount: 65, requestedDiscount: null, order: null,
    warranty: { warrantyRequestId: 7, warrantyRequestCode: 'WR-2611-007', ticketCode: 'TK-0118', originalOrderCode: '41001-2611-018', eyes: ['L'], qcResult: 'CHARGEABLE', standardPrice: 1_090_000, requestedPrice: 763_000 },
    ...open,
  },
  {
    id: 6, requestCode: 'CK-2611-004', type: 'WARRANTY_REMAKE_PRICE', dealerId: 1, requestedBy: SALES_A.person, requestedAt: daysAgo(1, 18),
    reason: 'Đơn hàng lớn trong tháng, đề nghị giá ưu đãi.', currentDiscount: null, maxDiscount: 65, requestedDiscount: null, order: null,
    warranty: { warrantyRequestId: 14, warrantyRequestCode: 'WR-2611-014', ticketCode: 'TK-0115', originalOrderCode: '41001-2611-015', eyes: ['L'], qcResult: 'CHARGEABLE', standardPrice: 1_210_000, requestedPrice: 900_000 },
    status: 'APPROVED', decidedBy: DIRECTOR, decidedAt: daysAgo(0, 8), decisionNote: null, closedReason: null,
  },
  {
    id: 7, requestCode: 'CK-2611-007', type: 'DEALER_DISCOUNT', dealerId: 6, requestedBy: SALES_A.person, requestedAt: daysAgo(2), reason: 'Đại lý đạt doanh số quý 3 vượt 20%.',
    currentDiscount: 30, maxDiscount: 65, requestedDiscount: 35, order: null, warranty: null, ...open,
  },
  // Approved / rejected samples of every type (each type has Pending, Approved and Rejected).
  {
    id: 8, requestCode: 'CK-2610-009', type: 'NEW_DEALER_TERMS', dealerId: 7, requestedBy: SALES_A.person, requestedAt: daysAgo(25), reason: 'Chuỗi kính mới, cam kết nhập độc quyền tròng ZenOptic.',
    currentDiscount: null, maxDiscount: 65, requestedDiscount: 66, order: null, warranty: null, closedReason: null,
    ...decision(DIRECTOR, 24, 'Đồng ý, xem lại chiết khấu sau 6 tháng.'),
  },
  {
    id: 9, requestCode: 'CK-2608-002', type: 'DEALER_DISCOUNT', dealerId: 9, requestedBy: SALES_B.person, requestedAt: daysAgo(100), reason: 'Đại lý thanh toán đúng hạn 2 quý liên tiếp.',
    currentDiscount: 20, maxDiscount: 65, requestedDiscount: 25, order: null, warranty: null, closedReason: null,
    ...decision(DIRECTOR, 98, 'Đồng ý từ đơn tiếp theo.'),
  },
  {
    id: 10, requestCode: 'CK-2611-003', type: 'ORDER_DISCOUNT', dealerId: 6, requestedBy: SALES_A.person, requestedAt: daysAgo(6), reason: 'Đơn trưng bày cho cửa hàng mới.',
    currentDiscount: 30, maxDiscount: 65, requestedDiscount: 68, order: { orderId: 9013, orderCode: '41006-KD001-2611-031', total: 1_440_000 }, warranty: null, closedReason: null,
    ...decision(DIRECTOR, 5, 'Đồng ý cho đơn trưng bày.'),
  },
  {
    id: 11, requestCode: 'CK-2611-008', type: 'ORDER_DISCOUNT', dealerId: 1, requestedBy: SALES_A.person, requestedAt: daysAgo(3), reason: 'Khách quen, đề nghị chiết khấu đặc biệt.',
    currentDiscount: 30, maxDiscount: 65, requestedDiscount: 70, order: { orderId: 9021, orderCode: '41001-KD001-2611-036', total: 2_820_000 }, warranty: null, closedReason: null,
    ...decision(DIRECTOR, 2, 'Chiết khấu 70% cho đơn lẻ không phù hợp chính sách. Đề nghị áp chiết khấu mặc định của đại lý.', 'REJECTED'),
  },
  {
    id: 12, requestCode: 'CK-2611-001', type: 'WARRANTY_REMAKE_PRICE', dealerId: 1, requestedBy: SALES_A.person, requestedAt: daysAgo(2, 9),
    reason: 'Đề nghị giảm giá tròng làm lại cho khách.', currentDiscount: null, maxDiscount: 65, requestedDiscount: null, order: null,
    warranty: { warrantyRequestId: 6, warrantyRequestCode: 'WR-2611-006', ticketCode: 'TK-0118', originalOrderCode: '41001-2611-018', eyes: ['R'], qcResult: 'CHARGEABLE', standardPrice: 970_000, requestedPrice: 800_000 },
    closedReason: null, ...decision(DIRECTOR, 1, 'Lỗi do lắp gọng tại cửa hàng, giữ giá tiêu chuẩn.', 'REJECTED'),
  },
]
