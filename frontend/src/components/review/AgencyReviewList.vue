<script setup>
// FR-REVIEW-02 기관별 리뷰 목록 (기관 상세 「리뷰」 탭). 정렬 최신순·별점 높은순, 20개씩.
// 내 리뷰에만 「수정」·「삭제」. reloadKey가 바뀌면 지금 쪽을 다시 부른다. 지우면 changed를 올린다.
import { computed, nextTick, ref, watch } from 'vue'

import { deleteReview, getAgencyReviews } from '@/api/reviews'
import { LIST_PAGE_SIZE } from '@/utils/listPageSize'
import ConfirmDialog from '@/components/ConfirmDialog.vue'
import CompanyLink from '@/components/follow/CompanyLink.vue'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import UiSortSelect from '@/components/ui/UiSortSelect.vue'
import UiStars from '@/components/ui/UiStars.vue'
import { formatExactTime } from '@/utils/dateText'
import { RATING_FIELDS, reviewScore } from '@/utils/reviewText'

const props = defineProps({
  agencyCode: { type: String, required: true },
  reloadKey: { type: Number, default: 0 },
})
const emit = defineEmits(['edit', 'changed'])

const SORT_OPTIONS = [
  { value: 'latest', label: '최신순' },
  { value: 'rating', label: '별점 높은순' },
]

const sort = ref('latest')
const page = ref(1)
const body = ref(null)
const failed = ref(false)
let latest = 0

async function load() {
  const seq = ++latest
  failed.value = false
  try {
    const result = await getAgencyReviews(props.agencyCode, {
      sort: sort.value,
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
  } catch {
    if (seq !== latest) return
    body.value = null
    failed.value = true
  }
}

watch(() => [props.agencyCode, props.reloadKey], load, { immediate: true })

function changeSort(value) {
  sort.value = value
  page.value = 1
  load()
}

function changePage(value) {
  page.value = value
  load()
}

const dateOf = (review) => formatExactTime(review.createdAt)?.slice(0, 10)
const ratingLine = (review) =>
  RATING_FIELDS.map((field) => `${field.short} ${review[field.key]}`).join(' · ')

const target = ref(null)
const confirmMounted = ref(false)
const confirmOpen = ref(false)
const deleting = ref(false)
const deleteError = ref('')

async function askDelete(review) {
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

const total = computed(() => body.value?.totalCount ?? null)
</script>

<template>
  <div class="agency-reviews">
    <UiSectionHead title="리뷰" :count="total" class="mt-4">
      <UiSortSelect :model-value="sort" :options="SORT_OPTIONS" @update:model-value="changeSort" />
    </UiSectionHead>

    <RetryNotice v-if="failed" message="리뷰를 불러오지 못했습니다" @retry="load" />
    <div v-else-if="!body" role="status">
      <span class="d-sr-only">리뷰를 불러오는 중입니다</span>
      <v-skeleton-loader aria-hidden="true" boilerplate type="paragraph" color="transparent" />
    </div>
    <UiEmpty v-else-if="body.totalCount === 0" message="아직 리뷰가 없습니다" />
    <template v-else>
      <ul class="ui-list">
        <li v-for="review in body.items" :key="review.reviewId" class="agency-reviews__row">
          <div class="agency-reviews__score">
            <UiStars :value="reviewScore(review)" show-value />
            <p class="text-caption ui-sub">{{ ratingLine(review) }}</p>
          </div>
          <div class="agency-reviews__text">
            <p class="agency-reviews__content">{{ review.content }}</p>
            <p class="text-caption ui-sub mt-1">
              <CompanyLink :author="review.author" />
              · {{ dateOf(review) }}
              <template v-if="review.updatedAt !== review.createdAt"> · 수정됨</template>
            </p>
          </div>
          <div v-if="review.mine" class="d-flex flex-shrink-0">
            <UiButton
              variant="text"
              small
              class="agency-reviews__edit"
              @click="emit('edit', review)"
            >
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
        </li>
      </ul>
      <ListPagination
        :page="page"
        :size="body.size"
        :total-count="body.totalCount"
        @update:page="changePage"
      />
    </template>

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
.agency-reviews__row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 24px;
  padding: 16px 6px;
}

.agency-reviews__score {
  flex: 0 0 180px;
  font-size: var(--fs-small);
}

.agency-reviews__text {
  flex: 1 1 220px;
  min-width: 0;
  font-size: var(--fs-small);
}

.agency-reviews__content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
}
</style>
