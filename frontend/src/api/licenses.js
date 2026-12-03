import http from './http'

// 면허 검색 API (FR-USER-03.9)
// 보유 면허를 이름의 일부로 찾는다. GET /licenses?keyword=. 응답 { licenses }에서 licenses 배열
// [{ code, name }]을 돌려준다. 검색어는 고치거나 거르지 않고 그대로 보낸다.
// 401 UNAUTHORIZED · 500 · 네트워크 오류는 ApiError로 던진다. timeout은 정하지 않는다.
export async function searchLicenses(keyword) {
  const { licenses } = await http.get('/licenses', { params: { keyword } })
  return licenses
}
