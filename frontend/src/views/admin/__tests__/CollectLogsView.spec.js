import { flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import ApiError from '@/api/ApiError'
import { getCollectLogs } from '@/api/admin'
import { useAuthStore } from '@/stores/auth'
import CollectLogsView from '@/views/admin/CollectLogsView.vue'

vi.mock('@/api/admin')

// 서버 FR-ADMIN-01.3 응답 한 줄 모양 (ADMIN.md 01.3 1번)
const log = (id, extra = {}) => ({
  id,
  jobType: 'BID',
  status: 'SUCCESS',
  rangeStart: '2026-12-03T10:00:00+09:00',
  rangeEnd: '2026-12-03T12:00:00+09:00',
  insertedCount: 12,
  updatedCount: 3,
  failedCount: 0,
  retryCount: 0,
  errorCode: null,
  errorMessage: null,
  startedAt: '2026-12-03T12:00:03+09:00',
  finishedAt: '2026-12-03T12:00:17+09:00',
  durationSeconds: 14,
  ...extra,
})
const pageOf = (items, extra = {}) => ({
  items,
  page: 1,
  size: 20,
  totalCount: items.length,
  ...extra,
})
const member = (admin) => ({
  id: 1,
  name: '관리자',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '우리(주)',
  admin,
})

const originalWidth = window.innerWidth
async function setWidth(width) {
  window.innerWidth = width
  window.dispatchEvent(new Event('resize'))
  await new Promise((resolve) => setTimeout(resolve, 150))
}

let wrapper
let router
async function mountView({ path = '/admin/collect-logs', admin = true, width = 1280 } = {}) {
  await setWidth(width)
  useAuthStore().setLogin({ accessToken: 'a', member: member(admin) })
  router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/admin/collect-logs', name: 'collect-logs', component: CollectLogsView },
      { path: '/:any(.*)*', component: { render: () => null } },
    ],
  })
  await router.push(path)
  wrapper = mount({ template: '<router-view />' }, { global: { plugins: [router] } })
  await flushPromises()
}

const rows = () => wrapper.findAll('[data-testid="collect-log-row"]')
// FR-BID-01.39(12/11): select → UiSelect. 고른 글자를 읽고, 칸을 열어 이름으로 항목을 눌러 고른다 (기대값은 그대로)
const selectOf = (testid) => wrapper.find(`[data-testid="${testid}"]`)
const chosenText = (testid) => selectOf(testid).find('.ui-select__field').text()
const choose = async (testid, label) => {
  await selectOf(testid).find('.ui-select__field').trigger('click')
  await selectOf(testid)
    .findAll('[role="option"]')
    .find((o) => o.text() === label)
    .trigger('click')
}

beforeEach(() => {
  vi.mocked(getCollectLogs)
    .mockReset()
    .mockResolvedValue(pageOf([log(2), log(1)]))
})
afterEach(async () => {
  wrapper?.unmount()
  wrapper = null
  await setWidth(originalWidth)
})

describe('FR-ADMIN-01.4 수집 이력 화면', () => {
  it('[1·3] 관리자: 1쪽 20줄을 거르기 없이 부르고 서버 순서대로 그린다', async () => {
    await mountView()
    expect(getCollectLogs).toHaveBeenCalledTimes(1)
    expect(getCollectLogs).toHaveBeenCalledWith({
      page: 1,
      size: 20,
      jobType: undefined,
      status: undefined,
    })
    expect(rows()).toHaveLength(2)
  })

  it('[1] 관리자가 아니면 API를 부르지 않고 「볼 수 있는 권한이 없습니다」', async () => {
    await mountView({ admin: false })
    expect(getCollectLogs).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('볼 수 있는 권한이 없습니다')
    expect(wrapper.find('table').exists()).toBe(false)
  })

  it('[1] 서버가 403이면 같은 문구이고 「다시 시도」는 없다', async () => {
    vi.mocked(getCollectLogs).mockRejectedValue(
      new ApiError({ code: 'FORBIDDEN', status: 403, message: 'x' }),
    )
    await mountView()
    expect(wrapper.text()).toContain('볼 수 있는 권한이 없습니다')
    expect(wrapper.text()).not.toContain('다시 시도')
  })

  it('[4] 주소의 종류 · 상태 · 쪽으로 부르고, 고르기에 그 값이 보인다', async () => {
    await mountView({ path: '/admin/collect-logs?jobType=PRE_SPEC&status=FAILED&page=2' })
    expect(getCollectLogs).toHaveBeenCalledWith({
      page: 2,
      size: 20,
      jobType: 'PRE_SPEC',
      status: 'FAILED',
    })
    expect(chosenText('collect-logs-job-type')).toBe('종류: 사전규격')
    expect(chosenText('collect-logs-status')).toBe('상태: 실패')
  })

  it('[4] 거르기를 바꾸면 주소에 남고 1쪽부터 다시 부른다. 뒤로 가기면 앞 조건으로 돌아간다', async () => {
    await mountView({ path: '/admin/collect-logs?page=3' })
    vi.mocked(getCollectLogs).mockClear()
    await choose('collect-logs-status', '상태: 실패')
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({ status: 'FAILED' })
    expect(getCollectLogs).toHaveBeenLastCalledWith({
      page: 1,
      size: 20,
      jobType: undefined,
      status: 'FAILED',
    })

    router.back()
    await flushPromises()
    await new Promise((resolve) => setTimeout(resolve, 0))
    await flushPromises()
    expect(router.currentRoute.value.query).toEqual({ page: '3' })
    expect(getCollectLogs).toHaveBeenLastCalledWith({
      page: 3,
      size: 20,
      jobType: undefined,
      status: undefined,
    })
  })

  it('[5] 칸 아홉 개와 값 글자: 시각 · 구간 · 건수 · 소요 · 상태 · 오류', async () => {
    vi.mocked(getCollectLogs).mockResolvedValue(
      pageOf([
        log(1, {
          jobType: 'BID_LIMIT',
          durationSeconds: 130,
          errorCode: '22',
          errorMessage: '한도 초과',
        }),
      ]),
    )
    await mountView()
    const heads = wrapper.findAll('thead th').map((th) => th.text())
    expect(heads).toEqual([
      '시작 시각',
      '종류',
      '수집 구간',
      '신규',
      '변경',
      '실패',
      '소요 시간',
      '상태',
      '오류',
    ])
    const cells = rows()[0]
      .findAll('td')
      .map((td) => td.text())
    expect(cells).toEqual([
      '2026.12.03 12:00',
      '제한 조건',
      '2026.12.03 10:00 ~ 12:00',
      '12',
      '3',
      '0',
      '2분 10초',
      '성공',
      '(22) 한도 초과',
    ])
  })

  it('[5] 진행 중 회차: 끝 시각 · 소요 시간이 없으면 「-」', async () => {
    vi.mocked(getCollectLogs).mockResolvedValue(
      pageOf([log(1, { status: 'RUNNING', finishedAt: null, durationSeconds: null })]),
    )
    await mountView()
    const cells = rows()[0]
      .findAll('td')
      .map((td) => td.text())
    expect(cells[6]).toBe('-')
    expect(cells[7]).toBe('진행 중')
    expect(cells[8]).toBe('-')
  })

  it('[6] 실패 줄만 옅은 붉은 바탕 클래스이고 상태 칸에 「실패」 글자가 있다', async () => {
    vi.mocked(getCollectLogs).mockResolvedValue(
      pageOf([log(2), log(1, { status: 'FAILED', errorCode: '22' })]),
    )
    await mountView()
    expect(rows()[0].classes()).not.toContain('collect-logs__row--failed')
    expect(rows()[1].classes()).toContain('collect-logs__row--failed')
    expect(rows()[1].findAll('td')[7].text()).toBe('실패')
  })

  it('[7] 불러오는 중 안내가 먼저 보인다', async () => {
    vi.mocked(getCollectLogs).mockReturnValue(new Promise(() => {}))
    await mountView()
    expect(wrapper.find('[role="status"]').text()).toBe('수집 이력을 불러오는 중입니다')
  })

  it('[7] 빈 목록: 거르기가 없으면 「수집 이력이 없습니다」, 있으면 「조건에 맞는 수집 이력이 없습니다」', async () => {
    vi.mocked(getCollectLogs).mockResolvedValue(pageOf([]))
    await mountView()
    expect(wrapper.text()).toContain('수집 이력이 없습니다')
    expect(wrapper.text()).not.toContain('조건에 맞는')
    wrapper.unmount()
    await mountView({ path: '/admin/collect-logs?status=FAILED' })
    expect(wrapper.text()).toContain('조건에 맞는 수집 이력이 없습니다')
  })

  it('[7] 실패하면 안내와 「다시 시도」, 누르면 다시 부른다', async () => {
    vi.mocked(getCollectLogs).mockRejectedValueOnce(
      new ApiError({ code: 'NETWORK_ERROR', status: undefined, message: 'x' }),
    )
    await mountView()
    expect(wrapper.text()).toContain('수집 이력을 불러오지 못했습니다')
    const retry = wrapper.findAll('button').find((b) => b.text() === '다시 시도')
    await retry.trigger('click')
    await flushPromises()
    expect(getCollectLogs).toHaveBeenCalledTimes(2)
    expect(rows()).toHaveLength(2)
  })

  it('[7] 마지막 쪽을 넘은 쪽이면 마지막 쪽으로 바꿔 다시 부른다', async () => {
    vi.mocked(getCollectLogs)
      .mockResolvedValueOnce(pageOf([], { page: 9, totalCount: 21 }))
      .mockResolvedValueOnce(pageOf([log(1)], { page: 2, totalCount: 21 }))
    await mountView({ path: '/admin/collect-logs?page=9' })
    expect(router.currentRoute.value.query).toEqual({ page: '2' })
    expect(getCollectLogs).toHaveBeenLastCalledWith(expect.objectContaining({ page: 2 }))
    expect(rows()).toHaveLength(1)
  })

  it('[8] 360px: 표 대신 회차마다 카드 하나, 실패 카드는 붉은 바탕 클래스', async () => {
    vi.mocked(getCollectLogs).mockResolvedValue(
      pageOf([log(2), log(1, { status: 'FAILED', errorCode: '22', errorMessage: '한도 초과' })]),
    )
    await mountView({ width: 360 })
    expect(wrapper.find('table').exists()).toBe(false)
    const cards = wrapper.findAll('[data-testid="collect-log-card"]')
    expect(cards).toHaveLength(2)
    expect(cards[1].classes()).toContain('collect-logs__card--failed')
    expect(cards[1].text()).toContain('실패')
    expect(cards[1].text()).toContain('(22) 한도 초과')
  })
})
