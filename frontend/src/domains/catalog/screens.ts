/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadLensBlankLookupPage = () => import('./pages/LensBlankLookupPage').then(m => m.LensBlankLookupPage)
