// FR-BID-03.8 주소 검사 (순수 함수).

/**
 * 웹 주소(http·https)인지 본다. 원문 버튼(정한 것 24번)과 첨부 「내려받기」(정한 것 25번)가 같이 쓴다.
 * 앞뒤 공백은 지우지 않으므로 앞에 공백이 있으면 웹 주소가 아니다.
 * @param {unknown} url 검사할 값
 * @returns {boolean} 문자열이 `http://` 또는 `https://`로 시작하면(대소문자 무시) true, null·문자열 아님·그 밖은 false
 */
export function isWebUrl(url) {
  return typeof url === 'string' && /^https?:\/\//i.test(url)
}
