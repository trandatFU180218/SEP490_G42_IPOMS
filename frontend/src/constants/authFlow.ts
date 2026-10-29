/** Local fixture data is the default until the backend is connected explicitly. */
export const LOCAL_AUTH = import.meta.env.VITE_AUTH_SOURCE !== 'api'
export const LOCAL_TOKEN_PREFIX = 'ipoms-local:'
export const isLocalAuthToken = (token: string | null) => !!token?.startsWith(LOCAL_TOKEN_PREFIX)
