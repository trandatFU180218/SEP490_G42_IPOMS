import assert from 'node:assert/strict'
import { test } from 'node:test'
import { apiClient } from '@/services/apiClient'
import { catalogApi } from '@/domains/catalog/api/catalogApi'
import { dealerApi } from '@/domains/dealer/api/dealerApi'

test('Section C FE sends the backend method and import document fields', async () => {
  const original = apiClient.defaults.adapter
  const sent: { method: string | undefined; url: string | undefined; body: unknown }[] = []
  apiClient.defaults.adapter = async config => {
    sent.push({ method: config.method, url: config.url, body: config.data })
    return { config, data: { success: true, data: config.url?.endsWith('/validate')
      ? { rowCount: 1, createCount: 1, updateCount: 0, hiddenCount: 0, valid: true, errors: [] } : {} },
      headers: {}, status: 200, statusText: 'OK' }
  }
  try {
    await dealerApi.verifyCode(9, { officialCode: '41009', version: 1 })
    assert.equal(sent[0].method, 'put')
    assert.equal(sent[0].url, '/dealers/9/verify-code')
    // BE VerifyDealerCodeRequest: officialCode + version (reason optional).
    assert.deepEqual(JSON.parse(String(sent[0].body)), { officialCode: '41009', version: 1 })

    const result = await catalogApi.importFile('LENS', new File(['test'], 'products.xlsx'), true)
    assert.equal(sent[1].method, 'post')
    assert.equal(sent[1].url, '/lens-products/import/validate')
    assert.equal(((sent[1].body as FormData).get('file') as File).name, 'products.xlsx')
    assert.equal(result.added, 1)
  } finally {
    apiClient.defaults.adapter = original
  }
})
