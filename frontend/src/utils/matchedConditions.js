// FR-MATCH-02.5 맞춤 카드의 「맞은 조건」 칩 목록 (MATCH.md 정한 것 10번).
// 맞은 키워드(서버 순서) 다음에 분류를 맨 뒤에 둔다. 응답 값이 어긋나면 없는 것으로 본다:
// 배열이 아니면 [], 글자가 아니거나 공백뿐인 항목은 빼고, 남는 글자는 앞뒤 공백까지 그대로 둔다.
// 같은 글자가 두 번 와도 합치지 않는다 (서버 값 그대로).
const isText = (value) => typeof value === 'string' && value.trim() !== ''

export function toMatchedConditions(matchedKeywords, matchedCategory) {
  const keywords = Array.isArray(matchedKeywords) ? matchedKeywords.filter(isText) : []
  const conditions = keywords.map((text) => ({ text, kind: 'keyword' }))
  if (isText(matchedCategory)) conditions.push({ text: matchedCategory, kind: 'category' })
  return conditions
}
