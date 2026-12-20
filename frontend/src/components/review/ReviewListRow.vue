<script setup>
// 전체 리뷰 목록의 한 줄 (FR-REVIEW-06.5 M9): 기관명 링크 · 별점 · 한 줄 · 회사명 · 날짜 · 참가 배지 · 세부 점수 펼치기.
// FR-MYPAGE-02.4: 기관 리뷰 탭(ReviewTabView)과 「내 활동」 리뷰 탭이 함께 쓰려고 ReviewTabView에서 그대로 떼어 냈다.
// item: 07 「전체 리뷰 목록」 items[] 한 줄. 펼침(세부 점수 3개)은 줄 안 상태다 — 목록이 다시 그려지면(쪽·조건 바뀜) 닫힌 채로 시작한다.
// 줄을 누르면 펼치고, 기관명 · 회사명 링크를 누른 것은 이동이라 펼치지 않는다 (단추는 자기 click에서 처리).
import { ref } from 'vue'

import CompanyLink from '@/components/follow/CompanyLink.vue'
import ReviewParticipationBadge from '@/components/review/ReviewParticipationBadge.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { formatExactTime } from '@/utils/dateText'
import { RATING_FIELDS, reviewScore } from '@/utils/reviewText'
import { ChevronDown, ChevronRight, ChevronUp } from '@lucide/vue'

const props = defineProps({
  item: { type: Object, required: true },
})

const open = ref(false)

function toggle() {
  open.value = !open.value
}
function onRowClick(event) {
  if (event.target.closest('a')) return
  toggle()
}
const detailId = () => `review-detail-${props.item.reviewId}`
const dateOf = () => formatExactTime(props.item.createdAt)?.slice(0, 10)
</script>

<template>
  <li>
    <div class="review-tab__row" @click="onRowClick">
      <div class="review-tab__agency">
        <router-link
          :to="`/agencies/${encodeURIComponent(item.agencyCode)}`"
          class="ui-link review-tab__agency-name"
        >
          <!-- 「›」가 혼자 다음 줄로 가지 않게 마지막 글자와 붙인다 (디자이너 검수 FR-USER-03.17) -->
          {{ (item.agencyName ?? '').slice(0, -1)
          }}<span class="text-no-wrap"
            >{{ (item.agencyName ?? '').slice(-1)
            }}<v-icon :icon="ChevronRight" size="16" aria-hidden="true"
          /></span>
        </router-link>
        <div><UiStars :value="reviewScore(item)" show-value /></div>
      </div>
      <div class="review-tab__text">
        <p>{{ item.summaryLine }}</p>
        <p class="review-tab__meta ui-sub mt-1">
          <CompanyLink :author="item.author" />
          · {{ dateOf() }}
        </p>
        <div v-if="item.participation" class="review-tab__badge">
          <ReviewParticipationBadge :participation="item.participation" />
        </div>
      </div>
      <!-- 키보드는 이 단추로 연다 (줄 click은 마우스 편의) -->
      <button
        type="button"
        class="review-tab__toggle"
        :aria-expanded="open ? 'true' : 'false'"
        :aria-controls="detailId()"
        :aria-label="open ? '세부 점수 접기' : '세부 점수 펼치기'"
        @click.stop="toggle"
      >
        <v-icon :icon="open ? ChevronUp : ChevronDown" size="24" aria-hidden="true" />
      </button>
    </div>
    <dl v-show="open" :id="detailId()" class="review-tab__detail">
      <div v-for="field in RATING_FIELDS" :key="field.key" class="review-tab__detail-item">
        <dt>{{ field.label }}</dt>
        <dd><UiStars :value="item[field.key]" show-value /></dd>
      </div>
    </dl>
  </li>
</template>

<style scoped>
.review-tab__agency-name {
  font-size: var(--fs-card-title);
  font-weight: 700;
}

.review-tab__meta {
  font-size: var(--fs-meta);
}

/* FR-REVIEW-04.9: 작성자 · 날짜 줄 바로 아래 한 줄 */
.review-tab__badge {
  display: flex;
  margin-top: 4px;
}

.review-tab__row {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr) auto;
  align-items: start;
  gap: 8px 24px;
  padding: 18px 8px;
  font-size: var(--fs-body);
  overflow-wrap: anywhere;
  cursor: pointer;
}

.review-tab__agency {
  word-break: keep-all;
  min-width: 0;
}

.review-tab__text {
  min-width: 0;
}

.review-tab__toggle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  margin: -8px 0;
  border-radius: var(--radius-sm);
  color: var(--sub);
}

.review-tab__toggle:hover,
.review-tab__toggle:focus-visible {
  background: var(--bg);
  color: var(--ink);
}

/* 펼친 칸: 세부 점수 3개만 (「전체 내용」은 서버가 목록에 content를 내리지 않아 없다, M9) */
.review-tab__detail {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 32px;
  margin: 0 8px 18px;
  padding: 12px 16px;
  border-radius: var(--radius-md);
  background: var(--bg);
  font-size: var(--fs-small);
}

.review-tab__detail-item {
  display: flex;
  align-items: center;
  gap: 8px;
}

.review-tab__detail-item dt {
  color: var(--sub);
}

.review-tab__detail-item dd {
  margin: 0;
}

/* 360: 줄은 한 열이고(기관 · 한 줄 요약이 위아래로 쌓이고 단추만 오른쪽 위), 펼친 칸도 한 열 */
@media (max-width: 599px) {
  .review-tab__row {
    grid-template-columns: minmax(0, 1fr) auto;
  }

  .review-tab__toggle {
    grid-column: 2;
    grid-row: 1;
  }

  .review-tab__text {
    grid-column: 1;
  }

  .review-tab__detail {
    flex-direction: column;
  }
}
</style>
