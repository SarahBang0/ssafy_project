import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getChecklist } from '@/api/plans'
import * as api from '@/api/qualification'
import { addBidChecklist } from '@/api/watches'
import BidQualification from '@/components/biddetail/BidQualification.vue'
import { useAuthStore } from '@/stores/auth'

// FR-PLAN-06.7 (#1673): 서버 판정(면허 · 지역) 줄에 담는 글은 판정 문장이 아니라 할 일 문장이다.
// 표에 보이는 문장은 그대로다. AI 설명은 오지 않게 두어 서버 판정 줄만 고른다.
vi.mock('@/api/qualification', () => ({
  getQualification: vi.fn(),
  requestQualificationExplain: vi.fn(),
  getQualificationQuestion: vi.fn(),
}))
vi.mock('@/api/watches', () => ({ addBidChecklist: vi.fn() }))
vi.mock('@/api/plans', () => ({ getChecklist: vi.fn() }))

const add = vi.mocked(addBidChecklist)
const load = vi.mocked(getChecklist)

const reason = (code, values = {}) => ({
  code,
  groupNo: null,
  required: null,
  missing: null,
  limits: null,
  companyRegion: null,
  ...values,
})
const LICENSES = [
  { groupNo: 1, licenses: [{ code: '1468', name: '소프트웨어사업자' }] },
  {
    groupNo: 2,
    licenses: [
      { code: '0036', name: '정보통신공사업' },
      { code: '4993', name: '전기공사업' },
    ],
  },
]
const judged = ({ region, license }) => ({
  bidNoticeNo: 'R1',
  bidNoticeOrd: '000',
  canceled: false,
  status: 'UNKNOWN',
  region: { limits: ['경상남도 밀양시'], ...region },
  license: { groups: LICENSES, ...license },
  collectedAt: '2026-12-07T10:00:00+09:00',
})

let wrapper
async function mountSection(qualification, { watchId = null } = {}) {
  vi.mocked(api.getQualification).mockResolvedValue(qualification)
  useAuthStore().setLogin({ accessToken: 'a', member: { companyName: '(주)한빛소프트' } })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { template: '<div />' } }],
  })
  await router.push('/bids/R1')
  wrapper = mount(BidQualification, {
    props: { bidNo: 'R1', watched: true, watchId },
    global: { plugins: [router] },
  })
  await flushPromises()
}

const rowOf = (name) =>
  wrapper.findAll('tbody tr').find((tr) => tr.find('.qualification__name').text() === name)
// 지역 → 면허 순으로 골라 담고, 보낸 제목을 돌려준다
async function pickedTitles() {
  for (const name of ['지역 제한', '면허']) {
    const check = rowOf(name)?.find('input[type="checkbox"]')
    if (check?.exists()) await check.setValue(true)
  }
  await wrapper.get('[data-testid="checklist-pick-button"]').trigger('click')
  await flushPromises()
  return add.mock.calls.at(-1)[1]
}

describe('FR-PLAN-06.7 자격 검사 서버 판정 줄의 담는 글', () => {
  beforeEach(() => {
    vi.mocked(api.requestQualificationExplain).mockReturnValue(new Promise(() => {}))
    add.mockReset()
    add.mockResolvedValue({ added: 2, skipped: 0, items: [] })
    load.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
  })

  it('프로필에 면허 없음 → 「회사 프로필에 면허 등록」, 프로필에 소재지 없음 → 「회사 프로필에 소재지 등록」 (표 문장은 그대로)', async () => {
    await mountSection(
      judged({
        region: { status: 'UNKNOWN', reasons: [reason('COMPANY_REGION_EMPTY')] },
        license: { status: 'UNKNOWN', reasons: [reason('COMPANY_LICENSE_EMPTY')] },
      }),
    )
    expect(rowOf('면허').text()).toContain('회사 프로필에 면허가 없습니다')
    expect(rowOf('지역 제한').text()).toContain('회사 프로필에 소재지가 없습니다')
    expect(await pickedTitles()).toEqual(['회사 프로필에 소재지 등록', '회사 프로필에 면허 등록'])
  })

  it('필요한 면허 없음(방법 하나) → 「필요한 면허 준비 (A, B)」, 제한 지역 밖 → 「지역 제한 확인 (서울특별시, 경기도)」', async () => {
    await mountSection(
      judged({
        region: {
          status: 'NOT_MET',
          limits: ['서울특별시', '경기도'],
          reasons: [
            reason('REGION_MISMATCH', {
              limits: ['서울특별시', '경기도'],
              companyRegion: '경상남도 창원시',
            }),
          ],
        },
        license: {
          status: 'NOT_MET',
          groups: [LICENSES[1]],
          reasons: [
            reason('LICENSE_MISSING', {
              groupNo: 2,
              required: ['0036', '4993'],
              missing: ['0036', '4993'],
            }),
          ],
        },
      }),
    )
    expect(await pickedTitles()).toEqual([
      '지역 제한 확인 (서울특별시, 경기도)',
      '필요한 면허 준비 (정보통신공사업, 전기공사업)',
    ])
  })

  it('면허를 채우는 방법이 여럿이면 한 줄로 「필요한 면허 준비 (방법 1: A 또는 방법 2: B, C)」, 지역을 알 수 없음 → 「지역 제한 확인 (제한 지역)」', async () => {
    await mountSection(
      judged({
        region: {
          status: 'UNKNOWN',
          reasons: [
            reason('REGION_DETAIL_UNKNOWN', {
              limits: ['경상남도 밀양시'],
              companyRegion: '경상남도',
            }),
          ],
        },
        license: {
          status: 'NOT_MET',
          reasons: [
            reason('LICENSE_MISSING', { groupNo: 1, required: ['1468'], missing: ['1468'] }),
            reason('LICENSE_MISSING', {
              groupNo: 2,
              required: ['0036', '4993'],
              missing: ['0036', '4993'],
            }),
          ],
        },
      }),
    )
    expect(await pickedTitles()).toEqual([
      '지역 제한 확인 (경상남도 밀양시)',
      '필요한 면허 준비 (방법 1: 소프트웨어사업자 또는 방법 2: 정보통신공사업, 전기공사업)',
    ])
  })

  it('그 밖의 면허 이유 → 「면허 조건 확인」(같은 글은 한 번), 그 밖의 지역 이유 → 「지역 제한 확인」', async () => {
    await mountSection(
      judged({
        region: { status: 'UNKNOWN', reasons: [reason('LIMIT_NOT_COLLECTED')] },
        license: {
          status: 'UNKNOWN',
          reasons: [
            reason('LICENSE_CODE_EMPTY', { groupNo: 1 }),
            reason('LICENSE_CODE_EMPTY', { groupNo: 2 }),
          ],
        },
      }),
    )
    expect(await pickedTitles()).toEqual(['지역 제한 확인', '면허 조건 확인'])

    wrapper.unmount()
    await mountSection(
      judged({
        region: { status: 'UNKNOWN', reasons: [reason('REGION_NAME_EMPTY')] },
        license: { status: 'UNKNOWN', reasons: [reason('NEW_LICENSE_CODE')] },
      }),
    )
    expect(await pickedTitles()).toEqual(['지역 제한 확인', '면허 조건 확인'])
  })

  it('면허 이름 · 제한 지역이 하나도 없으면 괄호 없이 쓴다', async () => {
    await mountSection(
      judged({
        region: {
          status: 'NOT_MET',
          limits: [],
          reasons: [reason('REGION_MISMATCH', { limits: [], companyRegion: '경상남도' })],
        },
        license: {
          status: 'NOT_MET',
          reasons: [reason('LICENSE_MISSING', { groupNo: 1, required: [], missing: [] })],
        },
      }),
    )
    expect(await pickedTitles()).toEqual(['지역 제한 확인', '필요한 면허 준비'])
  })

  it('「이미 담김」도 새 글로 비교한다: 새 글이 담겨 있으면 「이미 담김」, 예전 문구만 있으면 체크 칸', async () => {
    load.mockResolvedValue({
      items: [
        { itemId: 1, title: '회사 프로필에 면허 등록', done: false, sortOrder: 1 },
        { itemId: 2, title: '회사 프로필에 소재지가 없습니다', done: false, sortOrder: 2 },
      ],
    })
    await mountSection(
      judged({
        region: { status: 'UNKNOWN', reasons: [reason('COMPANY_REGION_EMPTY')] },
        license: { status: 'UNKNOWN', reasons: [reason('COMPANY_LICENSE_EMPTY')] },
      }),
      { watchId: 37 },
    )
    expect(load).toHaveBeenCalledWith(37)
    expect(rowOf('면허').find('[data-testid="checklist-taken"]').exists()).toBe(true)
    expect(rowOf('지역 제한').find('input[type="checkbox"]').exists()).toBe(true)
  })
})
