import http from './http'

// 홈 API (FR-BID-01.11)
// 홈 한 번에 필요한 자료(기준 시각·마감 임박·오늘 올라온 공고)를 받는다. 인자 없음, 캐시 없음.
// 돌려주는 값: 인터셉터가 꺼낸 data (07 「홈」 collectedAt·closingSoon·today), 오류는 ApiError 그대로.
export function getHome() {
  return http.get('/home')
}
