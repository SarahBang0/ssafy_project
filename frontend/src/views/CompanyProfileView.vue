<script setup>
// 회사 프로필 화면 (FR-USER-03.11 틀, 03.12 불러오기·4칸 폼). 제목·안내 아래에 프로필(getProfile) 상태에 따라 로딩·오류·폼을 그린다.
// 들어올 때마다 부른다(스토어에 두지 않는다). 지역 목록(getRegions)은 프로필과 나란히, 따로 부른다.
// 실패해도 폼은 그대로 쓰고 지역 칸만 다시 시도를 보인다. 저장(03.13)과 보유 면허 칩(03.14)은 CompanyProfileForm이 한다.
// FR-USER-03.15 (확정 시안 E2): 먼저 보기 화면(CompanyProfileSummary). 대표(OWNER)에게만 「프로필 수정하기」가 있고,
// 누르면 같은 주소에서 입력 화면(제목 「회사 프로필 수정」, 「취소」 · 「저장」)이 된다. 저장하거나 취소하면 보기로 돌아온다.
// 가입 직후(from=signup)는 지금처럼 바로 입력 화면이고 저장하면 맞춤 조건으로 간다.
// FR-USER-07.10: 보기 화면 맨 위(제목 아래)에 기업 대표만 보는 「초대 코드」 카드를 둔다. 입력 화면에서는 그리지 않는다.
import { computed, ref, shallowRef } from 'vue'
import { useRoute } from 'vue-router'

import { getProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import CompanyProfileForm from '@/components/company/CompanyProfileForm.vue'
import CompanyProfileSummary from '@/components/company/CompanyProfileSummary.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import { useAuthStore } from '@/stores/auth'
import { companyMenuNames, showCompanyMembers } from '@/utils/memberMenu'

const SKELETON_ROW_COUNT = 4

const auth = useAuthStore()
const route = useRoute()
// FR-USER-07.17 개인 회원은 제목이 「내 프로필」. 회원 종류를 받기 전에는 기업 글자로 자리만 잡고 가린다 (07.11과 같다)
const menuNames = computed(() => companyMenuNames(auth))

// 보기 · 입력 (FR-USER-03.15)
const fromSignup = computed(() => route?.query?.from === 'signup')
const isOwner = computed(() => auth.member?.role === 'OWNER')
// FR-USER-07.26 기업 회원으로 확정된 구성원(대표 아님). 개인 회원 · 회원 종류를 받기 전에는 false
const isCompanyMember = computed(() => showCompanyMembers(auth) && !isOwner.value)
const editing = ref(false)
const savedNotice = ref(false)
const showForm = computed(() => fromSignup.value || editing.value)

function startEdit() {
  savedNotice.value = false
  editing.value = true
}

function cancelEdit() {
  editing.value = false
}

function onSaved(result) {
  profile.value = result
  editing.value = false
  savedNotice.value = true
}

// 오류 뒤 상태. 401은 인터셉터가 재발급하고 실패하면 스토어를 비우고 로그인으로 보낸다 (FR-USER-02). 그 경우(로그인 상태가 빔)는
// 오류 문구를 띄우지 않고 로딩 그대로 둔다. 재발급은 됐는데 다시 보낸 요청이 또 401이면 일반 실패와 같이 보인다.
const failedPhase = (error) => (error?.status === 401 && !auth.isLoggedIn ? 'loading' : 'error')

// 프로필: 'loading' | 'ready' | 'error'. 요청마다 올리는 번호로 마지막 요청의 응답만 반영한다.
const phase = ref('loading')
const profile = shallowRef(null)
const retrying = ref(false)
let requestSeq = 0

async function load() {
  const seq = ++requestSeq
  try {
    const result = await getProfile()
    if (seq !== requestSeq) return
    profile.value = result
    phase.value = 'ready'
  } catch (error) {
    if (seq !== requestSeq) return
    phase.value = failedPhase(error)
  } finally {
    if (seq === requestSeq) retrying.value = false
  }
}

// 다시 부르는 동안은 버튼이 비활성이라 이벤트가 오지 않는다
function retry() {
  retrying.value = true
  load()
}

// 지역 목록: 'loading' | 'ready' | 'error'. 프로필과 따로 부르고 마지막 요청의 응답만 반영한다.
const regionsPhase = ref('loading')
const regions = shallowRef([])
const regionsRetrying = ref(false)
let regionsSeq = 0

async function loadRegions() {
  const seq = ++regionsSeq
  try {
    const result = await getRegions()
    if (seq !== regionsSeq) return
    regions.value = result
    regionsPhase.value = 'ready'
  } catch (error) {
    if (seq !== regionsSeq) return
    regionsPhase.value = failedPhase(error)
  } finally {
    if (seq === regionsSeq) regionsRetrying.value = false
  }
}

function retryRegions() {
  regionsRetrying.value = true
  loadRegions()
}

load()
loadRegions()
</script>

<template>
  <div class="company-profile">
    <div class="mb-6">
      <div class="d-flex flex-wrap align-center justify-space-between ga-2">
        <h1
          class="company-profile__title mb-1"
          :class="{ 'company-profile__title--pending': menuNames.pending }"
        >
          {{ editing && !fromSignup ? `${menuNames.profile} 수정` : menuNames.profile }}
        </h1>
        <div class="d-flex align-center ga-3">
          <!-- 디자인 시안 v2 E2 (FR-USER-03.16): 「관심 기업 ›」은 왼쪽 LNB에 있어 뺀다 (12/08 예진, 시안과 다르게 둠). 직원 초대하기는 범위 밖.
               「프로필 수정하기」는 내용 아래 오른쪽으로 옮겼다 (디자이너 검수 FR-USER-03.17) -->
          <v-btn v-if="editing && !fromSignup" variant="text" @click="cancelEdit">취소</v-btn>
        </div>
      </div>
      <!-- FR-USER-07.26 설명은 명사형 한 줄. 「대표만 수정 가능」은 구성원에게만 배지로 보인다 -->
      <p class="company-profile__desc">맞춤 공고 선택 시 사용</p>
    </div>
    <v-row>
      <v-col cols="12">
        <template v-if="phase === 'ready'">
          <CompanyProfileForm
            v-if="showForm"
            :profile="profile"
            :regions="regions"
            :regions-phase="regionsPhase"
            :regions-retrying="regionsRetrying"
            @retry-regions="retryRegions"
            @saved="onSaved"
          />
          <template v-else>
            <p v-if="savedNotice" role="status" class="text-body-2 text-success mb-3">
              저장했습니다
            </p>
            <CompanyProfileSummary :profile="profile" />
            <div v-if="isOwner" class="d-flex justify-end mt-6">
              <UiButton variant="primary" class="company-profile__edit" @click="startEdit">
                프로필 수정하기
              </UiButton>
            </div>
            <!-- FR-USER-07.26 기업 구성원(대표 아님)에게만, 「프로필 수정하기」 자리에 회색 배지 -->
            <div v-else-if="isCompanyMember" class="d-flex justify-end mt-6">
              <UiChip
                tone="soft"
                class="company-profile__owner-only"
                data-testid="owner-only-badge"
              >
                대표만 수정 가능
              </UiChip>
            </div>
          </template>
        </template>
        <v-card v-else variant="outlined" class="pa-6">
          <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤 조각은 감춘다 -->
          <div v-if="phase === 'loading'" role="status">
            <span class="d-sr-only">회사 프로필을 불러오는 중입니다</span>
            <div aria-hidden="true">
              <v-skeleton-loader v-for="n in SKELETON_ROW_COUNT" :key="n" boilerplate type="text" />
            </div>
          </div>
          <RetryNotice
            v-else
            message="회사 프로필을 불러오지 못했습니다"
            :retrying="retrying"
            @retry="retry"
          />
        </v-card>
      </v-col>
    </v-row>
  </div>
</template>

<style scoped>
.company-profile__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

.company-profile__title--pending {
  visibility: hidden;
}

.company-profile__desc {
  font-size: var(--fs-small);
  color: var(--sub);
}

.company-profile__edit {
  height: var(--ctl-h) !important;
  font-size: var(--fs-body);
}
</style>
