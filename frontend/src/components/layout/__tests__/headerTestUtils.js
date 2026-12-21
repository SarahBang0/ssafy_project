// 헤더 테스트들이 같이 쓰는 도우미 (FR-MYPAGE-01.5 → 01.6). 헤더는 글자 메뉴 4개와 서랍 네 묶음 · 계정 메뉴(알림 · 내 정보)의 주소로 링크를 그리므로,
// 가짜 라우터에도 그 주소가 모두 있어야 한다. 화면은 속이 빈 페이지다. 로그인이 필요한 주소는 앱과 같이 requiresAuth를 단다.
export function headerRoutes(page = { render: () => null }) {
  const auth = { meta: { requiresAuth: true } }
  return [
    { path: '/', component: page },
    { path: '/bids', component: page },
    { path: '/bids/:bidNo', component: page },
    { path: '/login', component: page },
    { path: '/signup', component: page },
    { path: '/recommended', component: page, ...auth },
    { path: '/recommended/pre-specs', component: page, ...auth },
    { path: '/me', component: page, ...auth },
    { path: '/me/watches', component: page, ...auth },
    { path: '/me/account', component: page, ...auth },
    { path: '/me/notifications', component: page, ...auth },
    { path: '/me/notifications/settings', component: page, ...auth },
    { path: '/me/follows', component: page, ...auth },
    { path: '/plans', component: page, ...auth },
    { path: '/company', component: page, ...auth },
    { path: '/company/conditions', component: page, ...auth },
    // 관리자 계정 메뉴 「수집 이력」 (FR-ADMIN-01.4)
    { path: '/admin/collect-logs', component: page, ...auth },
    // 강조 판정 경계 확인용 (앞부분만 같은 주소는 묶음이 아니다)
    { path: '/plans/:id', component: page, ...auth },
    { path: '/companyX', component: page },
    { path: '/members', component: page },
    // 「커뮤니티」 이동·강조 확인용 (FR-BOARD-01.5). 실제 앱은 /posts 아래 자식이지만 헤더 테스트는 평평한 주소면 충분하다.
    { path: '/posts', component: page },
    { path: '/posts/new', component: page, ...auth },
    // 「내 활동」 (BUG-1735). 실제 라우터와 같이 /posts/:postId보다 앞에 둔다 (로그인 필요)
    { path: '/posts/mine', component: page, ...auth },
    { path: '/posts/:postId', component: page },
  ]
}

// 서랍 안을 위에서 아래로 훑어 소제목·항목·구분선을 순서대로 돌려준다. 구분선은 글자가 없다.
// 예: [{ kind: 'subheader', text: '맞춤 공고' }, { kind: 'item', text: '입찰 공고' }, ..., { kind: 'divider' }, ...]
export function drawerOutline(drawerWrapper) {
  return [
    ...drawerWrapper.element.querySelectorAll('.v-list-subheader, .v-list-item, .v-divider'),
  ].map((el) => {
    if (el.classList.contains('v-divider')) return { kind: 'divider' }
    return {
      kind: el.classList.contains('v-list-subheader') ? 'subheader' : 'item',
      text: el.textContent.trim(),
    }
  })
}

// 소제목 하나 아래(다음 소제목 또는 구분선 전까지)의 항목 글자들. 구분선 뒤 소제목 없는 항목(「커뮤니티」)은 묶음에 넣지 않는다.
export function itemsUnder(outline, subheader) {
  const start = outline.findIndex((o) => o.kind === 'subheader' && o.text === subheader)
  if (start < 0) return null
  const rest = outline.slice(start + 1)
  const end = rest.findIndex((o) => o.kind === 'subheader' || o.kind === 'divider')
  return (end < 0 ? rest : rest.slice(0, end)).map((o) => o.text)
}
