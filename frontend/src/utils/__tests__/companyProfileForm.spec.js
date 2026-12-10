// FR-USER-03.16 (디자인 시안 v2): 우리 회사 · 마이페이지 문구를 하십시오체로 바꿔(…어요 → …습니다, …세요 → …십시오) 기대 글자를 고침. 확인하는 동작은 그대로다.
// FR-USER-03.15(12/08): 회사 프로필 · 맞춤 조건 입력 화면 문구를 하십시오체로 바꿔(「~어요」→「~습니다」) 기대 글자만 고쳤다.
import { describe, expect, it } from 'vitest'

import {
  formatBusinessNo,
  joinRegion,
  readBusinessNo,
  readIndustry,
  splitRegion,
} from '../companyProfileForm.js'

// FR-USER-03.10 사업자번호·지역·업종 함수 (docs/tdd/FR-USER-03/FR-USER-03.10.md 케이스 1~10)
// 보이지 않는 글자는 이스케이프로 쓴다: U+3000 전각 공백, 탭(\t), U+00A0 NBSP, U+FF0D 전각 하이픈

const MSG = {
  businessNo: '사업자번호는 숫자 10자리로 입력해 주십시오',
  industryLong: '업종은 100자까지 입력할 수 있습니다',
}

const REGIONS = [
  { name: '서울특별시', districts: ['강남구', '중랑구'] },
  { name: '부산광역시', districts: ['북구', '해운대구'] },
  { name: '대구광역시', districts: ['북구', '수성구'] },
  { name: '경기도', districts: ['성남시', '수원시'] },
  { name: '세종특별자치시', districts: [] },
]

describe('formatBusinessNo (FR-USER-03.10)', () => {
  it.each([
    ['숫자 10자리는 3-2-5로 끊어 「123-45-67890」', '1234567890', '123-45-67890'],
    ['null은 빈 문자열', null, ''],
    ['10자리가 아니면(5자리) 그대로', '12345', '12345'],
    ['이미 하이픈이 있으면 그대로', '123-45-67890', '123-45-67890'],
  ])('[1] 보기용 모양: %s', (_label, input, expected) => {
    expect(formatBusinessNo(input)).toBe(expected)
  })
})

describe('readBusinessNo (FR-USER-03.10)', () => {
  it.each([
    ['하이픈 3-2-5 모양', '123-45-67890'],
    ['앞뒤 일반 공백', ' 1234567890 '],
    ['하이픈 위치가 달라도 숫자 10개면 통과', '12-345-67890'],
    ['앞 U+3000과 뒤 탭은 서버 공백이라 지워진다', '\u30001234567890\t'],
  ])('[2] 정상: %s는 숫자 10자리 「1234567890」으로 읽힌다', (_label, input) => {
    expect(readBusinessNo(input)).toEqual({ value: '1234567890', error: null })
  })

  it.each([
    ['빈 문자열', ''],
    ['공백만', '   '],
    ['하이픈만', '---'],
    ['null', null],
  ])('[3] 비움: %s는 값 없음·오류 없음', (_label, input) => {
    expect(readBusinessNo(input)).toEqual({ value: null, error: null })
  })

  it.each([
    ['9자리', '123456789'],
    ['11자리', '12345678901'],
    ['숫자 아닌 글자 섞임', '12345a7890'],
    ['전각 숫자 10자리', '\uFF11\uFF12\uFF13\uFF14\uFF15\uFF16\uFF17\uFF18\uFF19\uFF10'],
    ['안쪽 공백', '123 45 67890'],
    ['점 구분', '123.45.67890'],
    ['전각 하이픈(U+FF0D)', '123\uFF0D45\uFF0D67890'],
    ['뒤 NBSP(U+00A0)는 서버에서 글자라 안 지워진다', '1234567890\u00A0'],
  ])('[4] 오류: %s는 문구와 함께 값 없음', (_label, input) => {
    expect(readBusinessNo(input)).toEqual({ value: null, error: MSG.businessNo })
  })
})

describe('readIndustry (FR-USER-03.10)', () => {
  it.each([
    ['앞뒤 공백은 지우고 안쪽 공백은 유지', ' 소프트웨어 개발 ', '소프트웨어 개발'],
    ['빈 문자열은 null', '', null],
    ['U+3000과 탭만 있으면 null', '\u3000\t', null],
    ['null은 null', null, null],
    ['NBSP 하나는 서버에서 글자라 그대로', '\u00A0', '\u00A0'],
  ])('[5] 정리: %s', (_label, input, expected) => {
    expect(readIndustry(input)).toEqual({ value: expected, error: null })
  })

  // 이모지 100개는 String.length가 200이다 (한 글자가 UTF-16 두 칸). 글자 수는 코드 포인트로 센다.
  it.each([
    ['100자', '가'.repeat(100)],
    ['이모지 100개', '😀'.repeat(100)],
  ])('[6] 경계: %s는 그대로 받는다', (_label, input) => {
    expect(readIndustry(input)).toEqual({ value: input, error: null })
  })

  it.each([
    ['101자', '가'.repeat(101)],
    ['이모지 101개', '😀'.repeat(101)],
  ])('[6] 경계: %s는 문구와 함께 값 없음', (_label, input) => {
    expect(readIndustry(input)).toEqual({ value: null, error: MSG.industryLong })
  })
})

describe('splitRegion (FR-USER-03.10)', () => {
  it.each([
    [
      '시·도와 시·군·구',
      '경기도 수원시',
      { province: '경기도', district: '수원시', missing: false },
    ],
    ['시·도만', '경기도', { province: '경기도', district: null, missing: false }],
    [
      '구가 없는 시·도(세종)',
      '세종특별자치시',
      { province: '세종특별자치시', district: null, missing: false },
    ],
    ['null', null, { province: null, district: null, missing: false }],
  ])('[7] 정상: %s', (_label, region, expected) => {
    expect(splitRegion(region, REGIONS)).toEqual(expected)
  })

  it.each([
    [
      '부산광역시 북구는 부산 안에서 찾는다',
      '부산광역시 북구',
      { province: '부산광역시', district: '북구', missing: false },
    ],
    [
      '경기도 북구는 경기도에 없어 목록 밖이다',
      '경기도 북구',
      { province: null, district: null, missing: true },
    ],
  ])('[8] 경계: %s', (_label, region, expected) => {
    expect(splitRegion(region, REGIONS)).toEqual(expected)
  })

  it.each([
    ['없는 시·도', '광주광역시'],
    ['다른 시·도의 구', '경기도 강남구'],
    ['공백 두 칸', '경기도  수원시'],
    ['시·도 없이 구만', '수원시'],
  ])('[9] 예외: %s는 목록 밖이라 missing', (_label, region) => {
    expect(splitRegion(region, REGIONS)).toEqual({
      province: null,
      district: null,
      missing: true,
    })
  })
})

describe('joinRegion (FR-USER-03.10)', () => {
  it.each([
    ['시·도와 시·군·구는 공백 한 칸으로 잇는다', '경기도', '수원시', '경기도 수원시'],
    ['시·도만', '경기도', null, '경기도'],
    ['시·도 없이 구만이면 null', null, '수원시', null],
    ['둘 다 없으면 null', null, null, null],
  ])('[10] 합치기: %s', (_label, province, district, expected) => {
    expect(joinRegion(province, district)).toBe(expected)
  })
})
