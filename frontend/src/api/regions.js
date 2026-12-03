import http from './http'

// 지역 목록 API (FR-USER-03.9)
// 소재 지역 선택지. GET /regions. 응답 { regions }에서 regions 배열
// [{ name, districts }]을 돌려준다(서버가 준 순서 그대로).
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export async function getRegions() {
  const { regions } = await http.get('/regions')
  return regions
}
