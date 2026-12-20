import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import http from '@/api/http'
import PreSpecChecklist from '@/components/prespec/PreSpecChecklist.vue'
import { useAuthStore } from '@/stores/auth'

// FR-PRESPEC-02 준비할 것 미리보기
vi.mock('@/api/http', () => ({ default: { get: vi.fn(), post: vi.fn() } }))

const get = vi.mocked(http.get)
const post = vi.mocked(http.post)

const saved = {
  preSpecNo: 'PS1',
  checklist: {
    sections: [
      { name: '제출 서류', items: ['제안서 [근거 1]'] },
      { name: '투입 인력', items: [] },
      { name: '수행 실적', items: ['유사 실적 1건'] },
    ],
    citations: [{ n: 1, title: '규격서.pdf', location: '12쪽', url: null }],
    notice: null,
    madeAt: '2026-12-07T10:00:00+09:00',
  },
}

let router
let wrapper
async function mountChecklist(props = {}, { loggedIn = true } = {}) {
  if (loggedIn) useAuthStore().setLogin({ accessToken: 'a', member: { companyId: 1 } })
  const stub = { template: '<div />' }
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: stub },
      { path: '/login', component: stub },
    ],
  })
  await router.push('/')
  wrapper = mount(PreSpecChecklist, {
    props: { preSpecNo: 'PS1', ...props },
    global: { plugins: [router] },
  })
  await flushPromises()
}
// FR-PRESPEC-02.12: 960 이상은 분류 박스 + 한 표로 바뀌었다. 아래 기존 테스트는 960 미만 묶음 목록의 동작이라
// 폭만 600으로 정해 둔다 (기대값은 그대로). 넓은 배치는 맨 아래 「FR-PRESPEC-02.12」에서 1280으로 본다.
function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
}
beforeEach(() => setWidth(600))
afterEach(() => setWidth(1024))

const click = async (selector) => {
  await wrapper.find(selector).trigger('click')
  await flushPromises()
}

describe('FR-PRESPEC-02 준비할 것 미리보기', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  it('저장본이 있으면 개수와 표를 보이고 근거는 쪽수로 바꾼다', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist()

    // FR-PRESPEC-02.11: 줄마다 반복되던 「구분」 칸을 빼고 묶음 머리로 옮겨 칸 기대값을 고침 (근거는 그대로 쪽수)
    const cells = wrapper.findAll('tbody tr').map((tr) => tr.findAll('td').map((td) => td.text()))
    expect(cells).toEqual([
      ['제안서', '12쪽'],
      ['유사 실적 1건', '-'],
    ])
    expect(wrapper.text()).toContain('1개')
  })

  it('저장본이 없으면 만들기를 누른 뒤 2초마다 조회해 결과를 보인다', async () => {
    get.mockResolvedValueOnce({ preSpecNo: 'PS1', checklist: null })
    get.mockResolvedValueOnce({ status: 'DONE' })
    get.mockResolvedValueOnce(saved)
    post.mockResolvedValue({ questionId: 12, status: 'PENDING' })
    await mountChecklist()
    vi.useFakeTimers()
    await wrapper.find('.prep__make').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)

    expect(post).toHaveBeenCalledWith('/pre-specs/PS1/checklist')
    expect(get).toHaveBeenCalledWith('/ai/questions/12')
    expect(wrapper.findAll('tbody tr')).toHaveLength(2)
  })

  it('만든 시각을 KST로 보인다 (정한 것 6·11번)', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist()

    expect(wrapper.find('.prep__made').text()).toBe('2026.12.07 10:00에 만든 내용입니다')
  })

  it('읽을 수 있는 규격서가 없으면 저장본 대신 질문 결과의 안내를 보인다 (정한 것 7번)', async () => {
    get.mockResolvedValueOnce({ preSpecNo: 'PS1', checklist: null })
    get.mockResolvedValueOnce({ status: 'DONE', docNotice: '읽을 수 있는 규격서가 없습니다' })
    post.mockResolvedValue({ questionId: 12, status: 'PENDING' })
    await mountChecklist()
    vi.useFakeTimers()
    await wrapper.find('.prep__make').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)

    expect(get).toHaveBeenCalledTimes(2)
    expect(wrapper.find('.prep__doc-notice').text()).toBe('읽을 수 있는 규격서가 없습니다')
    expect(wrapper.text()).not.toContain('만들지 못했습니다')
  })

  // FR-PLAN-06.6 (12/09 지시 6 추가 ①): 담기 요구사항이 정해져 「2차 기본값: 체크박스와 담기를 숨긴다」를 새 기준으로 바꿈.
  // 같은 조건(찜함 · 저장본 있음)에서 이제는 줄마다 체크 칸과 담기 버튼이 있어야 한다. 줄 수 확인은 그대로 둔다.
  it('FR-PLAN-06.6: 찜했으면 줄마다 체크 칸과 「고른 항목 체크리스트에 담기」가 있다', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist({ watched: true })

    expect(wrapper.findAll('tbody tr')).toHaveLength(2)
    expect(wrapper.findAll('tbody input[type="checkbox"]')).toHaveLength(2)
    expect(wrapper.find('[data-testid="checklist-pick-button"]').text()).toContain(
      '고른 항목 체크리스트에 담기',
    )
  })

  it('비로그인이 만들기를 누르면 로그인 화면으로 간다', async () => {
    get.mockResolvedValue({ preSpecNo: 'PS1', checklist: null })
    await mountChecklist({}, { loggedIn: false })
    await click('.prep__make')

    expect(post).not.toHaveBeenCalled()
    expect(router.currentRoute.value.path).toBe('/login')
  })
})

// #965 AI 안내 문구와 실패 다시 시도
describe('#965 준비할 것 미리보기 안내 · 실패', () => {
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
  })
  afterEach(() => {
    wrapper?.unmount()
    vi.useRealTimers()
  })

  // FR-PRESPEC-01.11 3번: 청록 막대 대신 도는 아이콘 + 두 줄 문구
  it('FR-PRESPEC-01.11: 읽는 중이면 도는 아이콘(36)과 두 줄 문구를 보이고 막대는 없다', async () => {
    get.mockResolvedValueOnce({ preSpecNo: 'PS1', checklist: null })
    post.mockResolvedValue({ questionId: 12, status: 'PENDING' })
    await mountChecklist()
    vi.useFakeTimers()
    await wrapper.find('.prep__make').trigger('click')
    await flushPromises()

    const reading = wrapper.find('.prep__reading')
    expect(reading.attributes('role')).toBe('status')
    expect(reading.find('.ui-spinner').attributes('width')).toBe('36')
    expect(reading.find('.prep__reading-title').text()).toBe('AI가 사전규격서를 읽고 있습니다')
    expect(reading.find('.prep__reading-sub').text()).toBe(
      '보통 20~40초 걸립니다 · 다른 화면으로 가도 계속 읽습니다',
    )
    expect(wrapper.find('.v-progress-linear').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('잠시 기다려 주십시오')
  })

  it('표 아래 안내는 「AI가 찾은 내용입니다 · 규격서 원문을 확인해 주십시오」다', async () => {
    get.mockResolvedValue(saved)
    await mountChecklist()

    expect(wrapper.text()).toContain('AI가 찾은 내용입니다 · 규격서 원문을 확인해 주십시오')
    expect(wrapper.text()).not.toContain('공고문')
  })

  it('FAILED면 표 없이 실패 안내(alert)와 「다시 시도」이고, 누르면 다시 만들어 결과를 보인다', async () => {
    get.mockResolvedValueOnce({ preSpecNo: 'PS1', checklist: null })
    get.mockResolvedValueOnce({ status: 'FAILED', errorMessage: '답을 만들지 못했어요' })
    post.mockResolvedValue({ questionId: 12, status: 'PENDING' })
    await mountChecklist()
    vi.useFakeTimers()
    await wrapper.find('.prep__make').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)

    expect(wrapper.find('table').exists()).toBe(false)
    expect(wrapper.find('[role="alert"]').text()).toBe(
      '만들지 못했습니다. 잠시 후 다시 시도하십시오',
    )
    expect(wrapper.find('.prep__make').text()).toBe('다시 시도')
    expect(wrapper.text()).not.toContain('아직 정리한 내용이 없습니다')
    expect(wrapper.text()).not.toContain('AI가 찾은 내용입니다')

    get.mockResolvedValueOnce({ status: 'DONE' })
    get.mockResolvedValueOnce(saved)
    await wrapper.find('.prep__make').trigger('click')
    await vi.advanceTimersByTimeAsync(2000)

    expect(post).toHaveBeenCalledTimes(2)
    expect(wrapper.find('[role="alert"]').exists()).toBe(false)
    expect(wrapper.findAll('tbody tr')).toHaveLength(2)
  })

  it('다른 질문이 진행 중(429)이어도 실패 안내와 「다시 시도」다', async () => {
    get.mockResolvedValueOnce({ preSpecNo: 'PS1', checklist: null })
    post.mockRejectedValue(new ApiError({ code: 'AI_QUESTION_IN_PROGRESS', status: 429 }))
    await mountChecklist()
    await click('.prep__make')

    expect(wrapper.find('[role="alert"]').text()).toBe(
      '다른 AI 질문에 답하는 중입니다. 끝난 뒤 다시 눌러 주십시오',
    )
    expect(wrapper.find('.prep__make').text()).toBe('다시 시도')
  })

  describe('FR-PRESPEC-02.11 묶음 · 무엇 — 어떻게 · 짧은 근거', () => {
    const long = {
      preSpecNo: 'PS1',
      checklist: {
        sections: [
          { name: '제출 서류', items: [] },
          {
            name: '투입 인력',
            items: [
              'PM 1명 — 특급 기술자, 정보처리기사 이상 [근거 1]',
              '개발자 3명 — 중급 이상 — 상주 [근거 2, 1]',
              '보안 담당 상주',
            ],
          },
          { name: '수행 실적', items: ['유사 실적 — 최근 3년 1건 이상 [근거 3]'] },
        ],
        citations: [
          { n: 1, title: '과업지시서.hwp', location: 'Ⅱ. 과업내용 > 제3조 투입 인력', url: null },
          { n: 2, title: '규격서.pdf', location: 'p.12', url: null },
          { n: 3, title: '규격서.pdf', location: '', url: null },
        ],
        notice: null,
        madeAt: '2026-12-07T10:00:00+09:00',
      },
    }
    const groupHeads = () => wrapper.findAll('.prep__group-toggle')
    const rowsOf = (index) => wrapper.findAll('.prep__group')[index].findAll('tbody tr')

    it('[1] 묶음마다 이름과 개수가 있고, 항목이 있는 첫 묶음만 펼쳐 있다', async () => {
      get.mockResolvedValue(long)
      await mountChecklist()

      expect(groupHeads().map((b) => b.text())).toEqual([
        '제출 서류0개',
        '투입 인력3개',
        '수행 실적1개',
      ])
      expect(groupHeads().map((b) => b.attributes('aria-expanded'))).toEqual([
        'false',
        'true',
        'false',
      ])
      expect(wrapper.find('thead').text()).not.toContain('구분')
    })

    it('[1] 묶음 이름을 누르면 펴고 접는다', async () => {
      get.mockResolvedValue(long)
      await mountChecklist()

      await groupHeads()[2].trigger('click')
      expect(groupHeads()[2].attributes('aria-expanded')).toBe('true')
      await groupHeads()[1].trigger('click')
      expect(groupHeads()[1].attributes('aria-expanded')).toBe('false')
    })

    it('[2] 첫 「 — 」 앞은 굵은 무엇(th), 뒤는 어떻게이고, 없으면 두 칸을 합친 한 문장이다', async () => {
      get.mockResolvedValue(long)
      await mountChecklist()

      const [pm, dev, sec] = rowsOf(1)
      expect(pm.find('th.prep__what').text()).toBe('PM 1명')
      expect(pm.find('.prep__how').text()).toBe('특급 기술자, 정보처리기사 이상')
      expect(dev.find('th.prep__what').text()).toBe('개발자 3명')
      expect(dev.find('.prep__how').text()).toBe('중급 이상 — 상주')
      expect(sec.find('th').exists()).toBe(false)
      expect(sec.find('.prep__sentence').attributes('colspan')).toBe('2')
      expect(sec.find('.prep__sentence').text()).toBe('보안 담당 상주')
      expect(wrapper.text()).not.toContain('[근거')
    })

    it('[3] 근거는 첫 근거 목차의 마지막 「 > 」 뒤만 보이고, 누르면 모든 근거 전체가 보인다', async () => {
      get.mockResolvedValue(long)
      await mountChecklist()

      expect(rowsOf(1)[0].find('.prep__source-toggle').text()).toBe('제3조 투입 인력')
      const dev = rowsOf(1)[1] // [근거 2, 1]: 첫 근거는 2번
      const toggle = dev.find('.prep__source-toggle')
      expect(toggle.text()).toBe('p.12')
      expect(toggle.attributes('aria-expanded')).toBe('false')
      expect(dev.find('.prep__source-full').exists()).toBe(false)

      await toggle.trigger('click')

      expect(toggle.attributes('aria-expanded')).toBe('true')
      expect(dev.findAll('.prep__source-full li').map((li) => li.text())).toEqual([
        '규격서.pdf p.12',
        '과업지시서.hwp > Ⅱ. 과업내용 > 제3조 투입 인력',
      ])
    })

    it('[3] 쪽 · 목차가 없으면 문서 이름이고, 짧은 글과 전체가 같으면 누르는 버튼이 없다', async () => {
      get.mockResolvedValue(long)
      await mountChecklist()

      const source = rowsOf(2)[0].find('.prep__source')
      expect(source.text()).toBe('규격서.pdf')
      expect(source.find('button').exists()).toBe(false)
      expect(rowsOf(1)[2].find('.prep__source').text()).toBe('-')
    })

    it('[1] 항목이 없는 묶음은 펴면 「찾은 항목이 없습니다」다', async () => {
      get.mockResolvedValue(long)
      await mountChecklist()

      await groupHeads()[0].trigger('click')

      expect(wrapper.findAll('.prep__group')[0].find('.prep__none').text()).toBe(
        '찾은 항목이 없습니다',
      )
    })

    it('[6] 표는 table · row · rowheader · cell 역할이고 머리 칸은 무엇 · 어떻게 · 근거다', async () => {
      get.mockResolvedValue(long)
      await mountChecklist()

      const table = wrapper.findAll('.prep__group')[1].find('table')
      expect(table.attributes('role')).toBe('table')
      expect(table.findAll('thead th').map((th) => th.text())).toEqual(['무엇', '어떻게', '근거'])
      const row = table.find('tbody tr')
      expect(row.attributes('role')).toBe('row')
      expect(row.find('th').attributes('role')).toBe('rowheader')
    })
  })
})

describe('FR-PRESPEC-02.12 960 이상: 분류 박스 + 구분 · 준비할 것 · 근거 표', () => {
  const data = {
    preSpecNo: 'PS1',
    checklist: {
      sections: [
        { name: '제출 서류', items: ['제안서 — 30쪽 이내 [근거 1]', '정보보호 서약서'] },
        { name: '투입 인력', items: [] },
        { name: '수행 실적', items: ['유사 실적 1건'] },
      ],
      citations: [{ n: 1, title: '규격서.pdf', location: '12쪽', url: null }],
      notice: null,
      madeAt: '2026-12-07T10:00:00+09:00',
    },
  }
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
    setWidth(1280)
  })
  afterEach(() => wrapper?.unmount())

  const boxes = () => wrapper.findAll('.prep__box')
  // FR-PRESPEC-02.13: 줄마다 있던 「구분」 칸을 빼고 분류 머리줄로 옮겨, 분류 이름은 줄이 든 묶음의 머리줄에서 읽는다
  const rows = () =>
    wrapper.findAll('[data-testid="prep-group-body"]').flatMap((body) => {
      const name = body.find('.prep__group-name').text()
      return body
        .findAll('tr.prep__row')
        .map((tr) => [name, tr.find('.prep__item').text(), tr.find('.prep__source').text()])
    })

  it('AI 배지가 제목 앞에 있다', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    const badge = wrapper.find('[data-testid="prep-ai-badge"]')
    expect(badge.text()).toBe('AI')
    expect(badge.element.nextElementSibling.tagName).toBe('H2')
  })

  // FR-PRESPEC-02.13 3번: 머리 칸에서 「구분」이 빠져 기대값을 고침 (줄의 분류는 위 rows()가 머리줄에서 읽는다)
  it('0개 분류도 박스가 있고, 표는 모든 분류의 줄을 준비할 것 · 근거로 보이며 체크 칸이 없다', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    expect(boxes().map((b) => b.text())).toEqual(['제출 서류2개', '투입 인력0개', '수행 실적1개'])
    expect(boxes().every((b) => b.find('.prep__box-icon').exists())).toBe(true)
    expect(wrapper.findAll('thead th').map((th) => th.text())).toEqual(['준비할 것', '근거'])
    expect(rows()).toEqual([
      ['제출 서류', '제안서 — 30쪽 이내', '12쪽'],
      ['제출 서류', '정보보호 서약서', '-'],
      ['수행 실적', '유사 실적 1건', '-'],
    ])
    expect(wrapper.find('input[type="checkbox"]').exists()).toBe(false)
    expect(wrapper.find('.prep__group-toggle').exists()).toBe(false)
  })

  it('박스를 누르면 그 분류만 거르고 고른 박스만 눌림이며, 다시 누르면 모두 보인다', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    await boxes()[2].trigger('click')
    expect(rows().map((r) => r[0])).toEqual(['수행 실적'])
    expect(boxes().map((b) => b.attributes('aria-pressed'))).toEqual(['false', 'false', 'true'])
    expect(boxes()[2].classes()).toContain('prep__box--picked')

    await boxes()[2].trigger('click')
    expect(rows()).toHaveLength(3)
    expect(boxes().some((b) => b.classes().includes('prep__box--picked'))).toBe(false)
  })

  it('0개 분류 박스를 누르면 표 대신 「찾은 항목이 없습니다」다', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    await boxes()[1].trigger('click')
    expect(wrapper.find('table').exists()).toBe(false)
    expect(wrapper.find('.prep__none').text()).toBe('찾은 항목이 없습니다')
  })

  it('근거가 여럿이면 넓은 표에서도 눌러 전체를 본다 · 만든 시각과 안내 줄도 그대로다', async () => {
    get.mockResolvedValue({
      ...data,
      checklist: {
        ...data.checklist,
        citations: [{ n: 1, title: '과업지시서.hwp', location: 'Ⅱ. 과업내용 > 제3조', url: null }],
      },
    })
    await mountChecklist()

    const toggle = wrapper.find('.prep__source-toggle')
    expect(toggle.text()).toBe('제3조')
    await toggle.trigger('click')
    expect(wrapper.find('.prep__source-full').text()).toBe('과업지시서.hwp > Ⅱ. 과업내용 > 제3조')
    expect(wrapper.find('.prep__made').text()).toBe('2026.12.07 10:00에 만든 내용입니다')
    expect(wrapper.text()).toContain('AI가 찾은 내용입니다 · 규격서 원문을 확인해 주십시오')
  })
})

describe('FR-PRESPEC-02.13 960 이상 표: 분류 머리줄 · 「구분」 칸 없음', () => {
  const data = {
    preSpecNo: 'PS1',
    checklist: {
      sections: [
        { name: '제출 서류', items: ['제안서 — 30쪽 이내 [근거 1]', '정보보호 서약서'] },
        { name: '투입 인력', items: [] },
        { name: '수행 실적', items: ['유사 실적 1건'] },
      ],
      citations: [{ n: 1, title: '규격서.pdf', location: '12쪽', url: null }],
      notice: null,
      madeAt: '2026-12-07T10:00:00+09:00',
    },
  }
  beforeEach(() => {
    get.mockReset()
    post.mockReset()
    setWidth(1280)
  })
  afterEach(() => {
    wrapper?.unmount()
    setWidth(1024)
  })

  const bodies = () => wrapper.findAll('[data-testid="prep-group-body"]')
  const titles = () => bodies().map((body) => body.find('.prep__group-title'))
  const boxes = () => wrapper.findAll('.prep__box')

  it('[1][4] 항목이 있는 분류마다 묶음(tbody) 하나, 머리줄에 아이콘 · 이름 · n개 (0개 분류는 없음)', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    expect(bodies()).toHaveLength(2)
    expect(bodies().every((body) => body.attributes('role') === 'rowgroup')).toBe(true)
    expect(titles().map((th) => th.text())).toEqual(['제출 서류2개', '수행 실적1개'])
    expect(titles().map((th) => th.find('.prep__group-count').text())).toEqual(['2개', '1개'])
    const boxIcon = boxes()[0].find('.prep__box-icon svg').classes()
    const titleIcon = titles()[0].find('.prep__group-icon svg').classes()
    expect(titleIcon.filter((name) => name.startsWith('lucide-'))).toEqual(
      boxIcon.filter((name) => name.startsWith('lucide-')),
    )
    expect(titles()[0].find('.prep__group-icon').attributes('aria-hidden')).toBe('true')
    expect(boxes()[1].text()).toBe('투입 인력0개')
  })

  it('[1] 머리줄은 묶음 첫 줄의 묶음 제목 칸(scope="rowgroup")이고 모든 칸을 합친다, 항목 줄이 그 아래 이어진다', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    const first = bodies()[0].findAll('tr')
    expect(first[0].classes()).toContain('prep__group-row')
    expect(titles()[0].element.tagName).toBe('TH')
    expect(titles()[0].attributes('scope')).toBe('rowgroup')
    expect(titles()[0].attributes('role')).toBe('rowheader')
    expect(titles()[0].attributes('colspan')).toBe('2')
    expect(first.slice(1).map((tr) => tr.find('.prep__item').text())).toEqual([
      '제안서 — 30쪽 이내',
      '정보보호 서약서',
    ])
    expect(first.slice(1).every((tr) => tr.classes().includes('prep__row'))).toBe(true)
  })

  it('[3] 「구분」 칸이 없다: 머리 칸 · col · 줄 칸 모두', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    expect(wrapper.find('thead').text()).not.toContain('구분')
    expect(wrapper.findAll('.prep__table--wide col')).toHaveLength(2)
    expect(wrapper.find('.prep__group-cell').exists()).toBe(false)
    expect(wrapper.find('tr.prep__row').findAll('th, td')).toHaveLength(2)
  })

  it('[5] 분류 박스를 누르면 그 묶음(머리줄 포함)만, 다시 누르면 모두', async () => {
    get.mockResolvedValue(data)
    await mountChecklist()

    await boxes()[2].trigger('click')
    expect(titles().map((th) => th.text())).toEqual(['수행 실적1개'])
    expect(wrapper.findAll('tr.prep__row')).toHaveLength(1)

    await boxes()[2].trigger('click')
    expect(bodies()).toHaveLength(2)
    expect(wrapper.findAll('tr.prep__row')).toHaveLength(3)
  })

  it('[4] 모든 분류가 0개면 표 대신 「찾은 항목이 없습니다」', async () => {
    get.mockResolvedValue({
      ...data,
      checklist: {
        ...data.checklist,
        sections: data.checklist.sections.map((section) => ({ ...section, items: [] })),
      },
    })
    await mountChecklist()

    expect(wrapper.find('table').exists()).toBe(false)
    expect(wrapper.find('.prep__none').text()).toBe('찾은 항목이 없습니다')
  })

  it('[5] 찜했으면 체크 칸까지 머리줄이 세 칸을 합치고, 체크 칸은 항목 줄에만 있다', async () => {
    get.mockResolvedValue(data)
    await mountChecklist({ watched: true })

    expect(titles()[0].attributes('colspan')).toBe('3')
    expect(wrapper.findAll('.prep__group-row input').length).toBe(0)
    expect(wrapper.findAll('tr.prep__row input[type="checkbox"]')).toHaveLength(3)
    expect(wrapper.findAll('thead th').map((th) => th.text())).toEqual([
      '고르기',
      '준비할 것',
      '근거',
    ])
  })

  it('[5] 960 미만은 02.11 묶음 목록 그대로 (머리줄 표가 없다)', async () => {
    get.mockResolvedValue(data)
    setWidth(800)
    await mountChecklist()

    expect(wrapper.find('.prep__table--wide').exists()).toBe(false)
    expect(bodies()).toHaveLength(0)
    expect(wrapper.findAll('.prep__group-toggle')).toHaveLength(3)
  })
})
