<script setup>
// 전체 리뷰 목록의 한 줄 (FR-REVIEW-06.5 M9): 기관명 링크 · 별점 · 한 줄 · 회사명 · 날짜 · 참가 배지 · 세부 점수 펼치기.
// FR-MYPAGE-02.4: 기관 리뷰 탭(ReviewTabView)과 「내 활동」 리뷰 탭이 함께 쓰려고 ReviewTabView에서 그대로 떼어 냈다.
// item: 07 「전체 리뷰 목록」 items[] 한 줄. 펼침(세부 점수 3개)은 줄 안 상태다 — 목록이 다시 그려지면(쪽·조건 바뀜) 닫힌 채로 시작한다.
// 줄을 누르면 펼치고, 기관명 · 회사명 링크와 단추를 누른 것은 그 동작에 맡긴다 (펼침 단추는 자기 click에서 처리).
// FR-REVIEW-06.6 2번: manageable(기관 리뷰 탭과 「내 활동」 리뷰 탭이 켠다, FR-MYPAGE-02.6)이고 내 리뷰면 「수정」·「삭제」를 두고 edit · delete를 올린다.
// error는 이 줄의 원문 불러오기 실패 문구, busy는 원문을 받는 중 (요청은 composables/useReviewManage.js, 창은 두 화면).
import { ref } from 'vue'

import CompanyLink from '@/components/follow/CompanyLink.vue'
import ReviewParticipationBadge from '@/components/review/ReviewParticipationBadge.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { formatExactTime } from '@/utils/dateText'
import { RATING_FIELDS, reviewScore } from '@/utils/reviewText'
import { ChevronDown, ChevronRight, ChevronUp } from '@lucide/vue'

const props = defineProps({
  item: { type: Object, required: true },
  manageable: { type: Boolean, default: false },
  busy: { type: Boolean, default: false },
  error: { type: String, default: '' },
})
const emit = defineEmits(['edit', 'delete'])

const showManage = () => props.manageable && props.item.mine === true

const open = ref(false)

function toggle() {
  open.value = !open.value
}
function onRowClick(event) {
  if (event.target.closest('a, button')) return
  toggle()
}
const detailId = () => `review-detail-${props.item.reviewId}`
const dateOf = () => formatExactTime(props.item.createdAt)?.slice(0, 10)
</script>

<template>
  <li>
    <div
      class="review-tab__row"
      :class="{ 'review-tab__row--manage': showManage() }"
      @click="onRowClick"
    >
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
        <p v-if="error" role="alert" class="text-caption ui-danger mt-1">{{ error }}</p>
      </div>
      <!-- 받는 중에도 disabled를 주지 않는다: 창을 닫은 뒤 이 단추로 초점이 돌아와야 한다.
           loading 단추는 마우스를 받지 않아 누르면 이 칸이 눌린다. 줄이 펼쳐지거나 단추의 초점이 빠지지 않게 여기서 막는다 -->
      <div v-if="showManage()" class="review-tab__actions" @click.stop @mousedown.self.prevent>
        <UiButton
          variant="text"
          small
          class="review-tab__edit"
          :loading="busy"
          :aria-label="`${item.agencyName ?? ''} 리뷰 수정`.trim()"
          @click="emit('edit', item)"
        >
          수정
        </UiButton>
        <UiButton
          variant="text"
          small
          class="review-tab__delete"
          :aria-label="`${item.agencyName ?? ''} 리뷰 삭제`.trim()"
          @click="emit('delete', item)"
        >
          삭제
        </UiButton>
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

.review-tab__row--manage {
  grid-template-columns: 200px minmax(0, 1fr) auto auto;
}

.review-tab__actions {
  display: flex;
  align-self: center;
  justify-self: start; /* 단추 옆 빈 곳은 줄처럼 눌러 펼친다 */
}

.review-tab__agency {
  word-break: keep-all;
  min-width: 0;
}

.review-tab__text {
  min-width: 0;
}

/* FR-REVIEW-06.6 1번: 접힌 줄의 세로 가운데. 펼친 칸은 줄 밖이라 펼쳐도 자리가 그대로다 */
.review-tab__toggle {
  display: inline-flex;
  align-self: center;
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

/* 600~767: 단추까지 한 줄에 두면 글 칸이 90px쯤으로 좁아진다. 단추를 글 아래로 내린다 */
@media (min-width: 600px) and (max-width: 767px) {
  .review-tab__row--manage {
    grid-template-columns: 200px minmax(0, 1fr) auto;
  }

  .review-tab__actions {
    grid-column: 2;
    grid-row: 2;
    margin-left: -13px;
  }

  .review-tab__row--manage .review-tab__agency,
  .review-tab__row--manage .review-tab__toggle {
    grid-row: 1 / span 2;
  }

  .review-tab__row--manage .review-tab__toggle {
    grid-column: 3;
  }
}

/* 360: 줄은 한 열이고(기관 · 한 줄 요약 · 수정 삭제가 위아래로 쌓이고 펼침 단추만 오른쪽 가운데), 펼친 칸도 한 열 */
@media (max-width: 599px) {
  .review-tab__row,
  .review-tab__row--manage {
    grid-template-columns: minmax(0, 1fr) auto;
  }

  .review-tab__toggle {
    grid-column: 2;
    grid-row: 1 / span 2;
  }

  .review-tab__row--manage .review-tab__toggle {
    grid-row: 1 / span 3;
  }

  .review-tab__text,
  .review-tab__actions {
    grid-column: 1;
  }

  /* 단추 안쪽 여백(약 13px)만큼 당겨 첫 글자를 글 왼쪽 끝에 맞춘다 (FR-REVIEW-06.6 2차 2번) */
  .review-tab__actions {
    margin-left: -13px;
  }

  .review-tab__detail {
    flex-direction: column;
  }
}
</style>
