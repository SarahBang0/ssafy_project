<script setup>
// 내 조건 화면 (FR-USER-04.8·04.9·04.10·04.11). 제목·안내 아래에 불러오기(getConditions) 상태에 따라 로딩·오류·폼을 그린다.
// 들어올 때마다 부른다(스토어에 조건을 두지 않는다). 「빈」 상태는 없다: 저장한 적 없으면 빈 조건 폼이다.
// 분류 선택지(getCategories)는 조건과 나란히, 따로 부른다. 실패해도 폼은 그대로 쓰고 분류 칸만 다시 시도를 보인다.
// 저장(04.11)은 ConditionsForm이 한다.
// FR-USER-03.15 4·5번 (확정 시안 E3): 먼저 보기 화면(ConditionsSummary)과 「이 조건에 맞는 공고가 지금 n건 있습니다」
// (맞춤 공고 totalCount, 못 받으면 줄 없이). 대표(OWNER)에게만 「맞춤 조건 수정하기」가 있고 누르면 입력 화면(제목 「맞춤 조건 수정」)이 된다.
// 저장된 조건이 비어 있는 회사의 대표는 바로 입력 화면이다. 저장하면 지금처럼 맞춤 공고로 간다.
// FR-MYPAGE-01.30: 「취소」는 폼의 저장 버튼 왼쪽이고, 기업 구성원에게는 수정 버튼 자리에 「대표만 수정 가능」 배지가 있다.
import { computed, ref, shallowRef } from 'vue'

import { getCategories } from '@/api/categories'
import { getConditions } from '@/api/companies'
import { getRecommendedBids } from '@/api/recommended'
import ConditionsForm from '@/components/conditions/ConditionsForm.vue'
import ConditionsSummary from '@/components/conditions/ConditionsSummary.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { useAuthStore } from '@/stores/auth'
import { companyMenuNames, isPersonalMenu, showCompanyMembers } from '@/utils/memberMenu'
import { toCategoryItems } from '@/utils/categoryItems'

const SKELETON_ROW_COUNT = 4

const auth = useAuthStore()
const isOwner = computed(() => auth.member?.role === 'OWNER')
// 기업 회원으로 확정된 구성원(대표 아님). 회사 프로필 화면과 같은 조건이다 (FR-USER-07.26)
const isCompanyMember = computed(() => showCompanyMembers(auth) && !isOwner.value)
const personal = computed(() => isPersonalMenu(auth))
const namesPending = computed(() => companyMenuNames(auth).pending)

// 보기 · 입력 (FR-USER-03.15). canCancel은 보기에서 「수정하기」로 들어왔을 때만 (빈 조건으로 바로 열린 입력은 돌아갈 보기가 없다)
const editing = ref(false)
const canCancel = ref(false)
const matchCount = ref(null)

const isEmptyConditions = (c) =>
  (c?.includeKeywords ?? []).length === 0 &&
  (c?.excludeKeywords ?? []).length === 0 &&
  (c?.categories ?? []).length === 0 &&
  c?.budgetMin == null &&
  c?.budgetMax == null &&
  c?.negotiationOnly !== true

// 맞춤 공고 건수: 보기 화면에서만 한 번 부른다. 실패하면 줄을 그리지 않는다
async function loadMatchCount() {
  try {
    const result = await getRecommendedBids({ size: 1 })
    matchCount.value = typeof result?.totalCount === 'number' ? result.totalCount : null
  } catch {
    matchCount.value = null
  }
}

function startEdit() {
  editing.value = true
  canCancel.value = true
}

function cancelEdit() {
  editing.value = false
  canCancel.value = false
}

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
    editing.value = isOwner.value && isEmptyConditions(result)
    phase.value = 'ready'
    if (!editing.value) loadMatchCount()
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
  <div class="company-conditions">
    <div class="mb-6">
      <h1 class="company-conditions__title mb-1">
        {{ editing ? '맞춤 조건 수정' : '맞춤 조건' }}
      </h1>
      <!-- FR-USER-07.26 개인 회원은 「내 맞춤 공고」. 회원 종류를 받기 전에는 기업 글자로 자리만 잡고 가린다 -->
      <p
        class="company-conditions__desc"
        :class="{ 'company-conditions__desc--pending': namesPending }"
      >
        저장하면 {{ personal ? '내' : '우리 회사 모두의' }} 맞춤 공고가 바로 바뀝니다
      </p>
    </div>
    <v-row>
      <v-col cols="12">
        <template v-if="phase === 'ready'">
          <ConditionsForm
            v-if="editing"
            :conditions="conditions"
            :category-items="categoryItems"
            :categories-loading="categoryPhase === 'loading'"
            :categories-failed="categoryPhase === 'error'"
            :categories-retrying="categoriesRetrying"
            :cancelable="canCancel"
            @retry-categories="retryCategories"
            @cancel="cancelEdit"
          />
          <template v-else>
            <div
              v-if="matchCount !== null"
              class="company-conditions__count mb-4"
              data-testid="conditions-match-count"
            >
              <span>
                이 조건에 맞는 공고가 지금
                <strong>{{ matchCount.toLocaleString('ko-KR') }}건</strong> 있습니다
              </span>
              <UiMoreLink to="/recommended">맞춤 공고 보기</UiMoreLink>
            </div>
            <ConditionsSummary :conditions="conditions" />
            <!-- 「맞춤 조건 수정하기」는 내용 아래 오른쪽 (디자이너 검수 FR-USER-03.17) -->
            <div v-if="isOwner" class="d-flex justify-end mt-6">
              <UiButton variant="primary" class="company-conditions__edit" @click="startEdit">
                맞춤 조건 수정하기
              </UiButton>
            </div>
            <div v-else-if="isCompanyMember" class="d-flex justify-end mt-6">
              <UiChip tone="soft" data-testid="owner-only-badge">대표만 수정 가능</UiChip>
            </div>
          </template>
        </template>
        <v-card v-else variant="outlined" class="pa-6">
          <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤 조각은 감춘다 -->
          <div v-if="phase === 'loading'" role="status">
            <span class="d-sr-only">맞춤 조건을 불러오는 중입니다</span>
            <div aria-hidden="true">
              <v-skeleton-loader v-for="n in SKELETON_ROW_COUNT" :key="n" boilerplate type="text" />
            </div>
          </div>
          <RetryNotice
            v-else
            message="맞춤 조건을 불러오지 못했습니다"
            :retrying="retrying"
            @retry="retry"
          />
        </v-card>
      </v-col>
    </v-row>
  </div>
</template>

<style scoped>
/* 디자인 시안 v2 E3 377:8312 (FR-USER-03.16): 검정 수정 버튼, 회색 건수 줄, 회색 이름 칸 표(ConditionsSummary) */
.company-conditions__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

.company-conditions__count {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 4px 16px;
  padding: 12px 16px;
  background: var(--bg);
  border-radius: var(--radius-md);
  font-size: var(--fs-body);
  color: var(--ink);
}

/* 좁아서 한 줄에 안 들어가면 링크가 문장 아래 줄 오른쪽으로 간다 */
.company-conditions__count .ui-more-link {
  margin-left: auto;
}

.company-conditions__desc {
  font-size: var(--fs-small);
  color: var(--sub);
}

.company-conditions__desc--pending {
  visibility: hidden;
}

.company-conditions__edit {
  height: var(--ctl-h) !important;
  font-size: var(--fs-body);
}
</style>
