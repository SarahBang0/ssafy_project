// FR-MYPAGE-01.10 (디자인 시안 v2): 입찰 관리(찜 · 보드 · 요약) 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { flushPromises } from '@vue/test-utils'
import { expect, vi } from 'vitest'

import { useAuthStore } from '@/stores/auth'
import { useWatchRemoveStore } from '@/stores/watchRemove'

// FR-WATCH-01.7 화면 테스트가 같이 쓰는 도우미 (spec 파일이 아니라 모으지 않는다).

export const LOGIN_DIALOG_TITLE = '로그인하면 찜할 수 있습니다'

export function deferred() {
  let resolve
  let reject
  const promise = new Promise((res, rej) => {
    resolve = res
    reject = rej
  })
  // 아무도 받지 않은 채 reject돼도(기능 미구현 Red) 처리되지 않은 거부로 실행이 깨지지 않게 한다. 받는 쪽은 그대로 거부를 받는다.
  promise.catch(() => {})
  return { promise, resolve, reject }
}

export function loginAs(id = 1) {
  useAuthStore().setLogin({ accessToken: 'access-token', member: { id } })
}

// 다음 한 번의 호출을 응답이 오지 않은 채로 붙잡는다. 테스트가 원하는 때 풀거나 실패시킨다.
export function hold(apiFn) {
  const request = deferred()
  apiFn.mockReturnValueOnce(request.promise)
  return request
}

// jsdom에는 visualViewport가 없다. v-dialog가 열릴 때 위치를 계산하며 쓰므로 빈 구현으로 채운다 (01.6 다이얼로그 테스트와 같다).
export function stubVisualViewport() {
  vi.stubGlobal('visualViewport', {
    width: window.innerWidth,
    height: window.innerHeight,
    offsetLeft: 0,
    offsetTop: 0,
    scale: 1,
    addEventListener() {},
    removeEventListener() {},
  })
}

// FR-WATCH-01.10 찬 하트를 눌러 열린 해제 확인에 「해제」로 답한다. 묻고 있지 않으면 실패한다
export async function confirmRemove() {
  expect(useWatchRemoveStore().open).toBe(true)
  useWatchRemoveStore().answer(true)
  await flushPromises()
}

// v-dialog는 body 쪽 오버레이로 옮겨 그려지고, jsdom에서는 닫혀도 요소가 남는다. 열려 있는지는 활성 표시로 본다.
export const openLoginDialog = () =>
  document.body.querySelector('[role="dialog"].v-overlay--active')

// 로그인 안내 창이 열릴 때까지 기다렸다가 창 안의 글자를 돌려준다 (안 열리면 시간 초과로 실패)
export async function waitLoginDialogText() {
  await vi.waitFor(() => expect(openLoginDialog()).not.toBeNull())
  return openLoginDialog().textContent
}

// 카드 안의 하트 버튼·문구 자리 (BidCard는 .bid-card__heart, 문구는 data-testid="watch-message")
// 카드(BidCard)와 줄(BidRow, FR-BID-02.22 12/08) 둘 다의 하트를 찾는다 (구조만 바뀌어 선택자를 넓힘)
export const heartOf = (card) => card.find('.bid-card__heart, .bid-row__heart')
export function messageOf(card) {
  const place = card.find('[data-testid="watch-message"]')
  expect(place.exists(), '하트 옆 문구 자리(data-testid="watch-message")가 있어야 한다').toBe(true)
  return place.text()
}
