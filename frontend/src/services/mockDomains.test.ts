import assert from 'node:assert/strict'
import { describe, test } from 'node:test'
import cases from './mockDomains.cases.json'
import { mockDomainOf, parseMockDomains } from './mockDomains'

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
  test('VITE_MOCK_DOMAINS parsing', () => {
    assert.deepEqual([...parseMockDomains('dealer, Finance,unknown', false)], ['dealer', 'finance'])
    assert.equal(parseMockDomains('', true).size, 10)
    assert.equal(parseMockDomains(undefined, false).size, 0)
    assert.equal(parseMockDomains('all', false).size, 10)
  })
})
