import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useAuth } from '@/hooks/useAuth'
import { tokenStorage } from '@/services/tokenStorage'
import type { ProfileChanges } from '@/types/profile'
import { PERSONAL_PROFILE_KEY } from '@/constants/queryKeys'
import { authApi } from '../api/authApi'

export function usePersonalProfile() {
  const { user, updateDisplayName } = useAuth(); const client = useQueryClient()
  const key = PERSONAL_PROFILE_KEY(user?.id)
  const query = useQuery({ queryKey: key, queryFn: authApi.getPersonalProfile, enabled: !!user, retry: false })
  const save = useMutation({ mutationFn: (value: ProfileChanges) => authApi.savePersonalProfile(value),
    onSuccess: value => { if (!tokenStorage.getToken()) return; updateDisplayName(value.fullName, value.avatarUrl); client.setQueryData(key, value) } })
  const password = useMutation({ mutationFn: ({ current, next }: { current: string; next: string }) => authApi.changeOwnPassword(current, next) })
  return { ...query, save, password }
}
