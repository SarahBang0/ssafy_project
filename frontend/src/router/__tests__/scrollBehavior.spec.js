import { describe, expect, it } from 'vitest'

import router from '@/router'

// BUG-1552: 홈에서 아래로 내린 뒤 /bids로 가면 새 화면이 맨 위가 아니라 내려가 있던 높이에서 열렸다 (scrollBehavior 없음)
describe('BUG-1552 라우터 scrollBehavior', () => {
  const home = router.resolve('/')
  const bids = router.resolve('/bids')

  it('다른 화면으로 이동하면 맨 위로 간다', () => {
    const scrollBehavior = router.options.scrollBehavior

    const position = scrollBehavior?.(bids, home, null)

    expect(position).toEqual({ top: 0 })
  })

  it('뒤로 · 앞으로 가기(savedPosition 있음)는 저장된 위치로 돌아간다', () => {
    const scrollBehavior = router.options.scrollBehavior
    const savedPosition = { left: 0, top: 640 }

    const position = scrollBehavior?.(home, bids, savedPosition)

    expect(position).toEqual(savedPosition)
  })

  it('해시가 있으면 그 요소로 간다', () => {
    const scrollBehavior = router.options.scrollBehavior
    const withHash = router.resolve('/bids/R25BK00000001#bid-posts')

    const position = scrollBehavior?.(withHash, withHash, null)

    expect(position).toEqual({ el: '#bid-posts' })
  })

  it('같은 경로에서 쿼리만 바뀌면(해시 · savedPosition 없음) 위치를 그대로 둔다', () => {
    const scrollBehavior = router.options.scrollBehavior
    const page1 = router.resolve('/bids?page=1')
    const page2 = router.resolve('/bids?page=2')

    const position = scrollBehavior?.(page2, page1, null)

    expect(position).toBe(false)
  })
})
