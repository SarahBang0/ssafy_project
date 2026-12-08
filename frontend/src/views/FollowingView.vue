<script setup>
// FR-FOLLOW-01 우리 회사 › 관심 기업 `/me/follows` (와이어프레임 E4). 탭 팔로잉/팔로워, 정렬 최근순·오래된순·가나다순.
// 목록 API가 없어 목 데이터다 (api/companyCards.js). 팔로잉을 누르면 확인 뒤 취소하고, 줄은 남겨 다시 팔로우할 수 있게 한다.
import { computed, onMounted, ref, shallowRef } from 'vue'

import { getMyFollowers, getMyFollowing } from '@/api/companyCards'
import CompanyRow from '@/components/follow/CompanyRow.vue'
import CompanySideNav from '@/components/follow/CompanySideNav.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiMockNote from '@/components/ui/UiMockNote.vue'
import UiNotReady from '@/components/ui/UiNotReady.vue'
import UiSortSelect from '@/components/ui/UiSortSelect.vue'
import UiTabs from '@/components/ui/UiTabs.vue'
import { USE_MOCK } from '@/utils/mockMode'

const SORT_OPTIONS = [
  { value: 'recent', label: '최근순' },
  { value: 'oldest', label: '오래된순' },
  { value: 'name', label: '가나다순' },
]
const COMPARE = {
  recent: (a, b) => b.followedAt.localeCompare(a.followedAt),
  oldest: (a, b) => a.followedAt.localeCompare(b.followedAt),
  name: (a, b) => a.companyName.localeCompare(b.companyName, 'ko'),
}

const tab = ref('following')
const sort = ref('recent')
const following = shallowRef(null)
const followers = shallowRef(null)

onMounted(async () => {
  if (!USE_MOCK) return // 가짜 데이터를 끈 배포에서는 「준비 중입니다」 (utils/mockMode.js)
  const [mine, theirs] = await Promise.all([getMyFollowing(), getMyFollowers()])
  following.value = mine.items
  followers.value = theirs.items
})

const tabs = computed(() => [
  { key: 'following', label: '팔로잉', count: following.value?.length },
  { key: 'followers', label: '팔로워', count: followers.value?.length },
])
const items = computed(() => {
  const list = tab.value === 'following' ? following.value : followers.value
  return list ? [...list].sort(COMPARE[sort.value]) : null
})
</script>

<template>
  <PageBody>
    <template #side>
      <CompanySideNav />
    </template>

    <h1 class="text-h5 font-weight-bold mb-3">관심 기업</h1>
    <UiNotReady v-if="!USE_MOCK" />
    <template v-else>
      <UiMockNote />
      <UiTabs v-model="tab" :tabs="tabs" label="관심 기업 구분">
        <template #end>
          <UiSortSelect v-model="sort" :options="SORT_OPTIONS" />
        </template>
      </UiTabs>

      <template v-if="items">
        <UiEmpty
          v-if="items.length === 0"
          :message="tab === 'following' ? '팔로우한 회사가 없습니다' : '팔로워가 없습니다'"
        />
        <ul v-else class="follow-list">
          <li v-for="company in items" :key="`${tab}-${company.companyId}`">
            <CompanyRow :company="company" show-latest-post confirm-unfollow mock />
          </li>
        </ul>
      </template>
    </template>
  </PageBody>
</template>

<style scoped>
.follow-list {
  list-style: none;
  padding: 8px 0 0;
}

.follow-list li {
  border-bottom: 1px solid var(--line);
}
</style>
