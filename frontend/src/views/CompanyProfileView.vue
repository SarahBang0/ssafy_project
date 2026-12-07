<script setup>
// 회사 프로필 화면 (FR-USER-03.11 틀, 03.12 불러오기·4칸 폼). 제목·안내 아래에 프로필(getProfile) 상태에 따라 로딩·오류·폼을 그린다.
// 들어올 때마다 부른다(스토어에 두지 않는다). 지역 목록(getRegions)은 프로필과 나란히, 따로 부른다.
// 실패해도 폼은 그대로 쓰고 지역 칸만 다시 시도를 보인다. 저장(03.13)과 보유 면허 칩(03.14)은 CompanyProfileForm이 한다.
import { ref, shallowRef } from 'vue'

import { getProfile } from '@/api/companies'
import { getRegions } from '@/api/regions'
import CompanyProfileForm from '@/components/company/CompanyProfileForm.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import { useAuthStore } from '@/stores/auth'

const SKELETON_ROW_COUNT = 4

const auth = useAuthStore()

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
  <v-container class="py-8">
    <div class="mb-6">
      <div class="d-flex flex-wrap align-center justify-space-between ga-2">
        <h1 class="text-h5 font-weight-bold mb-1">회사 프로필</h1>
        <router-link to="/me/follows" class="ui-link text-body-2 font-weight-bold">
          관심 기업
          <v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
        </router-link>
      </div>
      <p class="text-body-2 text-medium-emphasis">
        맞춤 공고를 고를 때 쓰여요. 대표만 수정할 수 있어요.
      </p>
    </div>
    <v-row>
      <v-col cols="12" md="8" lg="6">
        <CompanyProfileForm
          v-if="phase === 'ready'"
          :profile="profile"
          :regions="regions"
          :regions-phase="regionsPhase"
          :regions-retrying="regionsRetrying"
          @retry-regions="retryRegions"
        />
        <v-card v-else variant="outlined" class="pa-6">
          <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤 조각은 감춘다 -->
          <div v-if="phase === 'loading'" role="status">
            <span class="d-sr-only">회사 프로필을 불러오는 중이에요</span>
            <div aria-hidden="true">
              <v-skeleton-loader v-for="n in SKELETON_ROW_COUNT" :key="n" boilerplate type="text" />
            </div>
          </div>
          <RetryNotice
            v-else
            message="회사 프로필을 불러오지 못했어요"
            :retrying="retrying"
            @retry="retry"
          />
        </v-card>
      </v-col>
    </v-row>
  </v-container>
</template>
