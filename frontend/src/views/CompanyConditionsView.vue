<script setup>
// 내 조건 화면 (FR-USER-04.8·04.9·04.10·04.11). 제목·안내 아래에 불러오기(getConditions) 상태에 따라 로딩·오류·폼을 그린다.
// 들어올 때마다 부른다(스토어에 조건을 두지 않는다). 「빈」 상태는 없다: 저장한 적 없으면 빈 조건 폼이다.
// 분류 선택지(getCategories)는 조건과 나란히, 따로 부른다. 실패해도 폼은 그대로 쓰고 분류 칸만 다시 시도를 보인다.
// 저장(04.11)은 ConditionsForm이 한다.
import { ref, shallowRef } from 'vue'

import { getCategories } from '@/api/categories'
import { getConditions } from '@/api/companies'
import ConditionsForm from '@/components/conditions/ConditionsForm.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import { useAuthStore } from '@/stores/auth'
import { toCategoryItems } from '@/utils/categoryItems'

const SKELETON_ROW_COUNT = 4

const auth = useAuthStore()

// 'loading' | 'ready' | 'error'
const phase = ref('loading')
const conditions = shallowRef(null)
const retrying = ref(false)

// 요청마다 올리는 번호. 마지막 요청의 응답만 반영한다.
let requestSeq = 0

async function load() {
  const seq = ++requestSeq
  try {
    const result = await getConditions()
    if (seq !== requestSeq) return
    conditions.value = result
    phase.value = 'ready'
  } catch (error) {
    if (seq !== requestSeq) return
    // 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다 (FR-USER-02). 그 경우(로그인 상태가 빔)는
    // 오류 문구를 띄우지 않고 로딩 그대로 둔다 (다시 시도 중이던 401이면 실패 문구가 남지 않게 로딩으로 되돌린다).
    // 재발급은 됐는데 다시 보낸 요청이 또 401이면 로그인 상태가 그대로라 인터셉터가 보내지 않는다. 이때는 일반 실패와 같이 보인다.
    phase.value = error?.status === 401 && !auth.isLoggedIn ? 'loading' : 'error'
  } finally {
    if (seq === requestSeq) retrying.value = false
  }
}

// 다시 부르는 동안은 버튼이 비활성이라 이벤트가 오지 않는다
function retry() {
  retrying.value = true
  load()
}

// 분류 선택지: 'loading' | 'ready' | 'error'. 조건과 따로 부르고 마지막 요청의 응답만 반영한다.
const categoryPhase = ref('loading')
const categoryItems = shallowRef([])
const categoriesRetrying = ref(false)
let categorySeq = 0

async function loadCategories() {
  const seq = ++categorySeq
  try {
    const result = await getCategories()
    if (seq !== categorySeq) return
    categoryItems.value = toCategoryItems(result?.groups)
    categoryPhase.value = 'ready'
  } catch {
    if (seq !== categorySeq) return
    categoryPhase.value = 'error'
  } finally {
    if (seq === categorySeq) categoriesRetrying.value = false
  }
}

// 다시 부르는 동안은 버튼이 비활성이라 이벤트가 오지 않는다
function retryCategories() {
  categoriesRetrying.value = true
  loadCategories()
}

load()
loadCategories()
</script>

<template>
  <v-container class="py-8">
    <div class="mb-6">
      <h1 class="text-h5 font-weight-bold mb-1">맞춤 조건</h1>
      <p class="text-body-2 text-medium-emphasis">
        저장하면 우리 회사 모두의 맞춤 공고가 바로 바뀌어요.
      </p>
    </div>
    <v-row>
      <v-col cols="12" md="8" lg="6">
        <ConditionsForm
          v-if="phase === 'ready'"
          :conditions="conditions"
          :category-items="categoryItems"
          :categories-loading="categoryPhase === 'loading'"
          :categories-failed="categoryPhase === 'error'"
          :categories-retrying="categoriesRetrying"
          @retry-categories="retryCategories"
        />
        <v-card v-else variant="outlined" class="pa-6">
          <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤 조각은 감춘다 -->
          <div v-if="phase === 'loading'" role="status">
            <span class="d-sr-only">맞춤 조건을 불러오는 중이에요</span>
            <div aria-hidden="true">
              <v-skeleton-loader v-for="n in SKELETON_ROW_COUNT" :key="n" boilerplate type="text" />
            </div>
          </div>
          <RetryNotice
            v-else
            message="맞춤 조건을 불러오지 못했어요"
            :retrying="retrying"
            @retry="retry"
          />
        </v-card>
      </v-col>
    </v-row>
  </v-container>
</template>
