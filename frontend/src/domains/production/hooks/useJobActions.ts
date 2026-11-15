import { useMutation, useQueryClient } from '@tanstack/react-query'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { BatchCompleteRequest, CompleteJobRequest } from '@/types/production'
import { jobApi } from '../api/jobApi'
import { productionApi } from '../api/productionApi'

/** JOB actions can move the order too (first Start → In process, Ready to delivery), so the whole production group is refreshed. */
function useInvalidateProduction() {
  const queryClient = useQueryClient()
  return () => Promise.all([
    queryClient.invalidateQueries({ queryKey: QUERY_KEYS.production.all }),
    queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.all }),
  ])
}

export function useStartJob() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: (jobId: number) => jobApi.start(jobId), onSettled: invalidate })
}

export function useCompleteJob() {
  const invalidate = useInvalidateProduction()
  return useMutation({
    mutationFn: ({ jobId, ...body }: CompleteJobRequest & { jobId: number }) => jobApi.complete(jobId, body),
    onSettled: invalidate,
  })
}

/** All or nothing: the server rejects the whole batch when one JOB is not available. */
export function useBatchStartJobs() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: (jobIds: number[]) => jobApi.batchStart({ jobIds }), onSettled: invalidate })
}

export function useBatchCompleteJobs() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: (body: BatchCompleteRequest) => jobApi.batchComplete(body), onSettled: invalidate })
}

export function useMarkReadyToDelivery() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: (orderId: number) => productionApi.markReadyToDelivery(orderId), onSettled: invalidate })
}

/** UC-QC-01: QC Pass at QC1 / QC2. Defect lists are refreshed too because a passed JOB leaves the QC queue. */
export function useQcPass() {
  const invalidate = useInvalidateProduction()
  return useMutation({ mutationFn: (jobId: number) => jobApi.qcPass(jobId), onSettled: invalidate })
}
