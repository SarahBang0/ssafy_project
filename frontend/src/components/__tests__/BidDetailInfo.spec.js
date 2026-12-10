// FR-BID-03.13 (디자인 시안 v2): 상세 화면 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-BID-03.20 (배포 검수 47): 공고번호 · 차수를 한 칸으로 합치고(7칸 → 6칸, 두 칸씩 3줄), 내려받기를 아이콘으로,
//   첨부 줄에 확장자 칩을 더해 표 · 첨부 검사의 기대값(칸 수 · 값 · 「내려받기」 글자 · 줄 글자)만 새 모양으로 고쳤다.
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { cwd } from 'node:process'
import { describe, expect, it } from 'vitest'
import { mount, RouterLinkStub } from '@vue/test-utils'

import BidDetailInfo from '@/components/BidDetailInfo.vue'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'

function mountInfo(overrides = {}) {
  return mount(BidDetailInfo, {
    props: { bid: { ...BID_DETAIL_MOCK, ...overrides } },
    global: { stubs: { RouterLink: RouterLinkStub } },
  })
}

const labels = (wrapper) => wrapper.findAll('.bid-detail-info__label').map((el) => el.text())
const values = (wrapper) => wrapper.findAll('.bid-detail-info__value').map((el) => el.text())
const names = (wrapper) => wrapper.findAll('.bid-detail-info__file-name').map((el) => el.text())
const headings = (wrapper) => wrapper.findAll('h2').map((el) => el.text())

const ATT_1 = { fileName: '입찰공고문.hwp', url: 'https://www.g2b.go.kr/a?x=1&y=2' }
const ATT_2 = { fileName: '제안요청서.pdf', url: 'https://www.g2b.go.kr/b' }

describe('BidDetailInfo 공고 정보 표', () => {
  it('제목 「공고 정보」(h2)와 6칸 이름이 정해진 순서이고, 두 칸씩 3줄이다', () => {
    const wrapper = mountInfo()

    expect(headings(wrapper)[0]).toBe('공고 정보')
    expect(wrapper.findAll('.bid-detail-info__row')).toHaveLength(3)
    expect(labels(wrapper)).toEqual([
      '공고번호 · 차수',
      '수요기관',
      '공고기관',
      '계약방법',
      '낙찰방법',
      '공고종류',
    ])
    wrapper.findAll('.bid-detail-info__label').forEach((el) => {
      expect(el.element.tagName).toBe('TH')
      expect(el.attributes('scope')).toBe('row')
    })
  })

  it('샘플 값이 순서대로 그려진다', () => {
    expect(values(mountInfo())).toEqual([
      'R26BK01736987 · 001차 (최신)',
      '국세청',
      '조달청',
      '일반경쟁',
      '협상에의한계약-협상에 의한 낙찰자 결정(SW사업)',
      '변경공고',
    ])
  })

  it('null이면 「-」이고 차수는 「null (최신)」이 아니다', () => {
    const wrapper = mountInfo({
      bidNoticeOrd: null,
      demandAgencyName: null,
      noticeAgencyName: null,
      contractMethod: null,
      awardMethodName: null,
      noticeKind: null,
    })

    expect(values(wrapper)).toEqual(['R26BK01736987', '-', '-', '-', '-', '-'])
  })

  it('빈 문자열도 「-」이다', () => {
    const wrapper = mountInfo({
      bidNoticeOrd: '',
      demandAgencyName: '',
      noticeAgencyName: '',
      contractMethod: '',
      awardMethodName: '',
      noticeKind: '',
    })

    expect(values(wrapper)).toEqual(['R26BK01736987', '-', '-', '-', '-', '-'])
  })
})

describe('BidDetailInfo 첨부 목록', () => {
  it('2개면 제목 「첨부 파일 2개」와 받은 순서대로 파일명 · 내려받기 아이콘 링크가 줄마다 있다', () => {
    const wrapper = mountInfo({ attachments: [ATT_1, ATT_2] })

    expect(headings(wrapper)[1]).toBe('첨부 파일 2개')
    const lines = wrapper.findAll('.bid-detail-info__file')
    expect(lines).toHaveLength(2)
    expect(names(wrapper)).toEqual(['입찰공고문.hwp', '제안요청서.pdf'])
    lines.forEach((line) => {
      const link = line.get('.bid-detail-info__download')
      expect(link.find('.v-icon').exists()).toBe(true)
      expect(link.attributes('aria-label')).toMatch(/ 내려받기 \(새 탭\)$/)
    })
  })

  it('「내려받기」는 그 URL의 새 탭 링크이고 download 속성이 없으며 aria-label이 있다', () => {
    const wrapper = mountInfo({ attachments: [ATT_1, ATT_2] })

    const links = wrapper.findAll('a.bid-detail-info__download')
    expect(links[0].attributes('href')).toBe(ATT_1.url)
    expect(links[0].attributes('target')).toBe('_blank')
    const rel = links[0].attributes('rel').split(/\s+/)
    expect(rel).toContain('noopener')
    expect(rel).toContain('noreferrer')
    expect(links[0].attributes('download')).toBeUndefined()
    expect(links[0].attributes('aria-label')).toBe('입찰공고문.hwp 내려받기 (새 탭)')
    expect(links[1].attributes('href')).toBe(ATT_2.url)
  })

  it('fileName이 null이면 목록 순번으로 「첨부 파일 2」', () => {
    const wrapper = mountInfo({ attachments: [ATT_1, { ...ATT_2, fileName: null }] })

    expect(names(wrapper)).toEqual(['입찰공고문.hwp', '첨부 파일 2'])
    expect(wrapper.findAll('a.bid-detail-info__download')[1].attributes('aria-label')).toBe(
      '첨부 파일 2 내려받기 (새 탭)',
    )
  })

  it.each([['javascript:alert(1)'], ['/relative'], [null]])(
    'URL이 %s이면 그 줄은 파일명만 있고 다른 줄의 링크는 그대로다',
    (url) => {
      const wrapper = mountInfo({ attachments: [ATT_1, { ...ATT_2, url }] })

      const lines = wrapper.findAll('.bid-detail-info__file')
      expect(lines[1].get('.bid-detail-info__file-name').text()).toBe('제안요청서.pdf')
      expect(lines[1].find('a').exists()).toBe(false)
      expect(lines[0].find('a').attributes('href')).toBe(ATT_1.url)
      expect(wrapper.findAll('a')).toHaveLength(1)
    },
  )

  it('0개면 제목 「첨부 파일」과 「첨부 파일이 없습니다」이고 링크가 없다', () => {
    const wrapper = mountInfo({ attachments: [] })

    expect(headings(wrapper)[1]).toBe('첨부 파일')
    expect(wrapper.text()).not.toContain('0개')
    expect(wrapper.text()).toContain('첨부 파일이 없습니다')
    expect(wrapper.findAll('a')).toHaveLength(0)
  })
})

// FR-BID-03.20 2번(배포 검수 47)
describe('BidDetailInfo 공고 정보 · 첨부 정리 (FR-BID-03.20)', () => {
  it('수요기관은 기관 코드가 있으면 기관 상세 링크이고, 없으면 글자만이다', () => {
    const linked = mountInfo({ demandAgencyCode: '7010001' })
    const link = linked.getComponent(RouterLinkStub)
    expect(link.props('to')).toBe('/agencies/7010001')
    expect(link.text()).toBe('국세청')

    expect(mountInfo({ demandAgencyCode: null }).findComponent(RouterLinkStub).exists()).toBe(false)
  })

  it('이름에 「공고서」가 든 첨부는 맨 위에 강조하고, 줄마다 확장자 칩 · 전체 이름 title이 있다', () => {
    const wrapper = mountInfo({
      attachments: [ATT_2, { fileName: '정정공고서_본문.hwpx', url: 'https://www.g2b.go.kr/c' }],
    })

    expect(names(wrapper)).toEqual(['정정공고서_본문.hwpx', '제안요청서.pdf'])
    const lines = wrapper.findAll('.bid-detail-info__file')
    expect(lines[0].classes()).toContain('bid-detail-info__file--notice')
    expect(lines[1].classes()).not.toContain('bid-detail-info__file--notice')
    expect(wrapper.findAll('.bid-detail-info__ext').map((el) => el.text())).toEqual(['HWPX', 'PDF'])
    expect(lines[0].get('.bid-detail-info__file-name').attributes('title')).toBe(
      '정정공고서_본문.hwpx',
    )
  })

  it('4개 이상이면 3개만 보이고 「나머지 n개 더 보기」로 모두 보이며, 다시 누르면 3개로 접힌다', async () => {
    const files = [1, 2, 3, 4, 5].map((n) => ({
      fileName: `파일${n}.pdf`,
      url: `https://www.g2b.go.kr/${n}`,
    }))
    const wrapper = mountInfo({ attachments: files })
    const more = wrapper.get('[data-testid="bid-files-more"]')

    expect(headings(wrapper)[1]).toBe('첨부 파일 5개')
    expect(names(wrapper)).toEqual(['파일1.pdf', '파일2.pdf', '파일3.pdf'])
    expect(more.text()).toBe('나머지 2개 더 보기')
    expect(more.attributes('aria-expanded')).toBe('false')

    await more.trigger('click')
    expect(names(wrapper)).toHaveLength(5)
    expect(more.text()).toBe('접기')
    expect(more.attributes('aria-expanded')).toBe('true')

    await more.trigger('click')
    expect(names(wrapper)).toHaveLength(3)
  })

  it('확장자가 없는 이름은 칩 없이 이름만이다', () => {
    const wrapper = mountInfo({
      attachments: [{ fileName: '제안요청서', url: 'https://www.g2b.go.kr/d' }],
    })
    expect(wrapper.find('.bid-detail-info__ext').exists()).toBe(false)
    expect(names(wrapper)).toEqual(['제안요청서'])
  })

  it('3개 이하면 「더 보기」가 없다', () => {
    const wrapper = mountInfo({ attachments: [ATT_1, ATT_2] })
    expect(wrapper.find('[data-testid="bid-files-more"]').exists()).toBe(false)
  })
})

// 12/10 예진 결정 10 (FR-BID-03.20): 600 미만은 첨부 이름을 두 줄까지 보이고 넘으면 말줄임.
// 테스트는 CSS를 그리지 않아 스타일 글자를 직접 읽는다 (deployReview.spec.js와 같은 방식)
describe('BidDetailInfo 첨부 이름 줄 수 (예진 결정 10)', () => {
  it('PC는 한 줄 말줄임, 600 미만은 두 줄까지 보이고 넘으면 말줄임', () => {
    const source = readFileSync(resolve(cwd(), 'src/components/BidDetailInfo.vue'), 'utf8')
    const [pc, narrow] = source.split('@media (max-width: 599.98px)')
    expect(pc).toMatch(/\.bid-detail-info__file-name \{[^}]*white-space: nowrap;/)
    expect(narrow).toMatch(
      /\.bid-detail-info__file-name \{[^}]*-webkit-line-clamp: 2;[^}]*white-space: normal;/,
    )
  })
})
