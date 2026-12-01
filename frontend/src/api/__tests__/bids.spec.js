import { afterEach, beforeEach, describe, it, expect } from 'vitest'
import { AxiosError } from 'axios'

import ApiError from '../ApiError'
import http from '../http'
import { getBidDetail, searchBids } from '../bids'
import { BID_DETAIL_MOCK } from '../mocks/bidDetail'

const originalAdapter = http.defaults.adapter

const BID_NO = 'R26BK01736987'

// 실제 네트워크 없이 adapter를 가짜로 바꿔 요청 config를 붙잡고 응답을 돌려준다 (http.spec.js 방식).
let captured
let callCount

function fakeResponse(status, data) {
  http.defaults.adapter = (config) => {
    captured = config
    callCount += 1
    const response = { data, status, statusText: '', headers: {}, config, request: {} }
    if (config.validateStatus(status)) return Promise.resolve(response)
    return Promise.reject(
      new AxiosError(
        `Request failed with status code ${status}`,
        'ERR_BAD_RESPONSE',
        config,
        {},
        response,
      ),
    )
  }
}

function fakeSuccess(data) {
  fakeResponse(200, { success: true, data, error: null })
}

function fakeNoResponse() {
  http.defaults.adapter = (config) => {
    captured = config
    callCount += 1
    return Promise.reject(new AxiosError('Network Error', 'ERR_NETWORK', config))
  }
}

async function catchError(promise) {
  try {
    await promise
  } catch (e) {
    return e
  }
  throw new Error('오류가 던져지지 않았다')
}

describe('api/bids getBidDetail', () => {
  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] 성공 응답이면 GET /bids/{bidNo}(baseURL /api)로 보내고 data를 그대로 돌려준다', async () => {
    fakeSuccess(BID_DETAIL_MOCK)

    const result = await getBidDetail(BID_NO)

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/bids/R26BK01736987')
    expect(result).toEqual(BID_DETAIL_MOCK)
  })

  it.each([
    [
      '앞뒤 공백·소문자는 정리하지 않고 공백만 인코딩한다',
      ' r26bk01773383 ',
      '/bids/%20r26bk01773383%20',
    ],
    ['슬래시는 %2F로 인코딩한다', 'A/B', '/bids/A%2FB'],
    ['공백뿐인 값은 그대로 인코딩해 보낸다', '  ', '/bids/%20%20'],
  ])('[2] %s (%j)', async (_label, bidNo, expectedUrl) => {
    fakeSuccess({})

    await getBidDetail(bidNo)

    expect(captured).toBeDefined()
    expect(captured.url).toBe(expectedUrl)
  })

  it('[3] null 값과 빈 attachments가 든 19개 키 data를 가공 없이 그대로 돌려준다', async () => {
    const data = {
      bidNoticeNo: 'R26BK01774551',
      bidNoticeOrd: '000',
      title: '직찰 공고 예시',
      status: 'ACTIVE',
      noticeKind: null,
      demandAgencyName: null,
      noticeAgencyName: '조달청',
      estimatedPrice: null,
      budgetAmount: 120000000,
      closeAt: null,
      openAt: '2026-11-04T14:30:00+09:00',
      contractMethod: '일반경쟁',
      awardMethodName: '적격심사',
      isNegotiation: false,
      detailUrl: null,
      attachments: [],
      collectedAt: null,
      watched: false,
      memo: null,
    }
    fakeSuccess(data)

    const result = await getBidDetail(BID_NO)

    expect(result).toEqual(data)
    expect(result.noticeKind).toBeNull()
    expect(result.attachments).toEqual([])
  })

  it.each([
    [404, 'BID_NOT_FOUND', '공고를 찾을 수 없습니다.'],
    [400, 'INVALID_INPUT', '잘못된 입력입니다.'],
    [500, 'INTERNAL_ERROR', '서버 오류가 발생했습니다.'],
  ])(
    '[4] 서버가 %i %s를 주면 같은 code·status의 ApiError로 reject한다',
    async (status, code, message) => {
      fakeResponse(status, { success: false, data: null, error: { code, message } })

      const error = await catchError(getBidDetail(BID_NO))

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe(code)
      expect(error.status).toBe(status)
    },
  )

  it('[5] 응답이 없으면(네트워크 실패) code NETWORK_ERROR인 ApiError로 reject한다', async () => {
    fakeNoResponse()

    const error = await catchError(getBidDetail(BID_NO))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('NETWORK_ERROR')
  })

  it.each([
    ['빈 문자열', ''],
    ['null', null],
    ['undefined', undefined],
  ])(
    '[6] 공고번호가 %s이면 요청 없이 INVALID_INPUT·400 ApiError로 reject한다',
    async (_label, bidNo) => {
      fakeSuccess(BID_DETAIL_MOCK)

      const error = await catchError(getBidDetail(bidNo))

      expect(callCount).toBe(0)
      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe('INVALID_INPUT')
      expect(error.status).toBe(400)
    },
  )

  it('[7] 같은 공고번호로 두 번 부르면 캐시 없이 요청이 두 번 나간다', async () => {
    fakeSuccess(BID_DETAIL_MOCK)

    await getBidDetail(BID_NO)
    await getBidDetail(BID_NO)

    expect(callCount).toBe(2)
  })
})

describe('api/bids searchBids', () => {
  // 07 「공고 검색」 BidSummary 모양의 카드. 두 번째는 마감이 지난 공고다 (화면이 거르지 않는지 본다).
  const ACTIVE_CARD = {
    bidNoticeNo: 'R26BK01736987',
    bidNoticeOrd: '001',
    title: '국세청 AI 시스템 구축 ISMP 수립',
    demandAgencyName: '국세청',
    estimatedPrice: 1401818182,
    budgetAmount: 1553562760,
    closeAt: '2026-12-11T10:00:00+09:00',
    noticeKind: '변경공고',
    isNegotiation: true,
    watched: false,
  }
  const CLOSED_CARD = {
    bidNoticeNo: 'R26BK01773383',
    bidNoticeOrd: '000',
    title: '마감 지난 시스템 유지보수',
    demandAgencyName: '조달청',
    estimatedPrice: null,
    budgetAmount: 120000000,
    closeAt: '2026-11-20T10:00:00+09:00',
    noticeKind: '등록공고',
    isNegotiation: false,
    watched: false,
  }

  // 붙잡은 요청의 주소에서 쿼리 이름·값 목록을 읽는다 (순서와 상관없이 비교하려고 정렬).
  function queryOf(config) {
    const uri = http.getUri(config)
    return [...new URL(uri, 'http://x').searchParams].sort(([a], [b]) => a.localeCompare(b))
  }
  function pathOf(config) {
    return new URL(http.getUri(config), 'http://x').pathname
  }

  beforeEach(() => {
    captured = undefined
    callCount = 0
  })
  afterEach(() => {
    http.defaults.adapter = originalAdapter
  })

  it('[1] 카드 2개(마감 지난 공고 포함) 응답을 거르지 않고 같은 값으로 돌려주고 GET /bids(baseURL /api)로 보낸다', async () => {
    const data = {
      items: [ACTIVE_CARD, CLOSED_CARD],
      page: 1,
      size: 20,
      totalCount: 2,
      collectedAt: '2026-12-03T10:00:00+09:00',
    }
    fakeSuccess(data)

    const result = await searchBids({})

    expect(captured).toBeDefined()
    expect(captured.method).toBe('get')
    expect(captured.baseURL).toBe('/api')
    expect(captured.url).toBe('/bids')
    expect(result).toStrictEqual(data)
  })

  it('[2] items가 비고 collectedAt이 null인 응답도 같은 값으로 돌려주고 예외가 없다', async () => {
    const data = { items: [], page: 1, size: 20, totalCount: 0, collectedAt: null }
    fakeSuccess(data)

    const result = await searchBids({})

    expect(result).toStrictEqual(data)
  })

  it('[3] { keyword, page } 조건이면 주소 쿼리는 keyword=시스템·page=2 두 개뿐이다', async () => {
    fakeSuccess({ items: [], page: 2, size: 20, totalCount: 0, collectedAt: null })

    await searchBids({ keyword: '시스템', page: 2 })

    expect(captured).toBeDefined()
    expect(queryOf(captured)).toEqual([
      ['keyword', '시스템'],
      ['page', '2'],
    ])
  })

  it('[4] 11칸 조건이 모두 같은 이름·글자 값의 주소 쿼리 11개로 실린다', async () => {
    fakeSuccess({ items: [], page: 3, size: 20, totalCount: 0, collectedAt: null })

    await searchBids({
      keyword: '시스템 구축',
      agency: '조달청',
      category: '정보통신',
      minPrice: 1000,
      maxPrice: 5000,
      closeFrom: '2026-12-03',
      closeTo: '2026-12-10',
      negotiation: true,
      includeClosed: true,
      sort: 'price',
      page: 3,
    })

    expect(captured).toBeDefined()
    expect(queryOf(captured)).toEqual(
      [
        ['keyword', '시스템 구축'],
        ['agency', '조달청'],
        ['category', '정보통신'],
        ['minPrice', '1000'],
        ['maxPrice', '5000'],
        ['closeFrom', '2026-12-03'],
        ['closeTo', '2026-12-10'],
        ['negotiation', 'true'],
        ['includeClosed', 'true'],
        ['sort', 'price'],
        ['page', '3'],
      ].sort(([a], [b]) => a.localeCompare(b)),
    )
  })

  it('[5] undefined·null 값은 주소에서 빠지고 page=1만 남는다', async () => {
    fakeSuccess({ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null })

    await searchBids({ keyword: undefined, agency: null, page: 1 })

    expect(captured).toBeDefined()
    expect(queryOf(captured)).toEqual([['page', '1']])
  })

  it.each([
    ['인자 없음', undefined],
    ['빈 객체 {}', {}],
  ])('[6] 조건이 %s이면 주소는 /api/bids이고 쿼리가 없다', async (_label, params) => {
    fakeSuccess({ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null })

    await (params === undefined ? searchBids() : searchBids(params))

    expect(captured).toBeDefined()
    expect(pathOf(captured)).toBe('/api/bids')
    expect(queryOf(captured)).toEqual([])
  })

  it.each([
    [400, 'INVALID_INPUT', '잘못된 입력입니다.'],
    [500, 'INTERNAL_ERROR', '서버 오류가 발생했습니다.'],
  ])(
    '[7] 서버가 %i %s를 주면 같은 code·status의 ApiError로 reject한다',
    async (status, code, message) => {
      fakeResponse(status, { success: false, data: null, error: { code, message } })

      const error = await catchError(searchBids({ keyword: '시스템' }))

      expect(error).toBeInstanceOf(ApiError)
      expect(error.code).toBe(code)
      expect(error.status).toBe(status)
    },
  )

  it('[8] 200인데 success:false면 같은 code의 ApiError로 reject한다', async () => {
    fakeResponse(200, {
      success: false,
      data: null,
      error: { code: 'INTERNAL_ERROR', message: '서버 오류가 발생했습니다.' },
    })

    const error = await catchError(searchBids({ keyword: '시스템' }))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('INTERNAL_ERROR')
  })

  it('[9] 응답이 없으면(네트워크 실패) code NETWORK_ERROR인 ApiError로 reject한다', async () => {
    fakeNoResponse()

    const error = await catchError(searchBids({ keyword: '시스템' }))

    expect(error).toBeInstanceOf(ApiError)
    expect(error.code).toBe('NETWORK_ERROR')
  })

  it('[10] 같은 조건으로 두 번 부르면 캐시 없이 요청이 두 번 나간다', async () => {
    fakeSuccess({ items: [], page: 1, size: 20, totalCount: 0, collectedAt: null })

    await searchBids({ keyword: '시스템' })
    await searchBids({ keyword: '시스템' })

    expect(callCount).toBe(2)
  })
})

describe('mocks/bidDetail BID_DETAIL_MOCK', () => {
  const EXPECTED_KEYS = [
    'bidNoticeNo',
    'bidNoticeOrd',
    'title',
    'status',
    'noticeKind',
    'demandAgencyName',
    'noticeAgencyName',
    'estimatedPrice',
    'budgetAmount',
    'closeAt',
    'openAt',
    'contractMethod',
    'awardMethodName',
    'isNegotiation',
    'detailUrl',
    'attachments',
    'collectedAt',
    'watched',
    'memo',
  ]

  it('[8] 키 집합이 07 「공고 상세」 19개 키와 정확히 같다', () => {
    expect(Object.keys(BID_DETAIL_MOCK).sort()).toEqual([...EXPECTED_KEYS].sort())
  })

  it('[8] attachments 외 값이 샘플(R26BK01736987 차수 001) 값이다', () => {
    const { attachments: _attachments, ...rest } = BID_DETAIL_MOCK

    expect(rest).toEqual({
      bidNoticeNo: 'R26BK01736987',
      bidNoticeOrd: '001',
      title: '국세청 AI 시스템 구축 ISMP 수립',
      status: 'ACTIVE',
      noticeKind: '변경공고',
      demandAgencyName: '국세청',
      noticeAgencyName: '조달청',
      estimatedPrice: 1401818182,
      budgetAmount: 1553562760,
      closeAt: '2026-11-11T10:00:00+09:00',
      openAt: '2026-11-11T11:00:00+09:00',
      contractMethod: '일반경쟁',
      awardMethodName: '협상에의한계약-협상에 의한 낙찰자 결정(SW사업)',
      isNegotiation: true,
      detailUrl:
        'https://www.g2b.go.kr/link/PNPE027_01/single/?bidPbancNo=R26BK01736987&bidPbancOrd=001',
      collectedAt: '2026-12-03T10:00:00+09:00',
      watched: false,
      memo: null,
    })
  })

  // #199 리뷰 반영: 샘플 001의 ntceSpecFileNm1~4·ntceSpecDocUrl1~4 그대로 (03.5가 돌려줄 값).
  it('[8] attachments는 샘플(R26BK01736987 차수 001)의 첨부 4개를 순서대로 가진다', () => {
    const url = (seq) =>
      'https://www.g2b.go.kr/pn/pnp/pnpe/UntyAtchFile/downloadFile.do' +
      `?bidPbancNo=R26BK01736987&bidPbancOrd=001&fileType=&fileSeq=${seq}&prcmBsneSeCd=03`

    expect(BID_DETAIL_MOCK.attachments).toEqual([
      {
        fileName: '네트워크 장비 구축·운영사업 추가특수조건(조달청지침)(제8258호)(20210615).hwpx',
        url: url(7),
      },
      {
        fileName: '(계약예규) 용역계약일반조건(재정경제부계약예규)(제149호)(20260430).hwpx',
        url: url(8),
      },
      { fileName: '일반용역계약특수조건(조달청지침)(제16호)(20260112).hwpx', url: url(9) },
      {
        fileName:
          '정정공고서_국가_일반_국내_정보화전략계획_1468_SW대기업참여제한예외_공동이행_하도급계획적정성_차등(3점)_발표.pdf',
        url: url(10),
      },
    ])
  })
})
