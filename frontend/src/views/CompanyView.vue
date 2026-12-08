<script setup>
// FR-FOLLOW-01 회사 화면 `/companies/:companyId` (와이어프레임 D7, D-84 2번). 내 회사면 회사 프로필로 보낸다.
// 팔로우·취소는 실제 API이고, 회사 정보·팔로워·작성 글·리뷰는 API가 없어 목 데이터다 (api/companyCards.js).
import { computed, ref, shallowRef, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getCompanyCard, getCompanyPosts, getCompanyReviews } from '@/api/companyCards'
import FollowButton from '@/components/follow/FollowButton.vue'
import FollowerDialog from '@/components/follow/FollowerDialog.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiAvatar from '@/components/ui/UiAvatar.vue'
import UiBack from '@/components/ui/UiBack.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiMockNote from '@/components/ui/UiMockNote.vue'
import UiNotReady from '@/components/ui/UiNotReady.vue'
import UiStars from '@/components/ui/UiStars.vue'
import UiStatGrid from '@/components/ui/UiStatGrid.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { useAuthStore } from '@/stores/auth'
import { formatExactTime, formatRelativeTime } from '@/utils/dateText'
import { USE_MOCK } from '@/utils/mockMode'
import { POST_CATEGORIES } from '@/utils/postCategories'
import { reviewScore } from '@/utils/reviewText'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const company = shallowRef(null)
const posts = shallowRef([])
const reviews = shallowRef([])
const followerCount = ref(0)
const tab = ref('posts')
const followersOpen = ref(false)
const now = new Date()
let latest = 0

async function load(id) {
  const seq = ++latest
  company.value = null
  followersOpen.value = false
  tab.value = 'posts'
  const name = window.history.state?.companyName
  const [card, postList, reviewList] = await Promise.all([
    getCompanyCard(id, { companyName: name }),
    getCompanyPosts(id),
    getCompanyReviews(id),
  ])
  if (seq !== latest) return
  company.value = card
  followerCount.value = card.followerCount
  posts.value = postList.items
  reviews.value = reviewList.items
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
    // 가짜 데이터를 끈 배포에서는 「준비 중입니다」만 보인다 (utils/mockMode.js)
    if (USE_MOCK && company.value?.companyId !== id) load(id)
  },
  { immediate: true },
)

function onFollowChange(result) {
  // 서버가 준 팔로워 수가 있으면 그 값을 쓴다
  if (typeof result.followerCount === 'number') followerCount.value = result.followerCount
}

const stats = computed(() => [
  { label: '업종', value: company.value.industry, small: true },
  { label: '소재지', value: company.value.regionName, small: true },
  { label: '기업 규모', value: company.value.sizeLabel, small: true },
  { label: '보유 면허', value: company.value.licenses.join(' · ') || '없음', small: true },
  { label: '직접생산확인', value: company.value.directProduction, small: true },
  { label: '가입', value: company.value.joinedMonth, small: true },
])

const tabs = computed(() => [
  { key: 'posts', label: `[${company.value.companyName}] 작성 글`, count: posts.value.length },
  { key: 'reviews', label: '작성 리뷰', count: reviews.value.length },
])

const categoryLabel = (value) => POST_CATEGORIES.find((item) => item.value === value)?.label
</script>

<template>
  <PageBody>
    <UiBack fallback="/posts" />

    <UiNotReady v-if="!USE_MOCK" />
    <div v-else-if="!company" role="status">
      <span class="d-sr-only">회사 정보를 불러오는 중입니다</span>
    </div>

    <template v-else>
      <div class="mb-2"><UiMockNote /></div>
      <header class="company-head mb-5">
        <UiAvatar :name="company.companyName" :size="64" />
        <div class="company-head__text">
          <h1 class="company-head__name">
            {{ company.companyName }}
            <UiChip class="ml-2">{{ company.sizeLabel }}</UiChip>
          </h1>
          <p class="text-body-2 ui-sub">{{ company.industry }} · {{ company.regionName }}</p>
          <p class="text-body-2">
            <button type="button" class="company-head__followers" @click="followersOpen = true">
              팔로워 {{ followerCount.toLocaleString('ko-KR') }}
            </button>
            <span class="ui-sub ml-4">팔로잉 {{ company.followingCount }}</span>
          </p>
        </div>
        <FollowButton
          class="company-head__follow"
          :company-id="company.companyId"
          :company-name="company.companyName"
          :following="company.following"
          @change="onFollowChange"
        />
      </header>

      <UiStatGrid :items="stats" :columns="3" />
      <p class="text-caption ui-sub mt-2 mb-5">회사 프로필에서 공개한 항목만 보입니다</p>

      <UiTabs v-model="tab" :tabs="tabs" label="회사 활동 구분" />

      <template v-if="tab === 'posts'">
        <UiEmpty v-if="posts.length === 0" message="작성한 글이 없습니다" />
        <ul v-else class="ui-list mt-3">
          <li v-for="post in posts" :key="post.postId" class="company-row">
            <UiChip>{{ categoryLabel(post.category) }}</UiChip>
            <div class="company-row__text">
              <!-- 목 글이라 글 보기 링크를 걸지 않는다 -->
              <p class="font-weight-bold">
                {{ post.title }}
                <span v-if="post.commentCount > 0" class="ui-sub">[{{ post.commentCount }}]</span>
              </p>
              <p class="text-caption ui-sub">
                {{ company.companyName }} ·
                <time :datetime="post.createdAt" :title="formatExactTime(post.createdAt)">
                  {{ formatRelativeTime(post.createdAt, now) }}
                </time>
              </p>
            </div>
          </li>
        </ul>
      </template>

      <template v-else>
        <UiEmpty v-if="reviews.length === 0" message="작성한 리뷰가 없습니다" />
        <ul v-else class="ui-list mt-3">
          <li v-for="review in reviews" :key="review.reviewId" class="company-row">
            <div class="company-row__text">
              <router-link
                :to="`/agencies/${encodeURIComponent(review.agencyCode)}`"
                class="ui-link font-weight-bold"
              >
                {{ review.agencyName }}
              </router-link>
              <UiStars class="ml-3" :value="reviewScore(review)" show-value />
              <p class="text-body-2">{{ review.summaryLine }}</p>
              <p class="text-caption ui-sub">
                {{ formatExactTime(review.createdAt)?.slice(0, 10) }}
              </p>
            </div>
          </li>
        </ul>
      </template>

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
  font-size: 1.5rem;
  overflow-wrap: anywhere;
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
  padding: 14px 8px;
}

.company-row__text {
  flex: 1;
  min-width: 0;
  overflow-wrap: anywhere;
}
</style>
