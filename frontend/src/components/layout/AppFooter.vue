<template>
  <!-- 디자인 시안 v2 푸터 377:4383 (FR-MYPAGE-01.9): 연한 회색 바탕 + 위 선, 서비스 이름과 데이터 출처 한 줄 -->
  <v-footer class="app-footer px-0">
    <div class="app-footer__inner">
      <span class="app-footer__name">입찰떡</span>
      <span class="app-footer__source">
        데이터 출처: 조달청 나라장터 공공데이터 API · 실시간이 아닌 수집 시각 기준
      </span>
    </div>
  </v-footer>
</template>

<style scoped>
.app-footer {
  flex: 0 0 auto;
  padding-block: 29px;
  background: var(--footer-bg);
  border-top: 1px solid var(--line);
}

/* 본문과 같은 폭 (최대 1176 가운데, 좁으면 좌우 --page-gutter) */
.app-footer__inner {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px 29px;
  width: 100%;
  padding-inline: var(--page-pad);
}

.app-footer__name {
  font-size: var(--fs-card-title);
  font-weight: 700;
  color: var(--ink);
}

.app-footer__source {
  font-size: var(--fs-meta);
  color: var(--mute);
}

/* 360: 떠 있는 AI 버튼(ChatWidget)이 출처 글을 가리지 않게, 맨 아래까지 내렸을 때 글이 버튼 위에 오도록 아래 여백을 둔다 (디자이너 검수 FR-USER-03.17) */
@media (max-width: 599.98px) {
  .app-footer {
    padding-bottom: calc(var(--chatbot-size) + var(--chatbot-edge) + 12px);
  }
}
</style>
