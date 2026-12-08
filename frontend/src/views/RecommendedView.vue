<script setup>
// 맞춤 목록 화면의 틀 (FR-MATCH-01.12·01.24): 제목·맞춤 조건 줄·탭 「공고」/「사전규격」. 탭 내용은 중첩 라우트가 채운다 (목록은 01.14·01.18).
// FR-MATCH-01.26 (확정 시안 B2): 공고 LNB 안 제목, 회색 줄에 맞춤 조건, 탭 「입찰 공고 n」·「사전규격 n」(각 탭이 받은 totalCount, 모르면 이름만).
// 맞춤 조건은 이 틀이 마운트 때 한 번만 받아 줄·두 탭·빈 목록 안내가 같이 쓴다 (정한 것 43번). 탭을 옮겨도 다시 부르지 않는다.
import { computed, onBeforeUnmount, provide, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import { getConditions } from '@/api/companies'
import ConditionsBar from '@/components/conditions/ConditionsBar.vue'
import { RECOMMENDED_CONDITIONS_KEY } from '@/utils/recommendedConditions'

const route = useRoute()
const router = useRouter()

const shared = reactive({
  status: 'loading',
  conditions: null,
  reloadToken: 0,
  counts: { bid: null, preSpec: null },
})
const countText = (n) => (n === null || n === undefined ? '' : n.toLocaleString('ko-KR'))
provide(RECOMMENDED_CONDITIONS_KEY, shared)

// 「다시 시도」를 누른 뒤 응답이 올 때까지 true
const retrying = ref(false)
let unmounted = false
onBeforeUnmount(() => {
  unmounted = true
})

async function loadConditions() {
  try {
    const value = await getConditions()
    if (unmounted) return
    if (!value) throw new Error('맞춤 조건 응답이 비었다') // 못 받은 것으로 본다 (빈 값으로 박스를 열면 저장된 조건을 덮어쓴다)
    shared.conditions = value
    shared.status = 'ready'
  } catch {
    if (unmounted) return
    shared.conditions = null
    shared.status = 'error'
  }
}

loadConditions()

async function onRetry() {
  retrying.value = true
  await loadConditions()
  retrying.value = false
}

// 사전규격 탭에는 분류·협상이 쓰이지 않아 그 배지만 흐리게 한다 (정한 것 38번)
const dimmedKinds = computed(() =>
  route.name === 'recommended-pre-specs' ? ['category', 'negotiation'] : [],
)

// 저장하면 보낸 6키가 새 조건이다 (다시 부르지 않는다). 그다음 지금 탭을 1쪽부터 다시 부른다 (정한 것 49번):
// 주소에 page가 있으면 page만 빼 push하고, 없으면(이미 1쪽) reloadToken을 올려 탭이 같은 조건으로 한 번 더 부르게 한다.
// 어느 쪽이든 목록 요청은 한 번이다. 저장 중 화면을 떠나면 이 틀이 사라져 saved가 오지 않는다.
// 주소 글자를 비교하지 않는다: ?from=%2Fme처럼 인코딩된 값이 있으면 글자는 달라도 라우터는 같은 주소로 보고 이동하지 않는다 (#636 지은 참고 1).
// 지금 탭이 아닌 쪽 건수는 옛 조건의 값이라 비워 이름만 보인다 (모르면 이름만, 그 탭을 열면 다시 붙는다, #973 리뷰).
function onSaved(payload) {
  shared.conditions = payload
  if (route.name === 'recommended-pre-specs') shared.counts.bid = null
  else shared.counts.preSpec = null
  if (!Object.hasOwn(route.query, 'page')) {
    shared.reloadToken += 1
    return
  }
  const query = { ...route.query }
  delete query.page
  router.push({ path: route.path, query })
}
</script>

<template>
  <div class="recommended">
    <h1 class="recommended__title mb-4">맞춤 공고</h1>

    <!-- 회색 줄은 ConditionsBar 뿌리에 그린다 (제목 바로 아래 형제 구조 그대로) -->
    <ConditionsBar
      class="recommended__conditions ui-card mb-6"
      heading="mobile"
      :status="shared.status"
      :conditions="shared.conditions"
      :retrying="retrying"
      :dimmed-kinds="dimmedKinds"
      @retry="onRetry"
      @saved="onSaved"
    />

    <!-- 선택된 탭은 라우트 이름으로 정한다. Vuetify의 링크 활성(exact)은 쿼리까지 같아야 해서,
         ?sort=·?page=가 있는 공고 주소로 돌아오면 「사전규격」 선택이 남았다 (#476 리뷰).
         「공고」의 exact는 사전규격 탭에서 「공고」 링크가 같이 활성이 되지 않게 둔다 -->
    <v-tabs :model-value="route.name" align-tabs="start" class="recommended__tabs mb-4">
      <v-tab to="/recommended" value="recommended" exact class="text-none">
        입찰 공고<span v-if="countText(shared.counts.bid)" class="recommended__count">{{
          countText(shared.counts.bid)
        }}</span>
      </v-tab>
      <v-tab to="/recommended/pre-specs" value="recommended-pre-specs" class="text-none">
        사전규격<span v-if="countText(shared.counts.preSpec)" class="recommended__count">{{
          countText(shared.counts.preSpec)
        }}</span>
      </v-tab>
    </v-tabs>

    <router-view />
  </div>
</template>

<style scoped>
/* 디자인 시안 v2 맞춤 공고 377:4609 (FR-BID-02.23): 내 조건은 흰 카드, 탭은 청록 밑줄, 건수는 탭 글자와 같은 색 */
.recommended__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

.recommended__conditions {
  padding: 12px 16px;
}

.recommended__count {
  margin-left: 6px;
  color: inherit;
}
</style>
