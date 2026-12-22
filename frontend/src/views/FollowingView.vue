<script setup>
// FR-FOLLOW-01 우리 회사 › 관심 기업 `/me/follows` (와이어프레임 E4). 탭 팔로잉/팔로워, 정렬 최신순·오래된순·가나다순.
// FR-FOLLOW-01.6: 두 탭은 서버 GET /me/following · /me/followers다 (api/companyCards.js, 서버 01.13~01.15).
// 왼쪽 메뉴와 본문 여백은 묶음 틀(SectionShell, meta.section 'company')이 준다 (회사 프로필 · 맞춤 조건과 같음).
// FR-FOLLOW-03.10: 셋째 탭 「관심 기관」은 GET /me/following-agencies다 (팔로우 최신순 고정이라 정렬 상자 없음, 정렬을 바꿔도 다시 안 부른다).
// 정렬은 서버가 한다 (바꾸면 팔로잉·팔로워 탭을 1쪽부터 다시 부른다). 팔로잉을 누르면 확인 뒤 취소하고, 줄은 남겨 다시 팔로우할 수 있게 한다.
// BUG-1373: 회사 줄도 관심 기관 탭처럼 성공한 결과를 목록 값에 적는다 (탭을 오가도 마지막 결과, 실패하면 그대로).
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getFollowingAgencies } from '@/api/agencies'
import { getMyFollowers, getMyFollowing } from '@/api/companyCards'
import ListPagination from '@/components/ListPagination.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import AgencyRow from '@/components/follow/AgencyRow.vue'
import CompanyRow from '@/components/follow/CompanyRow.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSelect from '@/components/ui/UiSelect.vue'
import UiTabs from '@/components/ui/UiTabs.vue'

const PAGE_SIZE = 20
const SORT_OPTIONS = [
  { value: 'recent', label: '최신순' },
  { value: 'oldest', label: '오래된순' },
  { value: 'name', label: '가나다순' },
]

const router = useRouter()
const route = useRoute()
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
      const body = await fetch({ page, size: PAGE_SIZE })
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
const lists = {
  following: makeList((query) => getMyFollowing({ ...query, sort: sort.value })),
  followers: makeList((query) => getMyFollowers({ ...query, sort: sort.value })),
  agencies: makeList(getFollowingAgencies),
}

function loadSorted() {
  lists.following.load(1)
  lists.followers.load(1)
}

onMounted(() => {
  loadSorted()
  lists.agencies.load(1)
})
watch(sort, loadSorted)

const tabs = computed(() => [
  { key: 'following', label: '팔로잉', count: lists.following.body?.totalCount },
  { key: 'followers', label: '팔로워', count: lists.followers.body?.totalCount },
  { key: 'agencies', label: '관심 기관', count: lists.agencies.body?.totalCount },
])

// BUG-1738 (D-118 2번): 탭은 주소 ?tab=(followers · agencies)로 연다. 없거나 모르는 값은 「팔로잉」(주소는 고치지 않는다).
// 탭을 누르면 router.replace로 주소를 바꾼다 (「팔로잉」은 tab 키를 뺀다). 화면은 바로 바뀌고 주소가 바뀌면 거기에 따라간다.
const tabFromRoute = () => {
  const key = route.query.tab
  return tabs.value.some((t) => t.key === key && key !== 'following') ? key : 'following'
}
const tab = ref(tabFromRoute())
watch(
  () => route.query.tab,
  () => (tab.value = tabFromRoute()),
)
watch(tab, (key) => {
  if (key === tabFromRoute()) return
  const query = { ...route.query }
  if (key === 'following') delete query.tab
  else query.tab = key
  router.replace({ query })
})
const current = computed(() => lists[tab.value])
const EMPTY_TEXTS = {
  following: '팔로우한 회사가 없습니다',
  followers: '팔로워가 없습니다',
  agencies: '팔로우한 기관이 없습니다',
}
const FAIL_TEXTS = {
  following: '팔로잉 목록을 불러오지 못했습니다',
  followers: '팔로워 목록을 불러오지 못했습니다',
  agencies: '관심 기관 목록을 불러오지 못했습니다',
}
const emptyText = computed(() => EMPTY_TEXTS[tab.value])
const failText = computed(() => FAIL_TEXTS[tab.value])

// 줄 버튼이 바뀐 결과를 목록에 적어 둔다 (다른 탭에 갔다 와서 줄을 다시 그려도 마지막 결과로 보이게)
function onAgencyChange({ agencyCode, following }) {
  const item = lists.agencies.body?.items.find((row) => row.agencyCode === agencyCode)
  if (item) item.following = following
}

// 같은 회사가 팔로잉·팔로워 두 탭에 다 있으면(맞팔로우) 두 줄 모두 적는다
function onCompanyChange({ companyId, following }) {
  for (const list of [lists.following, lists.followers]) {
    const item = list.body?.items.find((row) => row.companyId === companyId)
    if (item) item.following = following
  }
}
</script>

<template>
  <div class="follows">
    <h1 class="text-h5 font-weight-bold mb-3">관심 기업</h1>
    <UiTabs v-model="tab" :tabs="tabs" label="관심 기업 구분">
      <template v-if="tab !== 'agencies'" #end>
        <UiSelect
          v-model="sort"
          class="ui-field-on-page"
          variant="outlined"
          :options="SORT_OPTIONS"
        />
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
      <UiEmpty v-else-if="current.body.items.length === 0" :message="emptyText">
        <p v-if="tab === 'agencies'" class="text-caption ui-sub">
          공고 상세에서 수요기관을 눌러 팔로우할 수 있습니다
        </p>
      </UiEmpty>
      <template v-else>
        <ul class="follow-list">
          <template v-if="tab === 'agencies'">
            <li v-for="agency in current.body.items" :key="`agencies-${agency.agencyCode}`">
              <AgencyRow
                :agency="agency"
                :following="agency.following ?? true"
                @change="onAgencyChange"
              />
            </li>
          </template>
          <template v-else>
            <li v-for="company in current.body.items" :key="`${tab}-${company.companyId}`">
              <CompanyRow
                :company="company"
                show-latest-post
                confirm-unfollow
                @change="onCompanyChange"
              />
            </li>
          </template>
        </ul>
        <ListPagination
          :page="current.page"
          :size="current.body.size"
          :total-count="current.body.totalCount"
          @update:page="current.load($event)"
        />
      </template>
    </section>
  </div>
</template>

<style scoped>
.follow-list {
  list-style: none;
  padding: 8px 0 0;
}

.follow-list li {
  border-bottom: 1px solid var(--line);
}

/* FR-REVIEW-06.6 10: 정렬 칸을 탭 줄 경계선에서 12px 띄운다. 탭은 아래에 붙여 밑줄이 선에 닿게 하고,
   정렬 칸이 없는 「관심 기관」 탭도 같은 높이(칸 38 + 12 + 선 1)라 탭 줄이 움직이지 않는다 */
@media (min-width: 600px) {
  .follows :deep(.ui-tabs) {
    min-height: 51px;
  }

  .follows :deep(.ui-tabs__list) {
    align-self: flex-end;
  }

  .follows :deep(.ui-select) {
    margin-bottom: 12px;
  }
}

/* BUG-1385: 좁은 폭에서는 탭 셋(팔로잉 · 팔로워 · 관심 기관)과 정렬 상자가 한 줄에 다 들어가지 않아 셋째 탭이 가린다.
   탭 줄을 꽉 채우고 정렬 상자를 다음 줄 오른쪽으로 내린다. 밑줄이 탭 바로 아래 오도록 경계선도 탭 줄로 옮긴다.
   공용 UiTabs는 그대로 두고 이 화면에서만 바꾼다. */
@media (max-width: 599.98px) {
  .follows :deep(.ui-tabs) {
    flex-wrap: wrap;
    row-gap: 12px;
    border-bottom: 0;
  }

  .follows :deep(.ui-tabs__list) {
    flex-basis: 100%;
    border-bottom: 1px solid var(--line);
  }

  .follows :deep(.ui-select) {
    margin-left: auto;
  }
}
</style>
