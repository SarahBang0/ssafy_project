<script setup>
// FR-FOLLOW-01 회사 화면 `/companies/:companyId` (와이어프레임 D7, D-84 2번). 내 회사면 회사 프로필로 보낸다.
// FR-FOLLOW-01.5: 회사 카드 · 작성 글 · 작성 리뷰를 서버 API로 받는다 (api/companyCards.js, 서버 01.9~01.11).
// FR-REVIEW-06.6: 작성 글 · 작성 리뷰는 탭 없이 나란한 박스 두 개다. 목록 · 실패 · 쪽 넘김은 서로 따로다.
// 없는 회사 · ACTIVE 회원이 없는(탈퇴한) 회사는 404 COMPANY_NOT_FOUND라 「회사를 찾을 수 없습니다」다.
// Long을 넘는 번호는 서버가 400 INVALID_INPUT이라 다시 시도해도 같으므로 같은 안내다.
// 「팔로잉」을 누르면 확인 창 뒤에 취소한다 (FOLLOW.md 01.4-4).
import { computed, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getCompanyCard, getCompanyPosts, getCompanyReviews } from '@/api/companyCards'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import FollowButton from '@/components/follow/FollowButton.vue'
import FollowerDialog from '@/components/follow/FollowerDialog.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiAvatar from '@/components/ui/UiAvatar.vue'
import UiBack from '@/components/ui/UiBack.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiStars from '@/components/ui/UiStars.vue'
import UiStatGrid from '@/components/ui/UiStatGrid.vue'
import { useAuthStore } from '@/stores/auth'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { POST_CATEGORIES } from '@/utils/postCategories'
import { reviewScore } from '@/utils/reviewText'

const PAGE_SIZE = 20
const NONE = '없음'
const NOT_FOUND_CODES = ['COMPANY_NOT_FOUND', 'INVALID_INPUT']
// 이름은 회사 프로필(CompanyProfileSummary)과 같다
const SCALE_LABELS = { SMALL: '소기업', SME: '중소기업', MIDDLE: '중견기업', LARGE: '대기업' }

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

// phase: loading | ready | not-found | error
const phase = ref('loading')
const retrying = ref(false)
const company = ref(null)
const followerCount = ref(0)
const followersOpen = ref(false)
const now = new Date()
let latest = 0

// 박스 목록 하나 (쪽 · 결과 · 실패)
function makeList(fetch) {
  const list = reactive({ page: 1, body: null, failed: false, loading: false, seq: 0 })
  list.load = async (id, page = list.page) => {
    const seq = ++list.seq
    list.page = page
    list.loading = true
    list.failed = false
    try {
      const body = await fetch(id, { page, size: PAGE_SIZE })
      if (seq !== list.seq) return
      list.body = body
    } catch {
      if (seq !== list.seq) return
      list.failed = true
    } finally {
      if (seq === list.seq) list.loading = false
    }
  }
  list.reset = () => {
    list.seq += 1
    list.page = 1
    list.body = null
    list.failed = false
    list.loading = false
  }
  return list
}
const posts = makeList(getCompanyPosts)
const reviews = makeList(getCompanyReviews)

async function load(id) {
  const seq = ++latest
  phase.value = 'loading'
  company.value = null
  followersOpen.value = false
  posts.reset()
  reviews.reset()
  posts.load(id, 1)
  reviews.load(id, 1)
  try {
    const card = await getCompanyCard(id)
    if (seq !== latest) return
    company.value = card
    followerCount.value = card.followerCount
    phase.value = 'ready'
  } catch (error) {
    if (seq !== latest) return
    phase.value = NOT_FOUND_CODES.includes(error?.code) ? 'not-found' : 'error'
  }
}

async function retry() {
  retrying.value = true
  await load(Number(route.params.companyId))
  retrying.value = false
}

watch(
  () => [route.params.companyId, auth.member?.companyId],
  ([param]) => {
    if (route.name !== 'company-view') return
    const id = Number(param)
    if (auth.member?.companyId === id) {
      router.replace('/company')
      return
    }
    if (company.value?.companyId !== id || phase.value !== 'ready') load(id)
  },
  { immediate: true },
)

function onFollowChange(result) {
  // 서버가 준 팔로워 수가 있으면 그 값을 쓴다
  if (typeof result.followerCount === 'number') followerCount.value = result.followerCount
}

const text = (value) => (typeof value === 'string' && value.trim() !== '' ? value : NONE)

// joinedAt(+09:00) → 「2026.11」
const joinedMonth = (value) =>
  typeof value === 'string' ? value.slice(0, 7).replace('-', '.') : NONE

const productionText = (value) => {
  if (value === true) return '있음'
  if (value === false) return NONE
  return '모름'
}

const scaleLabel = computed(() => SCALE_LABELS[company.value?.scale] ?? null)
const subLine = computed(() =>
  [company.value.industry, company.value.regionName].filter((v) => v).join(' · '),
)

const stats = computed(() => [
  { label: '업종', value: text(company.value.industry), small: true },
  { label: '소재지', value: text(company.value.regionName), small: true },
  { label: '기업 규모', value: scaleLabel.value ?? NONE, small: true },
  { label: '보유 면허', value: company.value.licenses?.join(' · ') || NONE, small: true },
  { label: '직접생산확인', value: productionText(company.value.directProduction), small: true },
  { label: '가입', value: joinedMonth(company.value.joinedAt), small: true },
])

// 박스 제목 옆 건수 (받기 전 · 실패면 없음)
const countText = (list) =>
  list.body && !list.failed ? `${list.body.totalCount.toLocaleString('ko-KR')}건` : ''

const categoryLabel = (value) => POST_CATEGORIES.find((item) => item.value === value)?.label

function goPage(list, page) {
  list.load(company.value.companyId, page)
}
</script>

<template>
  <PageBody>
    <UiBack fallback="/posts" />

    <div v-if="phase === 'loading'" role="status">
      <span class="d-sr-only">회사 정보를 불러오는 중입니다</span>
    </div>

    <UiEmpty v-else-if="phase === 'not-found'" message="회사를 찾을 수 없습니다" />

    <RetryNotice
      v-else-if="phase === 'error'"
      message="회사 정보를 불러오지 못했습니다"
      :retrying="retrying"
      @retry="retry"
    />

    <template v-else>
      <header class="company-head mb-5">
        <UiAvatar :name="company.companyName" :size="64" />
        <div class="company-head__text">
          <h1 class="company-head__name">
            {{ company.companyName }}
            <UiChip v-if="scaleLabel" class="ml-2">{{ scaleLabel }}</UiChip>
          </h1>
          <p v-if="subLine" class="company-head__sub ui-sub">{{ subLine }}</p>
          <p class="company-head__sub">
            <button type="button" class="company-head__followers" @click="followersOpen = true">
              팔로워 {{ followerCount.toLocaleString('ko-KR') }}
            </button>
            <span class="ui-sub ml-4">
              팔로잉 {{ company.followingCount.toLocaleString('ko-KR') }}
            </span>
          </p>
        </div>
        <FollowButton
          class="company-head__follow"
          :company-id="company.companyId"
          :company-name="company.companyName"
          :following="company.following"
          confirm-unfollow
          @change="onFollowChange"
        />
      </header>

      <UiStatGrid :items="stats" :columns="3" />
      <p class="company-note ui-sub mt-2 mb-5">회사 프로필에서 공개한 항목만 보입니다</p>

      <div class="company-boxes">
        <section
          class="company-box ui-card"
          aria-labelledby="company-posts-title"
          data-testid="company-posts"
        >
          <h2 id="company-posts-title" class="company-box__title">
            [{{ company.companyName }}] 작성 글
            <span v-if="countText(posts)" class="company-box__count">{{ countText(posts) }}</span>
          </h2>
          <RetryNotice
            v-if="posts.failed"
            message="작성 글을 불러오지 못했습니다"
            :retrying="posts.loading"
            @retry="goPage(posts, posts.page)"
          />
          <div v-else-if="!posts.body" role="status">
            <span class="d-sr-only">작성 글을 불러오는 중입니다</span>
          </div>
          <UiEmpty v-else-if="posts.body.items.length === 0" message="작성한 글이 없습니다" />
          <template v-else>
            <!-- 디자인 시안 v2 D7 (FR-BOARD-02.7): 왼쪽 분류 칸. 정렬 고르기는 서버에 없어 두지 않는다 -->
            <ul class="ui-list mt-3">
              <li v-for="post in posts.body.items" :key="post.postId" class="company-row">
                <span class="company-row__category">
                  <UiChip v-if="categoryLabel(post.category)">{{
                    categoryLabel(post.category)
                  }}</UiChip>
                </span>
                <div class="company-row__text">
                  <router-link :to="`/posts/${post.postId}`" class="ui-link company-row__title">
                    {{ post.title }}
                  </router-link>
                  <span v-if="post.commentCount > 0" class="ui-sub ml-1">
                    [{{ post.commentCount }}]
                  </span>
                  <p class="company-row__meta ui-sub">
                    <time :datetime="post.createdAt" :title="formatExactTime(post.createdAt)">
                      {{ formatRelativeTime(post.createdAt, now) }}
                    </time>
                  </p>
                </div>
              </li>
            </ul>
            <ListPagination
              :page="posts.page"
              :size="posts.body.size"
              :total-count="posts.body.totalCount"
              @update:page="goPage(posts, $event)"
            />
          </template>
        </section>

        <section
          class="company-box ui-card"
          aria-labelledby="company-reviews-title"
          data-testid="company-reviews"
        >
          <h2 id="company-reviews-title" class="company-box__title">
            작성 리뷰
            <span v-if="countText(reviews)" class="company-box__count">{{
              countText(reviews)
            }}</span>
          </h2>
          <RetryNotice
            v-if="reviews.failed"
            message="작성 리뷰를 불러오지 못했습니다"
            :retrying="reviews.loading"
            @retry="goPage(reviews, reviews.page)"
          />
          <div v-else-if="!reviews.body" role="status">
            <span class="d-sr-only">작성 리뷰를 불러오는 중입니다</span>
          </div>
          <UiEmpty v-else-if="reviews.body.items.length === 0" message="작성한 리뷰가 없습니다" />
          <template v-else>
            <ul class="ui-list mt-3">
              <li
                v-for="review in reviews.body.items"
                :key="review.reviewId"
                class="company-review"
              >
                <router-link
                  :to="`/agencies/${encodeURIComponent(review.agencyCode)}`"
                  class="ui-link company-row__title company-review__agency"
                >
                  {{ review.agencyName }}
                </router-link>
                <div class="company-review__text">
                  <p class="company-row__body">{{ review.summaryLine }}</p>
                  <p class="company-row__meta ui-sub">
                    {{ formatExactTime(review.createdAt)?.slice(0, 10) }}
                  </p>
                </div>
                <UiStars class="company-review__stars" :value="reviewScore(review)" show-value />
              </li>
            </ul>
            <ListPagination
              :page="reviews.page"
              :size="reviews.body.size"
              :total-count="reviews.body.totalCount"
              @update:page="goPage(reviews, $event)"
            />
          </template>
        </section>
      </div>

      <FollowerDialog
        v-if="followersOpen"
        v-model="followersOpen"
        :company-id="company.companyId"
        :count="followerCount"
      />
    </template>
  </PageBody>
</template>

<style scoped>
.company-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 16px;
}

.company-head__text {
  min-width: 0;
}

.company-head__name {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
  overflow-wrap: anywhere;
}

.company-head__sub {
  margin-top: 2px;
  font-size: var(--fs-small);
}

.company-note {
  font-size: var(--fs-meta);
}

.company-boxes {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 24px;
}

/* 줄 모양은 화면이 아니라 박스 폭을 따른다 (아래 @container) */
.company-box {
  min-width: 0;
  padding: 20px;
  container-type: inline-size;
}

.company-box__title {
  font-size: var(--fs-section);
  font-weight: 700;
  color: var(--ink);
  overflow-wrap: anywhere;
}

.company-box__count {
  margin-left: 6px;
  color: var(--accent-deep);
  font-variant-numeric: tabular-nums;
}

.company-head__followers {
  font-weight: 700;
}

.company-head__follow {
  margin-left: auto;
}

.company-row {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 8px;
}

.company-row__category {
  flex: 0 0 92px;
}

.company-row__title {
  font-size: var(--fs-card-title);
  font-weight: 700;
  color: var(--ink);
}

.company-review {
  display: grid;
  grid-template-columns: minmax(0, 150px) minmax(0, 1fr) auto;
  grid-template-areas: 'agency text stars';
  align-items: center;
  gap: 6px 16px;
  padding: 18px 8px;
  overflow-wrap: anywhere;
}

.company-review__agency {
  grid-area: agency;
}

.company-review__text {
  grid-area: text;
}

.company-review__stars {
  grid-area: stars;
  justify-self: end;
}

.company-row__body {
  font-size: var(--fs-body);
}

.company-row__meta {
  margin-top: 2px;
  font-size: var(--fs-meta);
}

@media (max-width: 959.98px) {
  .company-boxes {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 599.98px) {
  .company-box {
    padding: 16px;
  }
}

/* 좁은 박스: 리뷰는 기관 이름 · 별점이 첫 줄, 내용이 둘째 줄 */
@container (max-width: 479.98px) {
  .company-review {
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas:
      'agency stars'
      'text text';
  }
}

/* 더 좁으면 글의 분류 칩을 윗줄로 */
@container (max-width: 419.98px) {
  .company-row {
    flex-wrap: wrap;
    gap: 6px;
  }

  .company-row__category {
    flex-basis: 100%;
  }
}

/* 360: 쪽 넘김 버튼 9개가 박스 안에 들어가게 사이를 더 좁힌다 */
@container (max-width: 359.98px) {
  .company-box :deep(.list-pagination) {
    gap: 2px;
  }
}

.company-row__text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
