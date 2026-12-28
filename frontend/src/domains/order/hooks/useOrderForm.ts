import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { CreateRecallRequest, SaveRxOrderRequest, SubmitRxOrderRequest } from '@/types/order'
import { catalogApi } from '@/domains/catalog/api/catalogApi'
import { dealerApi } from '@/domains/dealer/api/dealerApi'
import { tokenStorage } from '@/services/tokenStorage'
import { orderApi } from '../api/orderApi'
import { toDealerContext, toFormService, toLensCatalogItem } from '../mappers/catalogMapper'

const MASTER_DATA = { staleTime: 10 * 60_000 }

/**
 * Thông tin đầu đơn (GBR-CM-11). Tài khoản đại lý: GET /dealers/me; Sales: đại lý được giao đã chọn (GET /dealers/{id},
 * BE-MISSING). Chi nhánh: GET /dealers/{id}/branches (tài khoản chi nhánh chỉ nhận chi nhánh của mình).
 */
async function loadDealerContext(dealerId?: number) {
  const dealer = dealerId ? await dealerApi.getDealer(dealerId) : await dealerApi.getMyDealer()
  const branches = await dealerApi.getDealerBranches(dealer.id)
  return toDealerContext(dealer, branches, dealerId ? null : tokenStorage.getUser()?.branchId ?? null)
}
const loadLenses = async () => (await catalogApi.getLensProducts()).map(toLensCatalogItem)
/** Mọi dịch vụ ACTIVE (GET /additional-services không kèm lensProductId); có lensProductId = chỉ dịch vụ hợp với dòng tròng đó. */
const loadServices = async (lensProductId?: number) => (await catalogApi.getServices(lensProductId)).map(toFormService)

/** Thông tin đầu đơn của tài khoản đại lý (đại lý, Sales phụ trách, chi nhánh); cũng dùng cho bộ lọc chi nhánh của danh sách. */
export function useDealerContext(enabled = true) {
  return useQuery({ queryKey: QUERY_KEYS.orders.formData('dealer'), queryFn: () => loadDealerContext(), enabled, ...MASTER_DATA })
}

/** Đầu đơn của Sales khi chưa chọn đại lý (mã nhập ở bước 1): mọi trường đại lý để trống. */
const NO_DEALER = { dealerId: 0, dealerCode: '', dealerName: '', taxCode: null, salesName: null, salesEmployeeCode: null, branchId: null, branches: [] }

/**
 * Mọi dữ liệu form đơn RX cần tải trước khi nhập (UC-DE-01 bước 2–7): tròng, dịch vụ, giới hạn kỹ thuật, đại lý.
 * `dealerId`: đại lý Sales đã chọn; `null` = Sales chưa chọn đại lý (không gọi API đại lý, đầu đơn để trống).
 */
export function useOrderFormData(dealerId?: number | null) {
  const lenses = useQuery({ queryKey: QUERY_KEYS.orders.formData('lenses'), queryFn: loadLenses, ...MASTER_DATA })
  const services = useQuery({ queryKey: QUERY_KEYS.orders.formData('services'), queryFn: () => loadServices(), ...MASTER_DATA })
  const limits = useQuery({ queryKey: QUERY_KEYS.orders.formData('limits'), queryFn: () => catalogApi.getTechnicalLimits(), ...MASTER_DATA })
  const dealer = useQuery({ queryKey: QUERY_KEYS.orders.formData(dealerId ? `dealer:${dealerId}` : 'dealer'), queryFn: () => loadDealerContext(dealerId ?? undefined), enabled: dealerId !== null, ...MASTER_DATA })
  const all = dealerId === null ? [lenses, services, limits] : [lenses, services, limits, dealer]
  return {
    lenses: lenses.data, services: services.data, limits: limits.data, dealer: dealerId === null ? NO_DEALER : dealer.data,
    isLoading: all.some(query => query.isLoading),
    error: all.find(query => query.error)?.error ?? null,
    refetch: () => all.forEach(query => { if (query.error) void query.refetch() }),
  }
}

/**
 * Sales chọn đại lý ở bước 1: tải trước thông tin đại lý rồi mới chuyển, để form đang mở nhận các trường đại lý tại chỗ
 * (không hiện màn chờ, không mất gì đã nhập).
 */
export function usePrefetchOrderDealer() {
  const queryClient = useQueryClient()
  return (dealerId: number) =>
    queryClient.fetchQuery({ queryKey: QUERY_KEYS.orders.formData(`dealer:${dealerId}`), queryFn: () => loadDealerContext(dealerId), ...MASTER_DATA })
}

// User 19/11: "Lưu nháp" chỉ giữ form trong session trình duyệt (utils/sessionDraft). BE 3abe8a3 không có nháp: đơn chỉ được
// tạo khi gửi, kèm ảnh sản phẩm trong cùng một request multipart.

/**
 * Gửi nội dung form và ảnh đã chọn (UC-DE-01): POST /rx-orders/submit. Server kiểm tra lại toàn bộ; nếu trả 422 đòi xác nhận
 * thì chưa lưu gì, form hỏi người dùng rồi gửi lại đúng nội dung đó kèm câu trả lời.
 */
export function useSubmitOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ body, submit, photos }: { body: SaveRxOrderRequest; submit: SubmitRxOrderRequest; photos?: File[] }) => orderApi.submit(body, submit, photos),
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ['orders', 'list'] }),
  })
}

/** UC-DE-13: gửi lại đơn bị trả lại sau khi sửa; làm mới chi tiết đơn và các danh sách. */
export function useResubmitOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: number; body: SaveRxOrderRequest & SubmitRxOrderRequest }) => orderApi.resubmit(id, body),
    onSuccess: order => { queryClient.setQueryData(QUERY_KEYS.orders.detail(order.id), order) },
    onSettled: () => void queryClient.invalidateQueries({ queryKey: ['orders', 'list'] }),
  })
}

/** UC-DE-13: rút (huỷ) đơn bị trả lại. Lỗi cũng tải lại đơn: 409 nghĩa là đơn vừa bị người khác đổi. */
export function useWithdrawOrder() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, reason, version }: { id: number; reason: string; version?: number }) => orderApi.withdraw(id, { reason, version }),
    onSuccess: order => { queryClient.setQueryData(QUERY_KEYS.orders.detail(order.id), order) },
    // A withdrawn "-BH" order frees its warranty request for the next one (UC-CS-14 step 1.1).
    onSettled: () => Promise.all([['orders', 'list'], QUERY_KEYS.warranty.all].map(queryKey => queryClient.invalidateQueries({ queryKey }))),
  })
}

/** Yêu cầu thu hồi đơn (UC-DE-03): gửi lý do; chi tiết đơn tải lại để hiện yêu cầu thu hồi đang chờ. */
export function useRequestRecall() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id: number; body: CreateRecallRequest }) => orderApi.requestRecall(id, body),
    onSuccess: (_request, { id }) => void queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.detail(id) }),
  })
}

/** Danh mục tròng kèm giá lẻ (màn danh mục của đại lý, thuộc tính sản phẩm ở chi tiết đơn). */
export function useLensCatalog() {
  return useQuery({ queryKey: QUERY_KEYS.orders.formData('lenses'), queryFn: loadLenses, ...MASTER_DATA })
}

/**
 * Dịch vụ hợp với từng dòng tròng (GET /additional-services?lensProductId= một lần cho mỗi tròng khác nhau; BE áp luật dịch vụ
 * và bỏ dịch vụ đánh vượt giới hạn bắt buộc). Kết quả: id tròng → các dịch vụ của dòng đó.
 * TODO(CHECK): form RX (OrderForm) vẫn hiện toàn bộ danh sách ACTIVE (dịch vụ chọn theo đơn) và server kiểm tra lại khi gửi;
 * dùng map này trong OrderForm khi được phép sửa component (quyết định 16/11: lọc theo từng dòng tròng).
 */
export function useServicesByLens(lensProductIds: readonly number[]) {
  const ids = [...new Set(lensProductIds)].sort((a, b) => a - b)
  const results = useQueries({
    queries: ids.map(id => ({ queryKey: QUERY_KEYS.orders.formData(`services:${id}`), queryFn: () => loadServices(id), ...MASTER_DATA })),
  })
  const byLens = new Map(ids.map((id, index) => [id, results[index]?.data ?? []] as const))
  return { byLens, isLoading: results.some(result => result.isLoading), error: results.find(result => result.error)?.error ?? null }
}
