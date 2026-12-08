<script setup>
// FR-FOLLOW-01 우리 회사 › 관심 기업 `/me/follows` (와이어프레임 E4). 탭 팔로잉/팔로워, 정렬 최근순·오래된순·가나다순.
// FR-FOLLOW-01.6: 두 탭은 서버 GET /me/following · /me/followers다 (api/companyCards.js, 서버 01.13~01.15).
// 정렬은 서버가 한다 (바꾸면 두 탭 모두 1쪽부터 다시 부른다). 팔로잉을 누르면 확인 뒤 취소하고, 줄은 남겨 다시 팔로우할 수 있게 한다.
import { computed, onMounted, reactive, ref, watch } from 'vue'

import { getMyFollowers, getMyFollowing } from '@/api/companyCards'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import CompanyRow from '@/components/follow/CompanyRow.vue'
import CompanySideNav from '@/components/follow/CompanySideNav.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSortSelect from '@/components/ui/UiSortSelect.vue'
import UiTabs from '@/components/ui/UiTabs.vue'

const PAGE_SIZE = 20
const SORT_OPTIONS = [
  { value: 'recent', label: '최근순' },
  { value: 'oldest', label: '오래된순' },
  { value: 'name', label: '가나다순' },
]

const tab = ref('following')
const sort = ref('recent')

// 탭 목록 하나 (쪽 · 결과 · 실패)
function makeList(fetch) {
  const list = reactive({ page: 1, body: null, failed: false, loading: false, seq: 0 })
  list.load = async (page = list.page) => {
    const seq = ++list.seq
    list.page = page
    list.loading = true
    list.failed = false
    try {
      const body = await fetch({ page, size: PAGE_SIZE, sort: sort.value })
      if (seq !== list.seq) return
      list.body = body
    } catch {
      if (seq !== list.seq) return
      list.failed = true
    } finally {
      if (seq === list.seq) list.loading = false
    }
  }
  return list
}
const lists = { following: makeList(getMyFollowing), followers: makeList(getMyFollowers) }

function loadAll() {
  lists.following.load(1)
  lists.followers.load(1)
}

onMounted(loadAll)
watch(sort, loadAll)

const tabs = computed(() => [
  { key: 'following', label: '팔로잉', count: lists.following.body?.totalCount },
  { key: 'followers', label: '팔로워', count: lists.followers.body?.totalCount },
])
const current = computed(() => lists[tab.value])
const emptyText = computed(() =>
  tab.value === 'following' ? '팔로우한 회사가 없습니다' : '팔로워가 없습니다',
)
const failText = computed(() =>
  tab.value === 'following'
    ? '팔로잉 목록을 불러오지 못했습니다'
    : '팔로워 목록을 불러오지 못했습니다',
)
</script>

<template>
  <PageBody>
    <template #side>
      <CompanySideNav />
    </template>

    <h1 class="text-h5 font-weight-bold mb-3">관심 기업</h1>
    <UiTabs v-model="tab" :tabs="tabs" label="관심 기업 구분">
      <template #end>
        <UiSortSelect v-model="sort" :options="SORT_OPTIONS" />
      </template>
    </UiTabs>

    <section role="tabpanel" :data-testid="`follows-${tab}`">
      <RetryNotice
        v-if="current.failed"
        :message="failText"
        :retrying="current.loading"
        @retry="current.load()"
      />
      <div v-else-if="!current.body" role="status">
        <span class="d-sr-only">목록을 불러오는 중입니다</span>
      </div>
      <UiEmpty v-else-if="current.body.items.length === 0" :message="emptyText" />
      <template v-else>
        <ul class="follow-list">
          <li v-for="company in current.body.items" :key="`${tab}-${company.companyId}`">
            <CompanyRow :company="company" show-latest-post confirm-unfollow />
          </li>
        </ul>
        <ListPagination
          :page="current.page"
          :size="current.body.size"
          :total-count="current.body.totalCount"
          @update:page="current.load($event)"
        />
      </template>
    </section>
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
