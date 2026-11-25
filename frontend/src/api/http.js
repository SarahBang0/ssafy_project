import axios from 'axios'

// API 호출은 api/ 모듈에서만 이 인스턴스로 한다 (frontend/CLAUDE.md).
// 응답 { success, data, error } 처리·401 재발급 인터셉터는 로그인 기능(FR-USER-02)에서 붙인다.
const http = axios.create({
  baseURL: '/api',
  withCredentials: true,
})

export default http
