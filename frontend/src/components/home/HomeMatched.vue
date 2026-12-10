<script setup>
import { computed } from 'vue'

import UiDday from '@/components/ui/UiDday.vue'
import { formatPrice } from '@/utils/moneyText'

// FR-BID-01.18 로그인 메인 2구역 「우리 회사 맞춤 공고」 (디자이너 검수 2차, 시안 377:10884).
// 맞춤 API 상위 5건(점수 높은 순)을 줄로 보인다. 점수는 100점이 아니라 「n개 일치」(D-74).
// 요약 칸은 정확히 셀 수 있는 것만: 오늘 새 공고(홈 응답 today.totalCount) · 우리 회사 맞춤(맞춤 totalCount) ·
// 찜 진행 중(보드 카드 수, 포기한 카드는 서버가 뺌). 값이 없으면 그 칸은 없다.
// 시안의 관심 키워드 탭 · 오른쪽 요약 상자는 셀 API가 없어 넣지 않는다.
// FR-BID-01.24: 「이번 주 마감」은 맞춤 응답 closingThisWeekCount(FR-BID-01.23)로 「우리 회사 맞춤」 다음 칸에 둔다.
// 맞춤 공고 · 보드는 HomeMain이 한 번 불러 넘긴다.
const props = defineProps({
  // 'loading' | 'ready' | 'error'
  status: { type: String, required: true },
  items: { type: Array, default: () => [] },
  totalCount: { type: Number, default: null },
  // 맞춤 공고 중 이번 주(KST 일요일 끝까지) 마감 수. null이면 그 칸이 없다
  closingThisWeekCount: { type: Number, default: null },
  board: { type: Array, default: null },
  todayCount: { type: Number, default: null },
  companyName: { type: String, default: null },
  now: { type: Date, default: () => new Date() },
})

// FR-BID-01.19 (시안 377:10797): 상위 4개. 요청은 01.18 그대로 size=5 (카드 묶음이 같은 응답을 쓴다)
const ROWS = 4

const rows = computed(() => props.items.slice(0, ROWS))

const stats = computed(() =>
  [
    { key: 'today', label: '오늘 새 공고', value: props.todayCount },
    { key: 'matched', label: '우리 회사 맞춤', value: props.totalCount },
    { key: 'closing-week', label: '이번 주 마감', value: props.closingThisWeekCount },
    { key: 'watching', label: '찜 진행 중', value: props.board ? props.board.length : null },
  ].filter((stat) => Number.isFinite(stat.value)),
)

const price = (bid) => formatPrice(bid.estimatedPrice, bid.budgetAmount)
</script>

<template>
  <section
    class="home-matched home-snap"
    aria-labelledby="home-matched-title"
    data-testid="home-matched"
  >
    <div>
      <div class="home-matched__head">
        <div>
          <p v-if="companyName" class="home-matched__eyebrow">FOR {{ companyName }}</p>
          <h2 id="home-matched-title" class="home-matched__title">우리 회사 맞춤 공고</h2>
        </div>
        <router-link to="/company/conditions" class="home-matched__link"
          >맞춤 조건 바꾸기 →</router-link
        >
      </div>

      <dl v-if="stats.length" class="home-matched__stats">
        <div
          v-for="stat in stats"
          :key="stat.key"
          class="home-matched__stat"
          :data-testid="`home-stat-${stat.key}`"
        >
          <dt class="home-matched__stat-label">{{ stat.label }}</dt>
          <dd class="home-matched__stat-value ui-num">{{ stat.value }}건</dd>
        </div>
      </dl>

      <p v-if="status === 'loading'" class="home-matched__note">맞춤 공고를 불러오는 중입니다</p>
      <p v-else-if="status === 'error'" class="home-matched__note">
        맞춤 공고를 불러오지 못했습니다.
        <router-link to="/recommended" class="home-matched__link"
          >맞춤 공고 화면에서 보기 →</router-link
        >
      </p>
      <p v-else-if="!rows.length" class="home-matched__note">
        아직 맞춤 공고가 없습니다.
        <router-link to="/company/conditions" class="home-matched__link"
          >맞춤 조건 정하기 →</router-link
        >
      </p>
      <ol v-else class="home-matched__list">
        <li v-for="bid in rows" :key="bid.bidNoticeNo" class="home-matched__row">
          <p class="home-matched__score">
            <template v-if="bid.score >= 1"
              ><strong class="ui-num">{{ bid.score }}</strong
              >개 일치</template
            >
          </p>
          <UiDday :close-at="bid.closeAt" :now="now" />
          <router-link :to="`/bids/${bid.bidNoticeNo}`" class="home-matched__name">{{
            bid.title
          }}</router-link>
          <p class="home-matched__price ui-num">{{ price(bid) }}</p>
        </li>
      </ol>
    </div>
  </section>
</template>

<style scoped>
.home-matched {
  padding: 96px var(--page-pad);
  /* 바탕은 비워 둔다: 뒤에 사이트 배경 그래픽(SiteBackdrop, FR-MYPAGE-01.18)이 보인다 */
  background: transparent;
}

.home-matched__head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
}

.home-matched__eyebrow {
  margin-bottom: 8px;
  color: var(--accent-strong);
  font-size: var(--fs-small);
  font-weight: 700;
  letter-spacing: 0.04em;
  overflow-wrap: anywhere;
}

.home-matched__title {
  color: var(--ink);
  font-size: var(--fs-display);
  font-weight: 700;
  line-height: 1.3;
}

.home-matched__link {
  /* 작은 청록 글자 링크는 흰 바탕 대비 4.5 이상인 --accent-deep (5.85, FR-MYPAGE-01.19) */
  color: var(--accent-deep);
  font-size: var(--fs-small);
  font-weight: 700;
  text-decoration: none;
}

.home-matched__link:hover,
.home-matched__link:focus-visible {
  text-decoration: underline;
}

/* 시안 「숫자 4개」: 흰 칸을 한 줄로 이어 붙인다 */
.home-matched__stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(160px, 1fr));
  margin: 40px 0 48px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
}

.home-matched__stat {
  padding: 24px 28px;
}

.home-matched__stat + .home-matched__stat {
  border-left: 1px solid var(--line);
}

.home-matched__stat-label {
  color: var(--sub);
  font-size: var(--fs-small);
}

.home-matched__stat-value {
  margin-top: 6px;
  color: var(--ink);
  font-size: var(--fs-band-title);
  font-weight: 700;
}

.home-matched__note {
  padding: 32px 0;
  color: var(--sub);
  font-size: var(--fs-body);
}

/* 시안 「맞춤 공고 줄」: 위 굵은 선, 흰 바탕 줄 */
.home-matched__list {
  margin: 0;
  padding: 0;
  border-top: 2px solid var(--ink);
  background: var(--white);
  box-shadow: var(--shadow-card);
  list-style: none;
}

.home-matched__row {
  display: grid;
  /* D-day 칸은 폭을 고정해 제목 시작선을 줄마다 맞춘다 */
  grid-template-columns: var(--row-left) 64px minmax(0, 1fr) auto;
  gap: 20px;
  align-items: center;
  min-height: 77px;
  padding: 16px 20px 16px 8px;
  border-bottom: 1px solid var(--line);
}

.home-matched__row > :nth-child(2) {
  justify-self: start;
}

.home-matched__score {
  color: var(--accent-strong);
  font-size: var(--fs-meta);
  font-weight: 700;
  text-align: center;
  white-space: nowrap;
}

.home-matched__score strong {
  color: var(--ink);
  font-size: var(--fs-price);
}

.home-matched__name {
  color: var(--ink);
  font-size: var(--fs-row-title);
  font-weight: 700;
  text-decoration: none;
  overflow-wrap: anywhere;
}

.home-matched__name:hover,
.home-matched__name:focus-visible {
  text-decoration: underline;
}

.home-matched__price {
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 700;
  white-space: nowrap;
}

/* 360: 숫자 칸은 2열, 줄은 이름 아래에 금액 */
@media (max-width: 599.98px) {
  .home-matched {
    padding: 56px var(--page-pad);
  }

  .home-matched__stats {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    margin: 24px 0 32px;
  }

  .home-matched__stat {
    padding: 16px;
  }

  .home-matched__stat + .home-matched__stat {
    border-left: 0;
  }

  .home-matched__stat:nth-child(even) {
    border-left: 1px solid var(--line);
  }

  .home-matched__stat:nth-child(n + 3) {
    border-top: 1px solid var(--line);
  }

  .home-matched__row {
    grid-template-columns: var(--row-left) minmax(0, 1fr);
    gap: 6px 12px;
    padding: 14px 12px 14px 4px;
  }

  .home-matched__row > :nth-child(2) {
    grid-column: 2;
    grid-row: 1;
    justify-self: start;
  }

  .home-matched__score {
    grid-row: 1 / span 3;
  }

  .home-matched__name,
  .home-matched__price {
    grid-column: 2;
  }
}
</style>
