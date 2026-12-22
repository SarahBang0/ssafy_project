<script setup>
import { computed, ref, watch } from 'vue'

import { getAgency } from '@/api/agencies'
import { ChevronDown } from '@lucide/vue'

// FR-BID-03.16 공고 상세 제목 아래 기관 요약 카드 (디자이너 검수 2차, 시안 377:4873).
// 기관 상세 API(GET /api/agencies/{agencyCode})에서 정확히 있는 값만 보인다:
//   최근 1년 공고 = recentYearBidCount, 진행 중 = openBids.totalCount, 리뷰 = reviewSummary.reviewCount,
//   리뷰 평균 = reviewSummary.averages.overall, 대금 지급 = reviewSummary.averages.payment.
// FR-BID-03.18: 「최근 1년 공고」(서버 REVIEW-01.10)는 키가 없으면 그 칸을 숨기고, 「리뷰 평균」(서버 REVIEW-03.4)은
// 대금 지급처럼 소수 한 자리, null이면 「-」다. 칸 순서는 시안대로 최근 1년 공고 · 진행 중 · 리뷰 · 리뷰 평균 · 대금 지급.
//   두 값은 서버 REVIEW-01.10(#1199) · 03.4(#1200) 응답 그대로다 (12/10 로컬 서버로 확인).
// FR-REVIEW-04.10 (D-106): 리뷰 칸은 참가가 확인된 리뷰(reviewSummary.verifiedCount)가 0개이고 리뷰가 있으면
//   「n건 · 참가 확인 리뷰 없음」이다. verifiedCount 키가 없거나 0보다 크면 지금처럼 「n건」.
// 기관 코드가 없거나 부르는 중 · 실패(404 포함)면 카드를 그리지 않는다. 기관명은 기관 상세로 가는 링크다.
// FR-BID-01.66 12 · 13번: 카드를 그리지 않을 때 보일 것은 fallback 슬롯으로 받는다 (사전규격 상세의 기관 이름. 공고 상세는 넘기지 않는다).
// FR-BID-03.19 1번(배포 검수 42): 숫자 칸은 처음에 접혀 있고(기관명 줄만), 오른쪽 「펼치기」로 열고 「접기」로 닫는다.
// 12/10 예진 결정 5: 제목 줄 오른쪽 화살표 ⌄(접힘)가 펼치면 ⌃로 160ms 돌고, 제목 줄 어디를 눌러도 펼치고 접는다
// (기관명 링크는 그대로 기관 상세로 간다). 키보드는 「펼치기」 버튼의 Enter · Space, 상태는 그 버튼의 aria-expanded.
// FR-BID-03.22 3번(3차 검수 Z1): 기관명 바로 오른쪽에 작은 회색 「공고번호 R26…」을 둔다 (제목 아래 줄에서 옮겼다).
// 카드 대신 fallback을 그릴 때는 부모가 준 class가 붙을 곳이 없어, 카드에만 직접 붙인다
defineOptions({ inheritAttrs: false })
const props = defineProps({
  agencyCode: { type: String, default: null },
  bidNoticeNo: { type: String, default: null },
})

const agency = ref(null)
const open = ref(false)
let latest = 0

async function load(code) {
  const seq = ++latest
  agency.value = null
  if (!code) return
  try {
    const data = await getAgency(code)
    if (seq === latest) agency.value = data ?? null
  } catch {
    if (seq === latest) agency.value = null
  }
}

watch(() => props.agencyCode, load, { immediate: true })

// 제목 줄 빈 곳을 눌러도 펼친다. 링크 · 버튼은 제 동작만 한다 (버튼은 스스로 바꾼다)
function onHeadClick(event) {
  if (event.target.closest('a, button')) return
  open.value = !open.value
}

const stats = computed(() => {
  const data = agency.value
  if (!data) return []
  const summary = data.reviewSummary ?? {}
  return [
    { key: 'recent-year', label: '최근 1년 공고', value: count(data.recentYearBidCount) },
    { key: 'open', label: '진행 중', value: count(data.openBids?.totalCount) },
    { key: 'reviews', label: '리뷰', value: reviewValue(summary) },
    { key: 'overall', label: '리뷰 평균', value: average(summary.averages?.overall) },
    { key: 'payment', label: '대금 지급', value: average(summary.averages?.payment) },
  ].filter((stat) => stat.value !== null)
})

function average(value) {
  return Number.isFinite(value) ? value.toFixed(1) : '-'
}

function reviewValue(summary) {
  const text = count(summary.reviewCount)
  if (text !== null && summary.verifiedCount === 0 && summary.reviewCount > 0) {
    return `${text} · 참가 확인 리뷰 없음`
  }
  return text
}

function count(value) {
  return Number.isFinite(value) ? `${value}건` : null
}
</script>

<template>
  <section
    v-if="agency"
    v-bind="$attrs"
    class="bid-agency ui-card"
    aria-label="수요기관 요약"
    data-testid="bid-agency-card"
  >
    <div class="bid-agency__head" data-testid="bid-agency-head" @click="onHeadClick">
      <div class="bid-agency__title">
        <router-link :to="`/agencies/${encodeURIComponent(agencyCode)}`" class="bid-agency__name">{{
          agency.agencyName
        }}</router-link>
        <span v-if="bidNoticeNo" class="bid-agency__no" data-testid="bid-agency-no"
          >공고번호 {{ bidNoticeNo }}</span
        >
      </div>
      <button
        type="button"
        class="bid-agency__toggle"
        :aria-expanded="open ? 'true' : 'false'"
        aria-controls="bid-agency-stats"
        data-testid="bid-agency-toggle"
        @click="open = !open"
      >
        {{ open ? '접기' : '기관 정보 펼치기' }}
        <v-icon
          :icon="ChevronDown"
          size="20"
          class="bid-agency__arrow"
          :class="{ 'bid-agency__arrow--open': open }"
          aria-hidden="true"
          data-testid="bid-agency-arrow"
        />
      </button>
    </div>
    <dl v-show="open" id="bid-agency-stats" class="bid-agency__stats">
      <div
        v-for="stat in stats"
        :key="stat.key"
        class="bid-agency__stat"
        :data-testid="`bid-agency-${stat.key}`"
      >
        <dt class="bid-agency__label">{{ stat.label }}</dt>
        <dd class="bid-agency__value ui-num">{{ stat.value }}</dd>
      </div>
    </dl>
  </section>
  <slot v-else-if="$slots.fallback" name="fallback" />
</template>

<style scoped>
/* 시안 「기관 정보 펼침」: 흰 카드 · 그림자, 기관명(굵게) 옆에 작은 이름 + 굵은 값 칸을 나란히 */
.bid-agency {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px 44px;
  padding: 18px 24px;
}

/* 제목 줄: 기관명 · 오른쪽 끝 펼치기. 줄 전체를 눌러 펼친다 (예진 결정 5) */
.bid-agency__head {
  display: flex;
  flex-basis: 100%;
  align-items: center;
  gap: 16px;
  cursor: pointer;
}

/* 기관명 + 작은 회색 공고번호. 좁으면 공고번호가 아래 줄로 내려간다 */
.bid-agency__title {
  display: flex;
  flex: 1 1 auto;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 2px 12px;
  min-width: 0;
}

.bid-agency__no {
  color: var(--sub);
  font-size: var(--fs-meta);
  overflow-wrap: anywhere;
}

/* 펼치기 · 접기: 카드 오른쪽 끝, 펼치면 숫자 칸이 기관명 아래 줄 전체를 쓴다 */
.bid-agency__toggle {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  gap: 2px;
  margin-left: auto;
  color: var(--accent-deep);
  font-size: var(--fs-small);
  font-weight: 600;
}

/* FR-BID-03.21 4번: 밑줄 없이 마우스 올림은 글자 색만 한 단계 진하게. 초점 테두리는 전역 규칙 */
.bid-agency__toggle:hover {
  color: var(--accent-deeper);
}

/* 화살표 ⌄ → 펼치면 ⌃ (160ms 회전) */
.bid-agency__arrow {
  transition: transform 160ms ease;
}

.bid-agency__arrow--open {
  transform: rotate(180deg);
}

@media (prefers-reduced-motion: reduce) {
  .bid-agency__arrow {
    transition: none;
  }
}

.bid-agency__name {
  color: var(--ink);
  font-size: var(--fs-section);
  font-weight: 700;
  text-decoration: none;
  overflow-wrap: anywhere;
}

.bid-agency__name:hover,
.bid-agency__name:focus-visible {
  text-decoration: underline;
}

.bid-agency__stats {
  display: flex;
  flex-wrap: wrap;
  flex-basis: 100%;
  gap: 12px 44px;
  margin: 0;
}

.bid-agency__label {
  color: var(--sub);
  font-size: var(--fs-meta);
}

.bid-agency__value {
  color: var(--ink);
  font-size: var(--fs-row-title);
  font-weight: 700;
}

@media (max-width: 599.98px) {
  .bid-agency {
    gap: 12px;
    padding: 14px 16px;
  }

  /* FR-BID-01.66 5차-6: 첫 줄 기관명 · 펼치기, 그 아래 공고번호 한 줄 */
  .bid-agency__head {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    gap: 2px 16px;
  }

  .bid-agency__title {
    display: contents;
  }

  .bid-agency__name {
    justify-self: start;
  }

  .bid-agency__toggle {
    grid-row: 1;
    grid-column: 2;
  }

  .bid-agency__no {
    grid-row: 2;
    grid-column: 1 / -1;
  }

  .bid-agency__stats {
    gap: 12px 28px;
  }
}
</style>
