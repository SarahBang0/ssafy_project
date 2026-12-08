<script setup>
// FR-BID-06 「우리 회사 자격 검사」 (와이어프레임 B3). 로그인한 회원에게만 검사한다.
// 종합 판정은 서버 값(지역·면허, 06.4)이고, 표에는 AI가 공고문에서 찾은 항목이 「AI」 표시와 함께 이어진다.
// AI 설명은 접수(202) 뒤 2초마다 조회한다(utils/aiPolling.js). 설명이 실패해도 서버 판정 표는 그대로 둔다 (06.10).
// TODO(API): 서버(#830·#833·#834)가 없어 목 데이터다 (api/qualification.js만 바꾸면 된다).
// 실제 판정으로 읽히지 않게 표시를 붙이고, 가짜 데이터를 끈 배포(utils/mockMode.js)에서는 「준비 중입니다」만 보인다.
import { computed, onBeforeUnmount, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'

import {
  getQualification,
  getQualificationQuestion,
  requestQualificationExplain,
} from '@/api/qualification'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiMockNote from '@/components/ui/UiMockNote.vue'
import UiNotReady from '@/components/ui/UiNotReady.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import { useAuthStore } from '@/stores/auth'
import { pollQuestion } from '@/utils/aiPolling'
import { formatCollectedAt } from '@/utils/dateText'
import { USE_MOCK } from '@/utils/mockMode'
import { qualificationRows, statusInfo } from '@/utils/qualificationRows'

const props = defineProps({
  bidNo: { type: String, required: true },
})

const auth = useAuthStore()
const route = useRoute()

const result = shallowRef(null)
const failed = ref(false)
const explain = shallowRef(null)
const explainPhase = ref('idle') // 'idle' | 'loading' | 'done' | 'failed' | 'busy'
let latest = 0

async function load() {
  const seq = ++latest
  result.value = null
  failed.value = false
  explain.value = null
  explainPhase.value = 'idle'
  if (!USE_MOCK || !auth.isLoggedIn) return
  try {
    const judged = await getQualification(props.bidNo)
    if (seq !== latest) return
    result.value = judged
  } catch {
    if (seq === latest) failed.value = true
    return
  }
  loadExplain(seq)
}
watch(() => [props.bidNo, auth.isLoggedIn], load, { immediate: true })
onBeforeUnmount(() => {
  latest += 1
})

async function loadExplain(seq = latest) {
  const isActive = () => seq === latest
  explain.value = null
  explainPhase.value = 'loading'
  try {
    const accepted = await requestQualificationExplain(props.bidNo)
    if (!isActive()) return
    const answer = await pollQuestion(accepted.questionId, {
      isActive,
      fetchQuestion: getQualificationQuestion,
    })
    if (!answer) return
    if (answer.status !== 'DONE') throw new Error('failed')
    explain.value = answer
    explainPhase.value = 'done'
  } catch (error) {
    if (!isActive()) return
    explainPhase.value = error?.code === 'AI_QUESTION_IN_PROGRESS' ? 'busy' : 'failed'
  }
}

const rows = computed(() => (result.value ? qualificationRows(result.value, explain.value) : []))
const overall = computed(() => statusInfo(result.value?.status))
const summary = computed(() => {
  const count = (status) => rows.value.filter((row) => row.status === status).length
  return `${rows.value.length}개 항목 중 충족 ${count('MET')} · 확인 필요 ${count('UNKNOWN')} · 미충족 ${count('NOT_MET')}`
})
const collectedText = computed(() => formatCollectedAt(result.value?.collectedAt))
const explainNotice = computed(() => explain.value?.docNotice || explain.value?.notice || '')
</script>

<template>
  <section id="bid-qualification" class="qualification" aria-label="우리 회사 자격 검사">
    <UiSectionHead title="우리 회사 자격 검사">
      <UiButton v-if="result" variant="text" small class="qualification__again" @click="load">
        다시 검사
      </UiButton>
    </UiSectionHead>

    <UiNotReady v-if="!USE_MOCK" />
    <div v-else-if="!auth.isLoggedIn" class="qualification__box">
      <p class="mb-3">로그인하면 우리 회사가 지원할 수 있는지 검사해 드립니다</p>
      <UiButton :to="{ path: '/login', query: { redirect: route.fullPath } }" small
        >로그인</UiButton
      >
    </div>
    <p v-else-if="failed" role="alert" class="ui-danger">자격을 검사하지 못했습니다</p>
    <p v-else-if="!result" role="status" class="ui-sub">검사하는 중입니다</p>

    <template v-else>
      <UiMockNote />
      <p
        v-if="result.canceled"
        role="status"
        class="qualification__canceled text-body-2 mb-3"
        data-testid="qualification-canceled"
      >
        취소된 공고입니다 · 마지막 차수 기준으로 판정했습니다
      </p>
      <div class="qualification__box qualification__box--summary mb-3">
        <p class="text-caption ui-sub">{{ auth.member?.companyName }} 지원 판정</p>
        <p>
          <strong class="qualification__overall">{{ overall?.label }}</strong>
          <span class="text-body-2 ui-sub ml-2">{{ summary }}</span>
        </p>
        <router-link to="/company" class="ui-link text-body-2 font-weight-bold">
          회사 프로필 고치기
          <v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
        </router-link>
      </div>

      <div class="ui-table-wrap">
        <table class="ui-table">
          <thead>
            <tr>
              <th scope="col">항목</th>
              <th scope="col">공고 조건</th>
              <th scope="col">우리 회사</th>
              <th scope="col">판정</th>
              <th scope="col">근거</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="row in rows"
              :key="row.key"
              :class="`qualification__row--${statusInfo(row.status).tone}`"
            >
              <th scope="row">
                {{ row.name }}
                <UiChip v-if="row.ai" tone="line" class="ml-1">AI</UiChip>
              </th>
              <td>{{ row.requirement }}</td>
              <td>
                {{ row.company }}
                <router-link
                  v-if="row.profileLink"
                  to="/company"
                  class="qualification__profile ui-link font-weight-bold"
                >
                  회사 프로필 고치기
                </router-link>
              </td>
              <td>
                <UiChip :tone="statusInfo(row.status).tone">
                  <v-icon :icon="statusInfo(row.status).icon" size="12" aria-hidden="true" />
                  {{ statusInfo(row.status).label }}
                </UiChip>
              </td>
              <td>{{ row.source }}</td>
            </tr>
          </tbody>
        </table>
      </div>
      <p v-if="explainPhase === 'loading'" role="status" class="text-body-2 ui-sub mt-2">
        AI가 공고문에서 다른 자격 항목을 찾는 중입니다
      </p>
      <div
        v-else-if="explainPhase === 'failed' || explainPhase === 'busy'"
        role="alert"
        class="d-flex flex-wrap align-center ga-2 mt-2"
      >
        <span class="text-body-2 ui-danger">
          {{
            explainPhase === 'busy'
              ? '다른 AI 질문에 답하는 중입니다. 끝난 뒤 다시 눌러 주십시오'
              : 'AI 설명을 불러오지 못했습니다'
          }}
        </span>
        <UiButton small class="qualification__explain-again" @click="loadExplain()">
          AI 설명 다시 받기
        </UiButton>
      </div>
      <p v-else-if="explainNotice" class="text-body-2 ui-sub mt-2">{{ explainNotice }}</p>
      <p
        v-if="collectedText"
        class="text-caption ui-sub mt-2"
        data-testid="qualification-collected"
      >
        나라장터 제한 조건 · {{ collectedText }}
      </p>
      <p class="text-caption ui-sub mt-2">
        지역 · 면허처럼 비교할 수 있는 항목은 서버가 판정합니다 · AI는 공고문에서 근거 쪽수만
        찾습니다
      </p>
    </template>
  </section>
</template>

<style scoped>
/* 좁은 화면에서 글자가 세로로 쪼개지지 않게: 표만 옆으로 넘긴다 */
.ui-table {
  min-width: 560px;
}

.qualification__box {
  padding: 18px 20px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
  font-size: 0.875rem;
}

.qualification__box--summary {
  border-color: var(--ink);
}

.qualification__overall {
  font-size: 1.5rem;
}

.qualification__canceled {
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  background: var(--warn-bg);
}

.qualification__profile {
  display: inline-block;
  margin-left: 4px;
}

.qualification__row--ok {
  background: var(--ok-bg);
}

.qualification__row--warn {
  background: var(--warn-bg);
}

.qualification__row--mute {
  background: var(--bg2);
}
</style>
