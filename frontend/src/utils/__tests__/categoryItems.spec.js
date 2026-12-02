import { describe, expect, it } from 'vitest'

import { toCategoryItems } from '../categoryItems'

// FR-BID-02.21 분류 API 응답의 groups를 선택 목록(Vuetify 3 VSelect items)으로 바꾼다.
describe('toCategoryItems (FR-BID-02.21)', () => {
  it('[3] 용역 묶음과 이름 없는 묶음(0건)을 대분류 제목 아래 「이름 (건수)」 선택지로 바꾼다', () => {
    const groups = [
      {
        largeName: '용역',
        count: 3,
        categories: [
          { name: 'SW 및 시스템 개발', count: 2 },
          { name: '교육서비스', count: 1 },
        ],
      },
      { largeName: null, count: 0, categories: [{ name: '임대', count: 0 }] },
    ]

    expect(toCategoryItems(groups)).toStrictEqual([
      { type: 'subheader', title: '용역' },
      { title: 'SW 및 시스템 개발 (2)', value: 'SW 및 시스템 개발' },
      { title: '교육서비스 (1)', value: '교육서비스' },
      { type: 'subheader', title: '기타' },
      { title: '임대 (0)', value: '임대' },
    ])
  })

  it.each([
    ['[]', []],
    ['null', null],
    ['undefined', undefined],
  ])('[4] groups가 %s이면 빈 배열이다', (_name, groups) => {
    expect(toCategoryItems(groups)).toStrictEqual([])
  })

  it('[5] 가운데 묶음의 categories가 비면 그 묶음은 제목도 없고 앞뒤 묶음은 그대로다', () => {
    const groups = [
      { largeName: '물품', count: 1, categories: [{ name: '사무용품', count: 1 }] },
      { largeName: '공사', count: 0, categories: [] },
      { largeName: '용역', count: 1, categories: [{ name: '교육서비스', count: 1 }] },
    ]

    expect(toCategoryItems(groups)).toStrictEqual([
      { type: 'subheader', title: '물품' },
      { title: '사무용품 (1)', value: '사무용품' },
      { type: 'subheader', title: '용역' },
      { title: '교육서비스 (1)', value: '교육서비스' },
    ])
  })

  it('[6] 이름에 쉼표가 든 「시설물관리, 청소 등」은 나누지 않고 선택지 하나다', () => {
    const groups = [
      {
        largeName: '용역',
        count: 0,
        categories: [{ name: '시설물관리, 청소 등', count: 0 }],
      },
    ]

    expect(toCategoryItems(groups)).toStrictEqual([
      { type: 'subheader', title: '용역' },
      { title: '시설물관리, 청소 등 (0)', value: '시설물관리, 청소 등' },
    ])
  })
})
