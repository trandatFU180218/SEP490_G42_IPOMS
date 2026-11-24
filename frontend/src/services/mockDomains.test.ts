import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import cases from './mockDomains.cases.json'
import { isBeMissingPath, mockDomainOf, parseMockDomains } from './mockDomains'

// mockDomains.cases.json: [service function, sample path, domain folder of the function], one per path of domains/*/api.
// Regenerate it when a service function is added (docs/api-wiring-guide.md § Mock).
describe('mock per domain', () => {
  test('every service path maps to the domain of its service function', () => {
    for (const [fn, path, domain] of cases as [string, string, string][]) assert.equal(mockDomainOf(path), domain, `${fn} ${path}`)
  })
  test('base URL, query string and unknown paths', () => {
    assert.equal(mockDomainOf('/api/v1/dealers/me?x=1'), 'dealer')
    assert.equal(mockDomainOf('http://localhost:8080/api/v1/jobs/3/defect-reports'), 'quality')
    assert.equal(mockDomainOf('/health'), null)
  })
  test('registered Section C endpoints are not forced onto the mock', () => {
    assert.equal(isBeMissingPath('/api/v1/employees?department=PRODUCTION'), false)
    assert.equal(isBeMissingPath('/api/v1/employees', 'post'), false)
    assert.equal(isBeMissingPath('/employees/lookup'), false)
    assert.equal(isBeMissingPath('/employees/lookup?department=PRODUCTION'), false)
    assert.equal(isBeMissingPath('/employees/3', 'PUT'), false)
    assert.equal(isBeMissingPath('/users/3/roles', 'put'), false)
    assert.equal(isBeMissingPath('/reports/worker-statistics'), false)
    assert.equal(isBeMissingPath('/reports/production-statistics/sources'), false)
    assert.equal(isBeMissingPath('/dashboard/products/export'), false)
    assert.equal(isBeMissingPath('/warranty-requests/1/request-physical-lens', 'POST'), false)
  })
  test('VITE_MOCK_DOMAINS parsing', () => {
    assert.deepEqual([...parseMockDomains('dealer, Finance,unknown', false)], ['dealer', 'finance'])
    assert.equal(parseMockDomains('', true).size, 10)
    assert.equal(parseMockDomains(undefined, false).size, 0)
    assert.equal(parseMockDomains('all', false).size, 10)
  })
})
