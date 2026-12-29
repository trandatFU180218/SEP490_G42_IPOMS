import assert from 'node:assert/strict'
import { test } from 'node:test'
import type { SaveRxOrderRequest } from '@/types/order'
import { sentItemEyes } from './orderMapper'

const eye = (side: 'R' | 'L', quantity: number) => ({ side, quantity, sph: -1, cyl: 0 })

test('mắt số lượng 0 và dòng không còn mắt nào không được gửi: thứ tự khớp đường dẫn lỗi của BE', () => {
  const body = { items: [
    { lensId: 1, frame: null, eyes: [eye('R', 0), eye('L', 1)] },
    { lensId: 1, frame: null, eyes: [eye('R', 0), eye('L', 0)] },
    { lensId: 1, frame: null, eyes: [eye('R', 1), eye('L', 1)] },
  ] } as unknown as SaveRxOrderRequest
  assert.deepEqual(sentItemEyes(body), [{ bodyIndex: 0, sides: ['L'] }, { bodyIndex: 2, sides: ['R', 'L'] }])
})
