// FR-BID-06 자격 검사 응답 → 표의 줄. 서버 판정(지역·면허) 뒤에 AI가 공고문에서 찾은 항목이 붙는다.
export const QUALIFICATION_STATUS = {
  MET: { label: '충족', tone: 'ok', icon: 'mdi-check' },
  NOT_MET: { label: '미충족', tone: 'warn', icon: 'mdi-close' },
  UNKNOWN: { label: '확인 필요', tone: 'mute', icon: 'mdi-help' },
}

const REASONS = {
  REGION_MISMATCH: '소재지가 제한 지역 밖입니다',
  REGION_DETAIL_UNKNOWN: '세부 지역을 확인해야 합니다',
  REGION_NAME_EMPTY: '공고의 지역 이름이 비어 있습니다',
  COMPANY_REGION_EMPTY: '프로필에 소재지가 없습니다',
  LIMIT_NOT_COLLECTED: '제한 조건을 아직 받지 못했습니다',
  LICENSE_MISSING: '필요한 면허가 없습니다',
  LICENSE_CODE_EMPTY: '공고의 면허 코드가 비어 있습니다',
  COMPANY_LICENSE_EMPTY: '프로필에 면허가 없습니다',
}

const reasonText = (reasons = []) =>
  [...new Set(reasons.map((reason) => REASONS[reason.code] ?? reason.code))].join(' · ')

// 면허 묶음: 묶음 안은 「또는」, 묶음끼리는 「그리고」
const licenseText = (groups = []) =>
  groups.map((group) => group.licenses.map((license) => license.name).join(' 또는 ')).join(', ')

function companyText(status, reasons) {
  if (status === 'MET') return '조건에 맞습니다'
  return reasonText(reasons) || '-'
}

export function qualificationRows(qualification, explain) {
  const { region, license } = qualification
  const server = [
    {
      key: 'region',
      name: '지역 제한',
      requirement: region.limits?.join(' · ') || '제한 없음',
      company: companyText(region.status, region.reasons),
      status: region.status,
      source: '나라장터',
    },
    {
      key: 'license',
      name: '면허',
      requirement: licenseText(license.groups) || '제한 없음',
      company: companyText(license.status, license.reasons),
      status: license.status,
      source: '나라장터',
    },
  ]
  const ai = (explain?.items ?? []).map((item, index) => ({
    key: `ai-${index}`,
    name: item.name,
    requirement: item.requirement,
    company: item.companyValue,
    status: item.status,
    source: item.citations?.map((cite) => cite.location || cite.title).join(', ') || '-',
    ai: true,
  }))
  return [...server, ...ai]
}
