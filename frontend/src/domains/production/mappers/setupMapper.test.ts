import assert from 'node:assert/strict'
import { describe, it } from 'node:test'
import { toProductionSetup, type ProductionSetupDto } from './setupMapper'

const dto = (eyes: string[]) => ({
  orderId: 1,
  items: [{ itemId: 1, hasArCoat: true, eyes: eyes.map(eye => ({ eye })) }],
  recall: null,
  draft: null,
}) as unknown as ProductionSetupDto

const sides = (eyes: string[]) => toProductionSetup(dto(eyes)).items[0].eyes.map(eye => eye.eye)

describe('toProductionSetup eye order (GBR-CM-01)', () => {
  it('puts R before L when the server sends L first', () => {
    assert.deepEqual(sides(['L', 'R']), ['R', 'L'])
  })

  it('keeps R before L and a single eye unchanged', () => {
    assert.deepEqual(sides(['R', 'L']), ['R', 'L'])
    assert.deepEqual(sides(['L']), ['L'])
  })
})
