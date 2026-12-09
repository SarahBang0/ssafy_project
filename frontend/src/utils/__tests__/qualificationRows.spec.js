import { describe, expect, it } from 'vitest'

import { qualificationRows, reasonText, sortRowsByStatus } from '@/utils/qualificationRows'

// FR-BID-06.10 이유 코드 → 문장 (BID.md 06.1·06.2·06.3의 코드 8개), 판정 표 줄
const reason = (code, values = {}) => ({
  code,
  groupNo: null,
  required: null,
  missing: null,
  limits: null,
  companyRegion: null,
  ...values,
})

describe('qualificationRows (FR-BID-06.10)', () => {
  it('문서의 이유 코드 8개를 문장으로 바꾸고, 모르는 코드는 「확인 필요」다', () => {
    const limits = ['경상남도 밀양시']
    expect(
      reasonText(reason('REGION_MISMATCH', { limits, companyRegion: '경상남도 창원시' })),
    ).toBe('회사 소재지(경상남도 창원시)가 제한 지역(경상남도 밀양시) 밖입니다')
    expect(reasonText(reason('REGION_DETAIL_UNKNOWN', { limits, companyRegion: '경상남도' }))).toBe(
      '회사 소재지(경상남도)만으로는 제한 지역(경상남도 밀양시)에 드는지 알 수 없습니다',
    )
    expect(reasonText(reason('REGION_NAME_EMPTY'))).toBe('공고의 제한 지역 이름이 비어 있습니다')
    expect(reasonText(reason('COMPANY_REGION_EMPTY'))).toBe('회사 프로필에 소재지가 없습니다')
    expect(reasonText(reason('LIMIT_NOT_COLLECTED'))).toBe(
      '나라장터 제한 조건을 아직 받지 못했습니다',
    )
    expect(
      reasonText(
        reason('LICENSE_MISSING', {
          groupNo: 2,
          required: ['1468'],
          missing: ['1468'],
        }),
        '',
        new Map([['1468', '소프트웨어사업자']]),
      ),
    ).toBe('필요한 면허가 없습니다 (방법 2: 소프트웨어사업자)')
    expect(reasonText(reason('LICENSE_CODE_EMPTY'))).toBe('공고의 면허 코드가 비어 있습니다')
    expect(reasonText(reason('COMPANY_LICENSE_EMPTY'))).toBe('회사 프로필에 면허가 없습니다')
    expect(reasonText(reason('NEW_CODE_FROM_SERVER'))).toBe('확인 필요')
  })

  it('면허 묶음은 「묶음 안 그리고, 묶음끼리 또는」이고, 모르는 판정 값은 확인 필요 줄이다', () => {
    const rows = qualificationRows({
      region: { status: 'MET', limits: [], reasons: [] },
      license: {
        status: 'SOMETHING_NEW',
        groups: [
          {
            groupNo: 1,
            licenses: [
              { code: '1468', name: '소프트웨어사업자' },
              { code: '0036', name: '정보통신공사업' },
            ],
          },
          { groupNo: 2, licenses: [{ code: '1426', name: '엔지니어링사업자' }] },
        ],
        reasons: [reason('UNHEARD_OF')],
      },
    })

    expect(rows[0]).toMatchObject({
      requirement: '제한 없음',
      company: '조건에 맞습니다',
      status: 'MET',
    })
    expect(rows[1]).toMatchObject({
      requirement: '(소프트웨어사업자 그리고 정보통신공사업) 또는 엔지니어링사업자',
      company: '확인 필요',
      status: 'UNKNOWN',
      profileLink: false,
    })
  })

  it('면허 이유는 코드 목록이라 같은 응답의 면허 묶음에서 이름을 찾고, 못 찾으면 코드를 보인다. 지역·면허 줄 근거에 쪽수가 없다', () => {
    const rows = qualificationRows({
      region: { status: 'MET', limits: [], reasons: [] },
      license: {
        status: 'NOT_MET',
        groups: [
          {
            groupNo: 1,
            licenses: [
              { code: '1468', name: '소프트웨어사업자' },
              { code: '0036', name: '정보통신공사업' },
            ],
          },
        ],
        reasons: [
          reason('LICENSE_MISSING', {
            groupNo: 1,
            required: ['1468', '0036'],
            missing: ['1468', '9999'],
          }),
        ],
      },
    })

    expect(rows[1]).toMatchObject({
      company: '필요한 면허가 없습니다 (방법 1: 소프트웨어사업자, 9999)',
      status: 'NOT_MET',
    })
    expect(rows.map((row) => row.source)).toEqual(['나라장터', '나라장터'])
  })

  it('AI 항목의 근거 번호를 응답 citations의 쪽수로 바꾼다', () => {
    const rows = qualificationRows(
      {
        region: { status: 'MET', limits: [], reasons: [] },
        license: { status: 'MET', groups: [], reasons: [] },
      },
      {
        items: [
          {
            name: '기업 규모',
            requirement: '중소기업',
            companyValue: '소기업',
            status: 'MET',
            citations: [1, 2],
          },
        ],
        citations: [
          { n: 1, title: '공고문', location: '5쪽' },
          { n: 2, title: '과업지시서', location: null },
        ],
      },
    )

    expect(rows[2]).toMatchObject({ name: '기업 규모', source: '5쪽, 과업지시서', ai: true })
  })
})

// FR-BID-06.12: 면허 이유의 「묶음 n」을 공고 조건 칸과 같은 「방법 n」으로 바꿔 위 두 기대 글자를 고침.
// FR-BID-06.12: 판정 순서 · 면허 묶음 이름 · 항목 아래 근거 글
describe('qualificationRows 줄 목록 (FR-BID-06.12)', () => {
  it('[1] sortRowsByStatus는 미충족 → 확인 필요 → 충족이고 같은 판정 안은 받은 순서다', () => {
    const rows = [
      { key: 'a', status: 'MET' },
      { key: 'b', status: 'UNKNOWN' },
      { key: 'c', status: 'NOT_MET' },
      { key: 'd', status: 'UNKNOWN' },
      { key: 'e', status: 'NOT_MET' },
    ]
    expect(sortRowsByStatus(rows).map((row) => row.key)).toEqual(['c', 'e', 'b', 'd', 'a'])
  })

  it('[4] 면허 줄은 묶음마다 이름 배열을 licenseGroups로 준다 (이름이 없으면 코드, 빈 묶음은 뺀다)', () => {
    const [, license] = qualificationRows({
      region: { status: 'MET', limits: [], reasons: [] },
      license: {
        status: 'NOT_MET',
        groups: [
          {
            groupNo: 1,
            licenses: [
              { code: '1', name: '가' },
              { code: '2', name: '' },
            ],
          },
          { groupNo: 2, licenses: [] },
          { groupNo: 3, licenses: [{ code: '3', name: '다' }] },
        ],
        reasons: [],
      },
    })
    expect(license.licenseGroups).toEqual([['가', '2'], ['다']])
  })

  // FR-MYPAGE-01.16 3번(디자이너 3차 정리): 쪽수는 「근거」 칸(row.pages)에만 보이므로 이름 아래 글의 「AI · 공고문 n쪽」 기대값만 「AI」로 고침.
  // 쪽수 목록은 아래 pages 기대값으로 그대로 확인한다.
  it('[2] 근거 글: 서버 줄은 「나라장터」, AI 줄은 쪽수가 있으면 「AI」(쪽수는 pages), 없으면 문서 이름, 둘 다 없으면 「AI」', () => {
    const rows = qualificationRows(
      {
        region: { status: 'MET', limits: [], reasons: [] },
        license: { status: 'MET', groups: [], reasons: [] },
      },
      {
        items: [
          { name: '가', status: 'MET', citations: [1, 2] },
          { name: '나', status: 'MET', citations: [3] },
          { name: '다', status: 'MET', citations: [] },
        ],
        citations: [
          { n: 1, title: '공고문.hwp', location: '2쪽' },
          { n: 2, title: '공고문.hwp', location: '2쪽' },
          { n: 3, title: '과업지시서.pdf', location: '' },
        ],
      },
    )
    expect(rows.map((row) => row.sourceLabel)).toEqual([
      '나라장터',
      '나라장터',
      'AI',
      'AI · 과업지시서.pdf',
      'AI',
    ])
    expect(rows.map((row) => row.pages ?? [])).toEqual([[], [], ['2쪽'], [], []])
  })
})
