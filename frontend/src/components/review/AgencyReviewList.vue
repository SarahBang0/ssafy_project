<script setup>
// FR-REVIEW-02 기관별 리뷰 목록 (기관 상세 「리뷰」 탭). 정렬 최신순·별점 높은순, 한 쪽 8개.
// FR-MYPAGE-01.34: 정렬 칸은 기관 상세의 탭 줄에 있고, 여기는 sort를 받아 바뀌면 1쪽부터 다시 부른다.
// 내 리뷰에만 「수정」·「삭제」. reloadKey가 바뀌면 지금 쪽을 다시 부른다. 지우면 changed를 올린다.
// FR-REVIEW-06.7: 「수정」·「삭제」는 펼친 칸의 오른쪽 끝에 두고, 펼친 칸은 기관 리뷰 탭처럼 세부 점수를 가로로 놓는다.
// 「참가 확인」은 접힌 줄에 그대로 두되, 목록이 좁으면(520 미만) 펼친 칸의 「수정」 앞으로 옮긴다 (같은 단추를 두 곳에 두고 폭으로 하나만 보인다).
// FR-REVIEW-01.11 8번: 「리뷰 n」 제목 줄은 없다. 줄(또는 줄 끝 단추)을 누르면
// 그 줄 아래에 세부 점수 3개를 펼친다. 목록을 다시 불러오면 모두 접힌다.
// FR-REVIEW-04.8 (D-106): 참가 확인이 안 된 내 리뷰에는 「참가 확인」 단추(회사 프로필에 사업자번호가 있을 때)나
// 「번호를 넣으라」는 안내(없을 때)를 둔다. 프로필은 그런 줄이 처음 보일 때 한 번만 부른다.
import { nextTick, ref, watch } from 'vue'

import { getProfile } from '@/api/companies'
import { deleteReview, getAgencyReviews } from '@/api/reviews'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import CompanyLink from '@/components/follow/CompanyLink.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import ParticipationDialog from '@/components/review/ParticipationDialog.vue'
import ReviewParticipationBadge from '@/components/review/ReviewParticipationBadge.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiInfoNote from '@/components/ui/UiInfoNote.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { formatExactTime } from '@/utils/dateText'
import { RATING_FIELDS, reviewScore } from '@/utils/reviewText'
import { ChevronDown, ChevronUp } from '@lucide/vue'

const props = defineProps({
  agencyCode: { type: String, required: true },
  reloadKey: { type: Number, default: 0 },
  sort: { type: String, default: 'latest' }, // 'latest' | 'rating'
})
const emit = defineEmits(['edit', 'changed'])

const page = ref(1)
const body = ref(null)
const failed = ref(false)
const expanded = ref({}) // reviewId → 펼침
// FR-REVIEW-06.7 6번: 「수정」을 누른 줄. 저장한 뒤 다시 받을 때 이 줄만 펼친 채로 둔다
// (접으면 펼친 칸 안의 「수정」이 사라져, 창을 닫으며 돌아온 초점을 잃는다). 쪽 · 정렬 · 기관이 바뀌면 잊는다.
let editingId = null
let latest = 0

async function load() {
  const seq = ++latest
  failed.value = false
  try {
    const result = await getAgencyReviews(props.agencyCode, {
      sort: props.sort,
      page: page.value,
      size: LIST_PAGE_SIZE, // 한 쪽 8개 (FR-BID-02.25)
    })
    if (seq !== latest) return
    // 마지막 쪽의 하나뿐인 리뷰를 지우면 빈 쪽이 되므로 앞 쪽으로 간다
    if (result.items.length === 0 && result.totalCount > 0 && page.value > 1) {
      page.value = Math.ceil(result.totalCount / result.size)
      load()
      return
    }
    body.value = result
    const keep = result.items.some((review) => review.reviewId === editingId)
    expanded.value = keep ? { [editingId]: true } : {}
    editingId = null
  } catch {
    if (seq !== latest) return
    body.value = null
    failed.value = true
  }
}

watch(
  [() => props.agencyCode, () => props.reloadKey, () => props.sort],
  ([code, , sort], [codeBefore, , before] = []) => {
    if (sort !== before) page.value = 1
    if (sort !== before || code !== codeBefore) editingId = null
    load()
  },
  { immediate: true },
)

function changePage(value) {
  page.value = value
  editingId = null
  load()
}

function askEdit(review) {
  editingId = review.reviewId
  emit('edit', review)
}

const dateOf = (review) => formatExactTime(review.createdAt)?.slice(0, 10)

const isOpen = (review) => expanded.value[review.reviewId] === true
const toggleOpen = (review) => {
  expanded.value = { ...expanded.value, [review.reviewId]: !isOpen(review) }
}
// 줄 어디를 눌러도 펼치되, 링크 · 단추(수정 · 삭제 · 펼침 단추)를 누른 것은 그 동작에 맡긴다
function onRowClick(review, event) {
  const hit = event.target instanceof Element ? event.target.closest('a, button') : null
  if (hit && event.currentTarget.contains(hit)) return
  toggleOpen(review)
}

// FR-REVIEW-04.8: 회사 사업자번호 유무. idle(아직 안 부름) · loading · has · none · failed
const profileState = ref('idle')
const needsParticipation = (review) => review.mine === true && !review.participation

watch(body, async (value) => {
  if (profileState.value !== 'idle' || !value?.items.some(needsParticipation)) return
  profileState.value = 'loading'
  try {
    const no = (await getProfile())?.businessNo
    profileState.value = typeof no === 'string' && no.trim() !== '' ? 'has' : 'none'
  } catch {
    profileState.value = 'failed' // 번호가 없으면 서버 409로 안내된다
  }
})
const showParticipate = (review) =>
  needsParticipation(review) && ['has', 'failed'].includes(profileState.value)
const showNoBusinessNo = (review) => needsParticipation(review) && profileState.value === 'none'

const participationMounted = ref(false)
const participationOpen = ref(false)

async function askParticipation() {
  editingId = null // 수정 창을 취소한 뒤의 다른 동작으로 다시 받을 때는 펼쳐 두지 않는다
  participationMounted.value = true
  await nextTick()
  participationOpen.value = true
}

const target = ref(null)
const confirmMounted = ref(false)
const confirmOpen = ref(false)
const deleting = ref(false)
const deleteError = ref('')

async function askDelete(review) {
  editingId = null
  target.value = review
  deleteError.value = ''
  confirmMounted.value = true
  await nextTick()
  confirmOpen.value = true
}

async function confirmDelete() {
  if (deleting.value) return
  deleting.value = true
  deleteError.value = ''
  try {
    await deleteReview(target.value.reviewId)
  } catch (error) {
    // 이미 지워진 리뷰는 지운 것과 같다
    if (error?.code !== 'REVIEW_NOT_FOUND') {
      deleting.value = false
      deleteError.value = '리뷰를 지우지 못했습니다'
      return
    }
  }
  deleting.value = false
  confirmOpen.value = false
  emit('changed')
}
</script>

<template>
  <div class="agency-reviews">
    <RetryNotice v-if="failed" message="리뷰를 불러오지 못했습니다" @retry="load" />
    <div v-else-if="!body" role="status">
      <span class="d-sr-only">리뷰를 불러오는 중입니다</span>
      <v-skeleton-loader aria-hidden="true" boilerplate type="paragraph" color="transparent" />
    </div>
    <UiEmpty v-else-if="body.totalCount === 0" message="아직 리뷰가 없습니다" />
    <template v-else>
      <ul class="ui-list agency-reviews__list">
        <li
          v-for="review in body.items"
          :key="review.reviewId"
          class="agency-reviews__row"
          :class="{ 'agency-reviews__row--manage': showParticipate(review) }"
          @click="onRowClick(review, $event)"
        >
          <div class="agency-reviews__score">
            <UiStars :value="reviewScore(review)" show-value />
          </div>
          <div class="agency-reviews__text">
            <p class="agency-reviews__content">{{ review.content }}</p>
            <p class="text-caption ui-sub mt-1">
              <CompanyLink :author="review.author" />
              · {{ dateOf(review) }}
              <template v-if="review.updatedAt !== review.createdAt"> · 수정됨</template>
            </p>
            <div v-if="review.participation" class="agency-reviews__badge">
              <ReviewParticipationBadge :participation="review.participation" />
            </div>
            <UiInfoNote
              v-if="showNoBusinessNo(review)"
              class="agency-reviews__no-business-no mt-1"
              @click.stop
            >
              회사 프로필에 사업자번호를 넣으면 참가를 확인할 수 있습니다
            </UiInfoNote>
          </div>
          <div v-if="showParticipate(review)" class="agency-reviews__actions">
            <UiButton
              variant="text"
              small
              class="agency-reviews__participate"
              @click="askParticipation"
            >
              참가 확인
            </UiButton>
          </div>
          <button
            type="button"
            class="agency-reviews__toggle"
            :aria-expanded="isOpen(review)"
            :aria-controls="`agency-review-detail-${review.reviewId}`"
            :aria-label="isOpen(review) ? '세부 점수 접기' : '세부 점수 펼치기'"
            @click.stop="toggleOpen(review)"
          >
            <v-icon :icon="isOpen(review) ? ChevronUp : ChevronDown" size="20" aria-hidden="true" />
          </button>
          <div
            v-show="isOpen(review)"
            :id="`agency-review-detail-${review.reviewId}`"
            class="agency-reviews__detail"
          >
            <dl class="agency-reviews__scores">
              <div v-for="field in RATING_FIELDS" :key="field.key">
                <dt>{{ field.label }}</dt>
                <dd><UiStars :value="review[field.key]" show-value /></dd>
              </div>
            </dl>
            <!-- 단추 옆 빈 곳을 눌러도 줄이 접히지 않게 막는다 -->
            <div v-if="review.mine" class="agency-reviews__manage" @click.stop>
              <UiButton
                v-if="showParticipate(review)"
                variant="text"
                small
                class="agency-reviews__participate-narrow"
                @click="askParticipation"
              >
                참가 확인
              </UiButton>
              <UiButton variant="text" small class="agency-reviews__edit" @click="askEdit(review)">
                수정
              </UiButton>
              <UiButton
                variant="text"
                small
                class="agency-reviews__delete"
                @click="askDelete(review)"
              >
                삭제
              </UiButton>
            </div>
          </div>
        </li>
      </ul>
      <ListPagination
        :page="page"
        :size="body.size"
        :total-count="body.totalCount"
        @update:page="changePage"
      />
    </template>

    <ParticipationDialog
      v-if="participationMounted"
      v-model="participationOpen"
      :agency-code="agencyCode"
      @verified="emit('changed')"
    />
    <ConfirmDialog
      v-if="confirmMounted"
      v-model="confirmOpen"
      title="리뷰 삭제"
      message="리뷰를 지우시겠습니까? 지우면 되돌릴 수 없습니다."
      confirm-text="삭제"
      :busy="deleting"
      :error="deleteError"
      @confirm="confirmDelete"
    />
  </div>
</template>

<style scoped>
/* A8: 「리뷰 n」 제목과 함께 목록 위 검정 선(.ui-list 윗선)도 없앤다 */
.agency-reviews__list {
  border-top: 0;
  container-type: inline-size;
}

.agency-reviews__row {
  display: grid;
  grid-template-columns: 180px minmax(0, 1fr) auto;
  align-items: start;
  gap: 8px 24px;
  padding: 16px 6px;
  cursor: pointer;
}

.agency-reviews__row--manage {
  grid-template-columns: 180px minmax(0, 1fr) auto auto;
}

.agency-reviews__actions {
  display: flex;
  align-self: center;
}

/* 줄 끝 펼침 단추: 누르는 칸은 --ctl-h-sm 네모.
   FR-REVIEW-06.6 2차 1번: 접힌 줄의 세로 가운데. 펼친 칸은 다음 격자 줄이라 펼쳐도 자리가 그대로다 */
.agency-reviews__toggle {
  display: inline-flex;
  align-self: center;
  align-items: center;
  justify-content: center;
  width: var(--ctl-h-sm);
  height: var(--ctl-h-sm);
  margin: -8px 0;
  border-radius: var(--radius-sm);
  color: var(--sub);
}

.agency-reviews__toggle:hover {
  background: var(--bg);
}

/* 펼친 칸: 그 줄 안 맨 아래 --bg 상자.
   FR-REVIEW-06.7: 기관 리뷰 탭과 같은 모양 — 왼쪽 세부 점수(가로), 오른쪽 끝 「수정」·「삭제」 */
.agency-reviews__detail {
  grid-column: 1 / -1;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 4px 16px;
  margin: 0;
  padding: 12px 16px;
  border-radius: var(--radius-md);
  background: var(--bg);
  font-size: var(--fs-small);
}

.agency-reviews__scores {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 32px;
  margin: 0;
}

.agency-reviews__scores div {
  display: flex;
  align-items: center;
  gap: 8px;
}

/* 단추 높이만큼 칸이 커지지 않게 위아래로 당긴다. 자리가 모자라면 단추만 다음 줄 오른쪽으로 */
.agency-reviews__manage {
  display: flex;
  margin: -8px -8px -8px auto;
}

/* 넓을 때 「참가 확인」은 접힌 줄에 있다. 펼친 칸의 것은 좁을 때만 */
.agency-reviews__participate-narrow {
  display: none;
}

.agency-reviews__detail dt {
  color: var(--sub);
}

.agency-reviews__detail dd {
  margin: 0;
}

.agency-reviews__score {
  font-size: var(--fs-small);
}

.agency-reviews__text {
  min-width: 0;
  font-size: var(--fs-small);
}

/* FR-REVIEW-04.9: 작성자 · 날짜 줄 바로 아래 한 줄 */
.agency-reviews__badge {
  display: flex;
  margin-top: 4px;
}

.agency-reviews__content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}

/* 목록이 좁으면 「참가 확인」을 글 아래로 내린다. 단추 안쪽 여백(약 13px)만큼 당겨 첫 글자를 글 왼쪽 끝에 맞춘다 (2차 2번) */
@container (max-width: 719.98px) {
  .agency-reviews__row--manage {
    grid-template-columns: 180px minmax(0, 1fr) auto;
  }

  .agency-reviews__actions {
    grid-column: 2;
    grid-row: 2;
    margin-left: -13px;
  }

  .agency-reviews__row--manage .agency-reviews__toggle {
    grid-column: 3;
    grid-row: 1 / span 2;
  }
}

/* 360: 별점 · 글이 위아래로 쌓이고 펼침 단추만 오른쪽 가운데.
   FR-REVIEW-06.7 5번: 「참가 확인」은 접힌 줄에서 빠져 펼친 칸의 「수정」 앞으로 가고,
   세부 점수는 한 줄에 하나씩, 그 아래 선을 긋고 단추를 오른쪽 끝에 */
@container (max-width: 519.98px) {
  .agency-reviews__row,
  .agency-reviews__row--manage {
    grid-template-columns: minmax(0, 1fr) auto;
  }

  .agency-reviews__score,
  .agency-reviews__text {
    grid-column: 1;
    grid-row: auto;
  }

  .agency-reviews__actions {
    display: none;
  }

  .agency-reviews__participate-narrow {
    display: inline-grid; /* v-btn의 원래 값 */
  }

  .agency-reviews__toggle,
  .agency-reviews__row--manage .agency-reviews__toggle {
    grid-column: 2;
    grid-row: 1 / span 2;
  }

  .agency-reviews__detail {
    flex-direction: column;
    align-items: stretch;
    gap: 8px;
  }

  .agency-reviews__scores {
    flex-direction: column;
  }

  .agency-reviews__scores div {
    justify-content: space-between;
  }

  .agency-reviews__manage {
    justify-content: flex-end;
    margin: 0 -8px -8px;
    border-top: 1px solid var(--line);
  }
}
</style>
