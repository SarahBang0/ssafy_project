// 공공조달분류(중분류) 목록. 분류 목록 API가 나올 때까지 상수 목 데이터를 돌려준다 (BID.md FR-BID-02 정한 것 27번).
// API 연결 전: 함수 이름·모양은 분류 목록 FR이 확정될 때 맞춘다.
// 이름은 docs/samples/bid/*.json 실제 응답의 pubPrcrmntMidClsfcNm 값(앞뒤 공백 지움)이다.
const CATEGORY_NAMES_MOCK = [
  'ICT사업 컨설팅',
  'SW 및 시스템 개발',
  '교육서비스',
  '기타',
  '매체제작',
  '문화재 조사/발굴 및 수리',
  '보험서비스',
  '시설물관리',
  '시장 및 여론조사',
  '운송서비스',
  '운영 및 유지관리',
  '임대',
  '청소 등',
  '폐기물 처리',
  '학술연구서비스',
  '행사 기획 및 대행',
  '홍보 및 마케팅',
  '환경관리 서비스',
]

// 돌려주는 값: 분류(중분류) 이름 배열 Promise
export function getCategories() {
  return Promise.resolve([...CATEGORY_NAMES_MOCK])
}
