// FR-BID-03.13 (디자인 시안 v2): 상세 화면 문구를 하십시오체로 바꿔(…어요 → …습니다) 기대 글자를 고침. 확인하는 동작은 그대로다.
import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'

import BidDetailInfo from '@/components/BidDetailInfo.vue'
import { BID_DETAIL_MOCK } from '@/api/mocks/bidDetail'

function mountInfo(overrides = {}) {
  return mount(BidDetailInfo, { props: { bid: { ...BID_DETAIL_MOCK, ...overrides } } })
}

const labels = (wrapper) => wrapper.findAll('.bid-detail-info__label').map((el) => el.text())
const values = (wrapper) => wrapper.findAll('.bid-detail-info__value').map((el) => el.text())
const names = (wrapper) => wrapper.findAll('.bid-detail-info__file-name').map((el) => el.text())
const headings = (wrapper) => wrapper.findAll('h2').map((el) => el.text())

const ATT_1 = { fileName: '입찰공고문.hwp', url: 'https://www.g2b.go.kr/a?x=1&y=2' }
const ATT_2 = { fileName: '제안요청서.pdf', url: 'https://www.g2b.go.kr/b' }

describe('BidDetailInfo 공고 정보 표', () => {
  it('제목 「공고 정보」(h2)와 7개 행 이름이 정해진 순서다', () => {
    const wrapper = mountInfo()

    expect(headings(wrapper)[0]).toBe('공고 정보')
    expect(wrapper.findAll('.bid-detail-info__row')).toHaveLength(7)
    expect(labels(wrapper)).toEqual([
      '공고번호',
      '차수',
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
      'R26BK01736987',
      '001 (최신)',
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

    expect(values(wrapper)).toEqual(['R26BK01736987', '-', '-', '-', '-', '-', '-'])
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

    expect(values(wrapper)).toEqual(['R26BK01736987', '-', '-', '-', '-', '-', '-'])
  })
})

describe('BidDetailInfo 첨부 목록', () => {
  it('2개면 제목 「첨부 파일 2개」와 받은 순서대로 파일명·「내려받기」가 줄마다 있다', () => {
    const wrapper = mountInfo({ attachments: [ATT_1, ATT_2] })

    expect(headings(wrapper)[1]).toBe('첨부 파일 2개')
    const lines = wrapper.findAll('.bid-detail-info__file')
    expect(lines).toHaveLength(2)
    expect(names(wrapper)).toEqual(['입찰공고문.hwp', '제안요청서.pdf'])
    lines.forEach((line) => {
      expect(line.find('.bid-detail-info__download').text()).toBe('내려받기')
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
      expect(lines[1].text()).toBe('제안요청서.pdf')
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
