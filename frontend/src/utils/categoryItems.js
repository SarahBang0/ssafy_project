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
