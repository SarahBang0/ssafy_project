// FR-BID-06.11 회사 프로필의 기업 규모·직접생산확인증명서 (06.5 키: scale, directProduction).
// TODO(API): 서버(#831)가 아직 없어 이 브라우저 메모리에만 둔다 (새로고침하면 비워짐).
//   생기면 이 파일을 지우고, GET /companies/me 응답의 두 키를 쓰고 saveProfile(api/companies.js) 본문에 두 키를 더한다.
//   가짜 데이터를 끈 배포(VITE_USE_MOCK=false)에서는 화면이 이 파일을 부르지 않는다.
export const COMPANY_SCALES = [
  { value: 'MICRO', label: '소상공인' },
  { value: 'SMALL', label: '소기업' },
  { value: 'MEDIUM', label: '중기업' },
  { value: 'MIDDLE', label: '중견기업' },
  { value: 'LARGE', label: '대기업' },
]

const stored = { scale: null, directProduction: null }

/** { scale, directProduction } (없으면 null) */
export function readCompanyExtra() {
  return { ...stored }
}

/** 전체 교체: 없거나 null이면 null (06.5 3번과 같음) */
export function saveCompanyExtra({ scale, directProduction }) {
  stored.scale = scale ?? null
  stored.directProduction = directProduction ?? null
  return { ...stored }
}
