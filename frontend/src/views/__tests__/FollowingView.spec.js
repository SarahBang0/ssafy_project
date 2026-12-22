import { DOMWrapper, flushPromises, mount } from '@vue/test-utils'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import { getFollowingAgencies, unfollowAgency } from '@/api/agencies'
import ApiError from '@/api/ApiError'
import { getMyFollowers, getMyFollowing } from '@/api/companyCards'
import { followCompany, unfollowCompany } from '@/api/follows'
import CompanyRow from '@/components/follow/CompanyRow.vue'
import { useAuthStore } from '@/stores/auth'
import FollowingView from '@/views/FollowingView.vue'

vi.mock('@/api/companyCards')
vi.mock('@/api/follows')
vi.mock('@/api/agencies')

const row = (companyId, extra = {}) => ({
  companyId,
  companyName: `회사${companyId}`,
  industry: 'SW',
  regionName: '서울',
  following: true,
  followedAt: '2026-12-05T10:00:00+09:00',
  latestPostTitle: null,
  ...extra,
})
const pageOf = (items, extra = {}) => ({
  items,
  page: 1,
  size: 20,
  totalCount: items.length,
  ...extra,
})
const member = {
  id: 1,
  name: '홍길동',
  email: 'a@b.com',
  role: 'OWNER',
  companyId: 10,
  companyName: '우리(주)',
}

let wrapper
async function mountView() {
  useAuthStore().setLogin({ accessToken: 'a', member })
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [{ path: '/:any(.*)*', component: { render: () => null } }],
  })
  await router.push('/me/follows')
  wrapper = mount(FollowingView, { attachTo: document.body, global: { plugins: [router] } })
  await flushPromises()
}
const panel = () => wrapper.find('[role="tabpanel"]')
const tabButton = (key) => wrapper.find(`[data-tab="${key}"]`)
// FR-BID-01.39(12/11): select → UiSelect. 칸을 열고 이름으로 항목을 눌러 고른다 (기대값은 그대로)
const select = () => wrapper.find('.ui-select')
const choose = async (label) => {
  await select().find('.ui-select__field').trigger('click')
  await select()
    .findAll('[role="option"]')
    .find((o) => o.text() === label)
    .trigger('click')
}

beforeEach(() => {
  vi.mocked(getMyFollowing)
    .mockReset()
    .mockResolvedValue(pageOf([row(1), row(2)]))
  vi.mocked(getMyFollowers)
    .mockReset()
    .mockResolvedValue(pageOf([row(3, { following: false })]))
  vi.mocked(unfollowCompany).mockReset()
  vi.mocked(getFollowingAgencies).mockReset().mockResolvedValue(pageOf([]))
  vi.mocked(unfollowAgency).mockReset()
})
afterEach(() => {
  wrapper?.unmount()
  wrapper = undefined
})

describe('FollowingView 실제 목록 (FR-FOLLOW-01.6)', () => {
  it('열리면 두 탭을 1쪽 · 20개 · 최신순으로 부르고 탭 건수는 서버 totalCount다', async () => {
    vi.mocked(getMyFollowing).mockResolvedValue(pageOf([row(1)], { totalCount: 41 }))
    await mountView()

    expect(getMyFollowing).toHaveBeenCalledWith({ page: 1, size: 20, sort: 'recent' })
    expect(getMyFollowers).toHaveBeenCalledWith({ page: 1, size: 20, sort: 'recent' })
    expect(tabButton('following').text()).toContain('41')
    expect(tabButton('followers').text()).toContain('1')
    expect(wrapper.find('[data-testid="mock-note"]').exists()).toBe(false)
  })

  it('팔로잉 탭 줄: 회사 화면 링크 · 업종 · 지역 · 최근 글 · 「팔로잉」 버튼', async () => {
    vi.mocked(getMyFollowing).mockResolvedValue(
      pageOf([row(1, { latestPostTitle: '첫 낙찰 후기' })]),
    )
    await mountView()

    expect(panel().find('a').attributes('href')).toBe('/companies/1')
    expect(panel().text()).toContain('SW · 서울')
    expect(panel().text()).toContain('최근 글: 첫 낙찰 후기')
    expect(panel().find('button[aria-pressed]').attributes('aria-pressed')).toBe('true')
  })

  it('줄 버튼은 취소 전에 확인 창을 띄우는 모드다 (01.4, 취소 동작은 FollowButton.spec)', async () => {
    await mountView()

    const rows = wrapper.findAllComponents(CompanyRow)
    expect(rows).toHaveLength(2)
    expect(rows.every((r) => r.props('confirmUnfollow') === true)).toBe(true)
    expect(rows.every((r) => r.props('showLatestPost') === true)).toBe(true)
  })

  it('「탈퇴한 회사」 줄(업종 · 지역 null)은 업종 줄 없이 남고 취소 버튼이 있다', async () => {
    vi.mocked(getMyFollowing).mockResolvedValue(
      pageOf([row(5, { companyName: '탈퇴한 회사', industry: null, regionName: null })]),
    )
    await mountView()

    expect(panel().text()).toContain('탈퇴한 회사')
    expect(panel().text()).not.toContain('null')
    expect(panel().find('.company-row .text-caption').exists()).toBe(false)
    expect(panel().find('button[aria-pressed="true"]').exists()).toBe(true)
  })

  it('「탈퇴한 회사」 줄은 회사 화면 링크가 없고(서버 정한 것 5번), 다른 줄은 링크가 있다', async () => {
    vi.mocked(getMyFollowing).mockResolvedValue(
      pageOf([row(5, { companyName: '탈퇴한 회사', industry: null, regionName: null }), row(6)]),
    )
    await mountView()

    const links = panel()
      .findAll('a')
      .map((a) => a.attributes('href'))
    expect(links).toEqual(['/companies/6'])
    expect(panel().text()).toContain('탈퇴한 회사')
  })

  it('왼쪽 메뉴를 따로 그리지 않는다 (묶음 틀의 공통 LNB 하나만)', async () => {
    await mountView()

    expect(wrapper.find('aside').exists()).toBe(false)
    expect(wrapper.find('.page-body--side').exists()).toBe(false)
  })

  it('팔로워 탭으로 바꾸면 팔로워 목록이고 버튼은 서버 following으로 시작한다', async () => {
    await mountView()

    await tabButton('followers').trigger('click')

    expect(panel().find('a').attributes('href')).toBe('/companies/3')
    expect(panel().find('button[aria-pressed]').attributes('aria-pressed')).toBe('false')
  })

  it.each([
    ['following', '팔로우한 회사가 없습니다'],
    ['followers', '팔로워가 없습니다'],
  ])('%s 탭이 비면 「%s」', async (key, message) => {
    vi.mocked(getMyFollowing).mockResolvedValue(pageOf([]))
    vi.mocked(getMyFollowers).mockResolvedValue(pageOf([]))
    await mountView()

    await tabButton(key).trigger('click')

    expect(panel().text()).toContain(message)
  })

  it('정렬을 바꾸면 두 탭 모두 1쪽부터 그 정렬로 다시 부른다', async () => {
    await mountView()

    await choose('가나다순')
    await flushPromises()

    expect(getMyFollowing).toHaveBeenLastCalledWith({ page: 1, size: 20, sort: 'name' })
    expect(getMyFollowers).toHaveBeenLastCalledWith({ page: 1, size: 20, sort: 'name' })
    await select().find('.ui-select__field').trigger('click')
    expect(
      select()
        .findAll('[role="option"]')
        .map((o) => o.text()),
    ).toEqual(['최신순', '오래된순', '가나다순'])
  })

  it('정렬 칸은 테두리형이고 처음에 「최신순」이 골라져 있다 (FR-REVIEW-06.6 10)', async () => {
    await mountView()

    expect(select().classes()).toContain('ui-select--outlined')
    expect(select().find('.ui-select__field').text()).toBe('최신순')
  })

  it('쪽이 둘 이상이면 쪽 넘김으로 그 탭의 2쪽을 부른다 (정렬은 그대로)', async () => {
    vi.mocked(getMyFollowing).mockResolvedValue(pageOf([row(1)], { totalCount: 30 }))
    await mountView()
    await choose('오래된순')
    await flushPromises()

    const two = panel()
      .findAll('.list-pagination button')
      .find((b) => b.text() === '2')
    await two.trigger('click')
    await flushPromises()

    expect(getMyFollowing).toHaveBeenLastCalledWith({ page: 2, size: 20, sort: 'oldest' })
  })

  it('실패하면 그 탭에 안내와 다시 시도 (다른 탭은 그대로)', async () => {
    vi.mocked(getMyFollowing)
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
      .mockResolvedValueOnce(pageOf([row(1)]))
    await mountView()

    expect(panel().text()).toContain('팔로잉 목록을 불러오지 못했습니다')
    await panel().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(getMyFollowing).toHaveBeenLastCalledWith({ page: 1, size: 20, sort: 'recent' })
    expect(panel().find('a').attributes('href')).toBe('/companies/1')
  })

  it('불러오는 동안은 로딩 안내다', async () => {
    vi.mocked(getMyFollowing).mockReturnValue(new Promise(() => {}))
    await mountView()

    expect(panel().find('[role="status"]').text()).toContain('목록을 불러오는 중입니다')
  })
})

const agencyRow = (agencyCode, extra = {}) => ({
  agencyCode,
  agencyName: `기관${agencyCode}`,
  followedAt: '2026-12-03T10:00:00+09:00',
  ...extra,
})

describe('FollowingView 관심 기관 탭 (FR-FOLLOW-03.10)', () => {
  it('셋째 탭 「관심 기관 n」이고 열 때 1쪽 · 20개로 부른다 (정렬은 보내지 않는다)', async () => {
    vi.mocked(getFollowingAgencies).mockResolvedValue(pageOf([agencyRow('A1')], { totalCount: 7 }))
    await mountView()

    const keys = wrapper.findAll('[role="tab"]').map((t) => t.attributes('data-tab'))
    expect(keys).toEqual(['following', 'followers', 'agencies'])
    expect(tabButton('agencies').text()).toBe('관심 기관 7')
    expect(getFollowingAgencies).toHaveBeenCalledWith({ page: 1, size: 20 })
  })

  it('이 탭에는 정렬 상자가 없고, 다른 탭에서 정렬을 바꿔도 다시 부르지 않는다', async () => {
    await mountView()
    await choose('가나다순')
    await flushPromises()
    expect(getFollowingAgencies).toHaveBeenCalledTimes(1)

    await tabButton('agencies').trigger('click')

    expect(select().exists()).toBe(false)
  })

  it('줄: 기관 화면 링크(코드 인코딩) · 「12/03 팔로우」 · 「팔로잉」 버튼', async () => {
    vi.mocked(getFollowingAgencies).mockResolvedValue(pageOf([agencyRow('A 1')]))
    await mountView()

    await tabButton('agencies').trigger('click')

    expect(panel().find('a').attributes('href')).toBe('/agencies/A%201')
    expect(panel().text()).toContain('12/03 팔로우')
    expect(panel().find('button[aria-pressed]').attributes('aria-pressed')).toBe('true')
    expect(panel().find('button[aria-pressed]').text()).toContain('팔로잉')
  })

  it('취소하면 줄이 남아 「팔로우」가 되고, 다른 탭에 갔다 와도 그대로다', async () => {
    vi.mocked(getFollowingAgencies).mockResolvedValue(pageOf([agencyRow('A1')]))
    vi.mocked(unfollowAgency).mockResolvedValue({ following: false })
    await mountView()
    await tabButton('agencies').trigger('click')

    await panel().find('button[aria-pressed]').trigger('click')
    await flushPromises()
    expect(unfollowAgency).toHaveBeenCalledWith('A1')
    expect(panel().find('button[aria-pressed]').text()).toContain('팔로우')
    expect(panel().find('button[aria-pressed]').attributes('aria-pressed')).toBe('false')

    await tabButton('followers').trigger('click')
    await tabButton('agencies').trigger('click')

    expect(panel().find('button[aria-pressed]').attributes('aria-pressed')).toBe('false')
    expect(panel().find('button[aria-pressed]').text()).toBe('팔로우')
  })

  it('취소가 실패하면 탭을 왕복해도 「팔로잉」이다', async () => {
    vi.mocked(getFollowingAgencies).mockResolvedValue(pageOf([agencyRow('A1')]))
    vi.mocked(unfollowAgency).mockRejectedValue(
      new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
    )
    await mountView()
    await tabButton('agencies').trigger('click')

    await panel().find('button[aria-pressed]').trigger('click')
    await flushPromises()
    await tabButton('followers').trigger('click')
    await tabButton('agencies').trigger('click')

    expect(panel().find('button[aria-pressed]').attributes('aria-pressed')).toBe('true')
    expect(panel().find('button[aria-pressed]').text()).toBe('팔로잉')
  })

  it('비면 「팔로우한 기관이 없습니다」와 팔로우 방법 안내 한 줄', async () => {
    await mountView()

    await tabButton('agencies').trigger('click')

    expect(panel().text()).toContain('팔로우한 기관이 없습니다')
    expect(panel().text()).toContain('공고 상세에서 수요기관을 눌러 팔로우할 수 있습니다')
  })

  it('실패하면 안내와 다시 시도, 누르면 같은 쪽을 다시 부른다', async () => {
    vi.mocked(getFollowingAgencies)
      .mockReset()
      .mockRejectedValueOnce(new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }))
      .mockResolvedValueOnce(pageOf([agencyRow('A1')]))
    await mountView()
    await tabButton('agencies').trigger('click')

    expect(panel().text()).toContain('관심 기관 목록을 불러오지 못했습니다')
    await panel().find('.retry-notice__button').trigger('click')
    await flushPromises()

    expect(getFollowingAgencies).toHaveBeenLastCalledWith({ page: 1, size: 20 })
    expect(panel().find('a').attributes('href')).toBe('/agencies/A1')
  })

  it('쪽이 둘 이상이면 쪽 넘김으로 2쪽을 부른다', async () => {
    vi.mocked(getFollowingAgencies).mockResolvedValue(pageOf([agencyRow('A1')], { totalCount: 30 }))
    await mountView()
    await tabButton('agencies').trigger('click')

    const two = panel()
      .findAll('.list-pagination button')
      .find((b) => b.text() === '2')
    await two.trigger('click')
    await flushPromises()

    expect(getFollowingAgencies).toHaveBeenLastCalledWith({ page: 2, size: 20 })
  })
})

describe('FollowingView 회사 줄 결과 유지 (BUG-1373)', () => {
  beforeEach(() => {
    vi.mocked(followCompany).mockReset()
    // 확인 창(v-dialog)이 jsdom에서 열리게
    vi.stubGlobal('visualViewport', {
      width: window.innerWidth,
      height: window.innerHeight,
      offsetLeft: 0,
      offsetTop: 0,
      scale: 1,
      addEventListener: () => {},
      removeEventListener: () => {},
    })
  })
  afterEach(() => {
    wrapper?.unmount()
    wrapper = undefined
    document.body.innerHTML = ''
    vi.unstubAllGlobals()
  })

  const rowButton = (companyId) =>
    panel()
      .findAll('button[aria-pressed]')
      .find((b) => b.attributes('aria-label').startsWith(`회사${companyId} `))
  async function unfollowWithConfirm(companyId) {
    await rowButton(companyId).trigger('click')
    await flushPromises()
    await new DOMWrapper(document.body)
      .find('[role="dialog"]')
      .findAll('.v-btn')
      .find((b) => b.text() === '팔로우 취소')
      .trigger('click')
    await flushPromises()
  }
  async function roundTrip(from, via) {
    await tabButton(via).trigger('click')
    await tabButton(from).trigger('click')
  }

  it('팔로잉 탭에서 취소하면 다른 탭에 갔다 와도 그 줄만 「팔로우」다', async () => {
    vi.mocked(unfollowCompany).mockResolvedValue({ following: false, followerCount: 0 })
    await mountView()

    await unfollowWithConfirm(1)
    expect(unfollowCompany).toHaveBeenCalledWith(1)
    await roundTrip('following', 'followers')

    expect(rowButton(1).attributes('aria-pressed')).toBe('false')
    expect(rowButton(1).text()).toBe('팔로우')
    expect(rowButton(2).attributes('aria-pressed')).toBe('true')
  })

  it('취소가 실패하면 탭을 왕복해도 「팔로잉」이다', async () => {
    vi.mocked(unfollowCompany).mockRejectedValue(
      new ApiError({ code: 'INTERNAL_ERROR', message: 'x', status: 500 }),
    )
    await mountView()

    await unfollowWithConfirm(1)
    await roundTrip('following', 'agencies')

    expect(rowButton(1).attributes('aria-pressed')).toBe('true')
    expect(rowButton(1).text()).toBe('팔로잉')
  })

  it('팔로워 탭에서 팔로우하면 다른 탭에 갔다 와도 「팔로잉」이다', async () => {
    vi.mocked(followCompany).mockResolvedValue({ following: true, followerCount: 1 })
    await mountView()
    await tabButton('followers').trigger('click')

    await rowButton(3).trigger('click')
    await flushPromises()
    expect(followCompany).toHaveBeenCalledWith(3)
    await roundTrip('followers', 'following')

    expect(rowButton(3).attributes('aria-pressed')).toBe('true')
    expect(rowButton(3).text()).toBe('팔로잉')
  })

  it('맞팔로우한 회사를 팔로잉 탭에서 취소하면 팔로워 탭의 같은 회사 줄도 「팔로우」다', async () => {
    vi.mocked(getMyFollowers).mockResolvedValue(pageOf([row(1), row(3, { following: false })]))
    vi.mocked(unfollowCompany).mockResolvedValue({ following: false, followerCount: 0 })
    await mountView()

    await unfollowWithConfirm(1)
    await tabButton('followers').trigger('click')

    expect(rowButton(1).attributes('aria-pressed')).toBe('false')
    expect(rowButton(3).attributes('aria-pressed')).toBe('false')
  })
})
