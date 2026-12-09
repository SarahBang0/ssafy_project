import http from './http'

// 관리자 API (FR-ADMIN-01.3 서버, FR-ADMIN-01.4 화면). 관리자만 200이고, 관리자가 아니면 403 FORBIDDEN이다.

// 수집 이력. GET /admin/collect-logs?page=&size=&jobType=&status=
// data: { items[{ id, jobType, status, rangeStart, rangeEnd, insertedCount, updatedCount, failedCount, retryCount,
//   errorCode, errorMessage, startedAt, finishedAt, durationSeconds }], page, size, totalCount }
// jobType · status가 없으면 요청에 넣지 않는다(전체). 400 INVALID_INPUT · 401 · 403 FORBIDDEN · 500 · 네트워크는 ApiError로 던진다.
export function getCollectLogs({ page, size, jobType, status } = {}) {
  const params = { page, size }
  if (jobType) params.jobType = jobType
  if (status) params.status = status
  return http.get('/admin/collect-logs', { params })
}
