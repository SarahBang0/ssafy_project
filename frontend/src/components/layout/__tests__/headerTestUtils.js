// 헤더 테스트들이 같이 쓰는 도우미 (FR-MYPAGE-01.5). 헤더는 로그인하면 글자 메뉴 3개와 서랍 항목 7개의 주소로 링크를 그리므로,
// 가짜 라우터에도 그 주소가 모두 있어야 한다. 화면은 속이 빈 페이지다. 로그인이 필요한 주소는 앱과 같이 requiresAuth를 단다.
export function headerRoutes(page = { render: () => null }) {
  const auth = { meta: { requiresAuth: true } }
  return [
    { path: '/', component: page },
    { path: '/bids', component: page },
    { path: '/login', component: page },
    { path: '/signup', component: page },
    { path: '/recommended', component: page, ...auth },
    { path: '/recommended/pre-specs', component: page, ...auth },
    { path: '/me', component: page, ...auth },
    { path: '/me/watches', component: page, ...auth },
    { path: '/me/account', component: page, ...auth },
    { path: '/plans', component: page, ...auth },
    { path: '/company', component: page, ...auth },
    { path: '/company/conditions', component: page, ...auth },
    // 강조 판정 경계 확인용 (앞부분만 같은 주소는 묶음이 아니다)
    { path: '/plans/:id', component: page, ...auth },
    { path: '/companyX', component: page },
    { path: '/members', component: page },
  ]
}

// 서랍 안을 위에서 아래로 훑어 소제목과 항목을 순서대로 돌려준다. 예: [{ kind: 'subheader', text: '맞춤 공고' }, { kind: 'item', text: '입찰 공고' }, ...]
export function drawerOutline(drawerWrapper) {
  return [...drawerWrapper.element.querySelectorAll('.v-list-subheader, .v-list-item')].map(
    (el) => ({
      kind: el.classList.contains('v-list-subheader') ? 'subheader' : 'item',
      text: el.textContent.trim(),
    }),
  )
}

// 소제목 하나 아래(다음 소제목 전까지)의 항목 글자들
export function itemsUnder(outline, subheader) {
  const start = outline.findIndex((o) => o.kind === 'subheader' && o.text === subheader)
  if (start < 0) return null
  const rest = outline.slice(start + 1)
  const end = rest.findIndex((o) => o.kind === 'subheader')
  return (end < 0 ? rest : rest.slice(0, end)).map((o) => o.text)
}
