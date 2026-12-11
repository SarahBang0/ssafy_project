// 분류 API의 groups를 v-select items로 바꾼다: 묶음 제목(subheader) 다음에 「이름 (건수)」 항목, 값은 이름 (FR-BID-02.21).
export function toCategoryItems(groups) {
  if (!Array.isArray(groups)) return []
  return groups.flatMap((group) => {
    if (!Array.isArray(group.categories) || group.categories.length === 0) return []
    return [
      { type: 'subheader', title: group.largeName ?? '기타' },
      ...group.categories.map(({ name, count }) => ({ title: `${name} (${count})`, value: name })),
    ]
  })
}

// 목록 항목의 「이름 (건수)」 제목에서 이름(항목 value)과 건수 글자 「(1149)」를 나눈다 (FR-BID-02.29 4번).
// 건수를 옅은 색으로 따로 칠하려는 것이라 items 모양(title · value)은 그대로 두고, 모양이 다르면 제목 전체를 이름으로 본다.
export function splitCategoryTitle(item) {
  const title = String(item?.title ?? '')
  const name = String(item?.value ?? '')
  if (name === '' || !title.startsWith(name)) return { name: title, count: '' }
  return { name, count: title.slice(name.length).trim() }
}
