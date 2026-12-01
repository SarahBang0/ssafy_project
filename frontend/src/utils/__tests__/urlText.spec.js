import { describe, expect, it } from 'vitest'

import { isWebUrl } from '@/utils/urlText'

describe('isWebUrl', () => {
  it.each(['http://a', 'https://a', 'HTTPS://A', 'Http://a'])(
    '%s는 웹 주소다 (대소문자 무시)',
    (url) => {
      expect(isWebUrl(url)).toBe(true)
    },
  )

  it.each([
    [null],
    [undefined],
    [''],
    ['javascript:alert(1)'],
    ['ftp://a'],
    [' https://a'],
    ['https:/a'],
    [123],
  ])('%j는 웹 주소가 아니다', (url) => {
    expect(isWebUrl(url)).toBe(false)
  })
})
