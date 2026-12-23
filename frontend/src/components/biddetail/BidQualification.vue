<script setup>
// FR-BID-06 「우리 회사 자격 검사」 (와이어프레임 B3). 로그인한 회원에게만 검사한다.
// 종합 판정은 서버 값(지역·면허, 06.4)이고, 표에는 AI가 공고문에서 찾은 항목이 「AI」 표시와 함께 이어진다.
// AI 설명은 접수(202) 뒤 2초마다 조회한다(utils/aiPolling.js). 설명이 실패하거나 공고서를 못 읽어도(docNotice)
// 서버 판정 표는 그대로 둔다 (06.10). 판정은 서버 06.4, 설명은 06.7·06.8 실제 API다.
// FR-BID-06.14: 설명을 기다리는 동안 표 맨 아래 「AI가 공고문을 읽는 중입니다」 줄을 두고 종합 판정은 「확인 중」.
// 설명이 실패하거나(조회 결과 실패 · 요청 오류) 다른 AI 질문이 진행 중이면(12/17 바뀜 4-1 · 4-2) AI 줄을 넣지 않고
// 개수 · 종합 판정은 서버 판정 줄(지역 · 면허)만으로 두며, 표 아래 회색 한 줄과 텍스트 버튼 「다시 확인」만 둔다.
// FR-BID-03.21: 판정 칩 · 판정 상자는 충족 초록 · 확인 필요 노랑 · 미충족 빨강(테두리 없이 바탕 + 글자), 줄 바탕은 두지 않는다.
// 고를 수 있는 줄(미충족 · 확인 필요)이 하나도 없으면 체크 열을 두지 않고, 열이 있으면 머리 칸에 「담기」.
// FR-PLAN-06.5 (시안 v2 377:4808): 로그인했고 찜했으면 「미충족」 · 「확인 필요」 줄 맨 왼쪽에 체크 칸, 표 아래 오른쪽에
// 「고른 항목 체크리스트에 담기」 하나 (시안의 줄마다 담기 버튼 대신). 「충족」 줄에는 체크 칸이 없다.
// AI 항목은 AI 설명(근거)이 화면에 보인 뒤에만 고른다. 담는 글은 PLAN.md FR-PLAN-06 정한 것 6번 · 06.7.
// 찜하지 않았으면 그 자리에 「찜하면 체크리스트에 담을 수 있습니다」. 담다가 404면 unwatched를 올려 상세가 다시 부른다.
// FR-BID-03.22 (3차 검수 Z1): 「자격 검사」 제목 오른쪽 물음표 창(BidQualificationHelp)이 「나라장터 제한 조건 · 기준 시각 / 지역 · 면허는 …」 안내를
// 대신하고(표 아래 줄은 없앴다), 판정 제목은 「{회사명} 지원 판정 결과」 · 「내 지원 판정 결과」, 「프로필 확인하기」 버튼은 판정 상자 오른쪽 세로 가운데로 옮겼다.
// 이 구역의 12~16px 글자는 2px씩 키웠다 (판정 글자 · 구역 제목 18 이상은 그대로 · 칸 사이 여백도 그대로).
// FR-BID-03.25 (03.22 11번): 상세 응답의 찜 번호(watchId)로 찜 체크리스트 제목을 받아, 담을 제목이 이미 있는 줄은 체크 칸 대신
// 「이미 담김」(고를 수 없음). 받기 전에는 체크 칸 그대로, 받기 실패면 알리지 않고 모두 고를 수 있다. 고를 줄이 모두 담겼으면 「모두 담았습니다」.
// FR-BID-01.68 (지은 댓글 94): 「다시 검사」는 3줄 요약 재검사로 보이지 않게 제목 줄에서 판정 상자 첫 줄 오른쪽 끝(실패면 실패 문장 옆)으로.
// FR-MYPAGE-01.33: 판정 상자는 제목 → 「n개 항목 중」 → 판정 글자(채운 원 아이콘) → 판정별 개수 배지 3개 → 프로필 링크(오른쪽 아래) 순서.
// FR-BID-01.75: 배지와 프로필 링크를 한 줄에 (배지 왼쪽 · 링크 오른쪽 끝). HTML은 그대로 두고 CSS로만 놓는다.
import { computed, onBeforeUnmount, reactive, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'

import {
  getQualification,
  getQualificationQuestion,
  requestQualificationExplain,
} from '@/api/qualification'
import { getChecklist } from '@/api/plans'
import { addBidChecklist } from '@/api/watches'
import ChecklistPickButton from '@/components/checklist/ChecklistPickButton.vue'
import ChecklistPickStatus from '@/components/checklist/ChecklistPickStatus.vue'
import BidQualificationHelp from '@/components/biddetail/BidQualificationHelp.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import UiSpinner from '@/components/ui/UiSpinner.vue'
import { useChecklistPick } from '@/composables/useChecklistPick'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { pollQuestion } from '@/utils/aiPolling'
import { PICK_TAKEN_LABEL, PICK_WATCH_NEEDED_MESSAGE } from '@/utils/checklistPick'
import { formatCollectedAt, formatCollectedShort } from '@/utils/dateText'
import { companyMenuNames } from '@/utils/memberMenu'
import { qualificationRows, sortRowsByStatus, statusInfo } from '@/utils/qualificationRows'
import { ArrowRight, CircleCheck, CircleQuestionMark, CircleX, RotateCw } from '@lucide/vue'

const props = defineProps({
  bidNo: { type: String, required: true },
  // FR-PLAN-06.5 이 공고를 찜했는가 (상세의 하트와 같은 값, 누르면 바로 바뀐다)
  watched: { type: Boolean, default: false },
  // FR-BID-03.25 우리 회사 찜 번호 (상세 응답 watchId, 찜 안 했거나 비로그인이면 null)
  watchId: { type: Number, default: null },
})
const emit = defineEmits(['unwatched'])

const auth = useAuthStore()
const chat = useChatStore()
const route = useRoute()

const result = shallowRef(null)
const failed = ref(false)
const explain = shallowRef(null)
const explainPhase = ref('idle') // 'idle' | 'loading' | 'done' | 'failed' | 'busy'
let latest = 0

// FR-AI-01.21: 설명이 도는 동안만 챗봇에 이 공고 번호를 알린다. 지울 때는 여기서 둔 값일 때만 지운다
let marked = null
function markExplaining(bidNo) {
  if (bidNo) chat.explainingBidNo = bidNo
  else if (marked && chat.explainingBidNo === marked) chat.explainingBidNo = null
  marked = bidNo
}
// sync: 공고 번호가 바뀌어 idle로 돌아가는 순간 앞 공고의 안내가 남지 않게
watch(explainPhase, (phase) => markExplaining(phase === 'loading' ? props.bidNo : null), {
  flush: 'sync',
})

async function load() {
  const seq = ++latest
  result.value = null
  failed.value = false
  explain.value = null
  explainPhase.value = 'idle'
  if (!auth.isLoggedIn) return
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
  markExplaining(null)
})

async function loadExplain(seq = latest) {
  const isActive = () => seq === latest
  explain.value = null
  explainPhase.value = 'loading'
  try {
    const accepted = await chat.trackExplain(requestQualificationExplain(props.bidNo))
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

// FR-BID-06.14 4-1 · 4-2 (12/17 바뀜): AI가 실패했거나 다른 AI 질문이 진행 중이면 표 아래 회색 안내 한 줄 + 「다시 확인」
const EXPLAIN_NOTE_TEXT = {
  failed: '기업 규모 · 실적 같은 조건은 AI가 확인하지 못했습니다. 공고문 원문을 확인해 주십시오',
  busy: '다른 AI 질문에 답하는 중입니다. 잠시 뒤 다시 확인해 주십시오',
}
const explainNoteText = computed(() => EXPLAIN_NOTE_TEXT[explainPhase.value] ?? '')
// FR-BID-06.14: AI 설명을 기다리는 동안은 표 맨 아래 「읽는 중」 줄을 따로 그리고(개수에 들지 않는다) 종합 판정은 「확인 중」
const aiPending = computed(() => explainPhase.value === 'loading')

// FR-USER-07.18: 개인 회원이면 칸 이름 「우리 회사」가 「내 정보」. 회원 종류를 받기 전에는 기업 글자로 자리만 잡고 가린다.
const whoPending = computed(() => companyMenuNames(auth).pending)
const personal = computed(() => !whoPending.value && auth.memberType === 'PERSONAL')
const whoName = computed(() => (personal.value ? '내 정보' : '우리 회사'))

// FR-BID-06.12: 미충족 → 확인 필요 → 충족 순 줄 목록
const rows = computed(() =>
  result.value ? sortRowsByStatus(qualificationRows(result.value, explain.value)) : [],
)

// 면허 방법마다 칩은 3개까지, 「+N」을 누르면 그 방법의 칩을 모두 보인다
const CHIP_LIMIT = 3
const openMethods = ref(new Set())
const visibleChips = (names, index) =>
  openMethods.value.has(index) ? names : names.slice(0, CHIP_LIMIT)
function showAllChips(index) {
  openMethods.value = new Set([...openMethods.value, index])
}
const licenseLead = (groups) =>
  groups.length > 1
    ? `아래 ${groups.length}가지 중 하나를 모두 갖춰야 합니다`
    : '모두 갖춰야 합니다'
const overall = computed(() =>
  aiPending.value ? { label: '확인 중' } : statusInfo(result.value?.status),
)
// FR-MYPAGE-01.33: 판정 글자 앞 채운 원 아이콘 (「확인 중」은 판정이 없어 아이콘도 없다)
const VERDICT_ICONS = { ok: CircleCheck, warn: CircleQuestionMark, danger: CircleX }
const overallIcon = computed(() => VERDICT_ICONS[overall.value?.tone])
// FR-BID-03.21 2번: 「확인 중」은 지금 바탕, 그 밖에는 판정 색
const overallTone = computed(() =>
  aiPending.value ? '' : `qualification__box--${overall.value.tone}`,
)
// FR-MYPAGE-01.33: 판정별 개수 배지 (충족 · 확인 필요 · 미충족 순)
const countBadges = computed(() =>
  ['MET', 'UNKNOWN', 'NOT_MET'].map((status) => ({
    status,
    ...statusInfo(status),
    count: rows.value.filter((row) => row.status === status).length,
  })),
)
const collectedText = computed(() => formatCollectedAt(result.value?.collectedAt))
// FR-BID-03.23: 판정 상자 제목 옆 작은 기준 시각 「MM/DD HH:mm」 (물음표 창을 열지 않아도 보이게)
const collectedShort = computed(() => formatCollectedShort(result.value?.collectedAt))
// FR-BID-01.66 7번: 공고서를 못 읽었다는 안내는 표 위. 다른 안내(notice)는 그 안내가 없을 때 표 아래
const docNotice = computed(() => explain.value?.docNotice || '')
const explainNotice = computed(() => (docNotice.value ? '' : explain.value?.notice || ''))
const hasAiRows = computed(() => rows.value.some((row) => row.ai))
// FR-BID-03.16 (디자이너 검수 2차): 근거 쪽수는 서버(AI 설명)가 준 줄이 하나라도 있을 때만 「근거」 칸을 둔다.
// 「확인 필요」 줄 오른쪽에는 회사 프로필로 가는 「프로필 채우기」 보조 버튼을 둔다 (그런 줄이 있을 때만 칸을 둔다).
const hasPages = computed(() => rows.value.some((row) => row.pages?.length))
const hasUnknown = computed(() => rows.value.some((row) => row.status === 'UNKNOWN'))
// 「읽는 중」 줄은 항목 칸 뒤 나머지 칸을 하나로 합친다
const pendingSpan = computed(() => 3 + (hasPages.value ? 1 : 0) + (hasUnknown.value ? 1 : 0))

// FR-PLAN-06.5 체크리스트에 담기. 고르기 상태는 06.6과 같은 useChecklistPick
const pick = reactive(useChecklistPick((titles) => addBidChecklist(props.bidNo, titles)))
const canPick = computed(() => auth.isLoggedIn && props.watched && !pick.watchLost)
const needWatch = computed(() => auth.isLoggedIn && !canPick.value)
watch([() => props.bidNo, () => props.watched, () => auth.isLoggedIn, result], () => pick.reset())
watch(
  () => pick.watchLost,
  (lost) => {
    if (lost) emit('unwatched')
  },
)
// 고를 수 있는 줄: 미충족 · 확인 필요. AI 항목은 설명(근거)이 화면에 보인 뒤에만
const pickableRow = (row) =>
  (row.status === 'NOT_MET' || row.status === 'UNKNOWN') &&
  (!row.ai || explainPhase.value === 'done')
// FR-BID-03.21 5번: 고를 줄이 하나도 없으면 체크 열을 두지 않는다
const showPick = computed(() => canPick.value && rows.value.some(pickableRow))
// 담는 글 (정한 것 6번): AI 항목은 「{항목 이름} 준비」(미충족) · 「{항목 이름} 확인」(확인 필요),
// 서버 판정(지역 · 면허) 줄은 판정 이유에 맞는 할 일 문장 (FR-PLAN-06.7, utils/qualificationRows.js의 todo)
function pickTitle(row) {
  if (row.ai) return `${row.name} ${row.status === 'NOT_MET' ? '준비' : '확인'}`
  return row.todo
}

// FR-BID-03.25: 찜 체크리스트에 이미 있는 제목. 찜 번호 · 찜 여부가 바뀌면 비우고 다시 받는다 (실패는 알리지 않는다).
// 상세를 연 뒤 새로 찜하면 watchId가 계속 null이라 찜 여부도 본다(찜을 풀면 비우고, 다시 찜하면 비운 채 시작, #1644 변경 요청)
let takenSeq = 0
async function loadTaken() {
  const mine = ++takenSeq
  pick.clearTaken()
  if (!auth.isLoggedIn || !props.watched || props.watchId == null) return
  try {
    const body = await getChecklist(props.watchId)
    if (mine === takenSeq) pick.addTaken((body?.items ?? []).map((item) => item.title))
  } catch {
    // 받지 못하면 지금처럼 모두 고를 수 있게 둔다
  }
}
watch([() => props.watchId, () => props.watched, () => auth.isLoggedIn], loadTaken, {
  immediate: true,
})
onBeforeUnmount(() => {
  takenSeq += 1
})
const takenRow = (row) => pickableRow(row) && pick.isTaken(pickTitle(row))
const hasTaken = computed(() => showPick.value && rows.value.some(takenRow))
// 고를 줄이 하나 이상이고 모두 이미 담겼으면 버튼을 끄고 「모두 담았습니다」
const allTaken = computed(() => {
  const pickable = rows.value.filter(pickableRow)
  return pickable.length > 0 && pickable.every(takenRow)
})
</script>

<template>
  <!-- FR-BID-03.19 2번(배포 검수 40): 구역 제목을 탭 이름 「자격 검사」와 같게 -->
  <section id="bid-qualification" class="qualification" aria-label="자격 검사">
    <UiSectionHead title="자격 검사">
      <template #title-end>
        <BidQualificationHelp
          v-if="auth.isLoggedIn && !failed && result"
          :collected-text="collectedText"
        />
      </template>
    </UiSectionHead>

    <p
      v-if="auth.isLoggedIn && !failed && result?.canceled"
      role="status"
      class="qualification__canceled mb-3"
      data-testid="qualification-canceled"
    >
      취소된 공고입니다 · 마지막 차수 기준으로 판정했습니다
    </p>
    <!-- FR-BID-03.14: 판정 상자 오른쪽에 aside 칸(3줄 요약). aside가 비면 판정 상자가 줄을 다 쓴다. 960 미만은 아래로.
         FR-BID-01.75: 판정 상자는 최대 478, 요약이 나머지 폭 -->
    <div class="qualification__top mb-3" data-testid="qualification-top">
      <div v-if="!auth.isLoggedIn" class="qualification__box qualification__box--guest">
        <p class="mb-1">로그인하면 우리 회사가 지원할 수 있는지 검사해 드립니다</p>
        <router-link
          :to="{ path: '/login', query: { redirect: route.fullPath } }"
          class="qualification__login qualification__go"
          >로그인하러 가기<v-icon :icon="ArrowRight" size="16" aria-hidden="true"
        /></router-link>
      </div>
      <div v-else-if="failed" class="qualification__failed">
        <p role="alert" class="ui-danger">자격을 검사하지 못했습니다</p>
        <UiButton variant="text" small class="qualification__again" @click="load">
          <v-icon :icon="RotateCw" size="16" aria-hidden="true" />
          다시 검사
        </UiButton>
      </div>
      <p v-else-if="!result" role="status" class="ui-sub">검사하는 중입니다</p>
      <div
        v-else
        class="qualification__box qualification__box--summary"
        :class="overallTone"
        data-testid="qualification-overall-box"
      >
        <!-- 개인 회원은 「내 …」 -->
        <!-- FR-BID-03.23: 제목 바로 오른쪽에 작은 회색 기준 시각 (실시간이 아님). 좁으면 다음 줄로 -->
        <!-- FR-BID-01.68 5번: 첫 줄 오른쪽 끝에 「다시 검사」. 좁으면 제목 · 기준 시각 묶음 안에서만 줄을 바꾼다 -->
        <div class="qualification__who-line">
          <div class="qualification__who-title">
            <p
              class="qualification__who"
              :class="{ 'qualification__who--pending': whoPending }"
              data-testid="qualification-overall-who"
            >
              {{ personal ? '내' : auth.member?.companyName }} 지원 판정 결과
            </p>
            <span v-if="collectedShort" class="qualification__asof" data-testid="qualification-asof"
              >{{ collectedShort }} 기준</span
            >
          </div>
          <UiButton variant="text" small class="qualification__again" @click="load">
            <v-icon :icon="RotateCw" size="16" aria-hidden="true" />
            다시 검사
          </UiButton>
        </div>
        <!-- FR-MYPAGE-01.33: 항목 수 → 판정 글자 → 판정별 개수 배지 -->
        <p class="qualification__total">{{ rows.length }}개 항목 중</p>
        <strong class="qualification__overall">
          <v-icon v-if="overallIcon" :icon="overallIcon" size="24" aria-hidden="true" />
          {{ overall?.label }}
        </strong>
        <ul class="qualification__counts">
          <li
            v-for="badge in countBadges"
            :key="badge.status"
            class="qualification__count"
            :class="`qualification__count--${badge.count ? badge.tone : 'zero'}`"
          >
            <v-icon :icon="badge.icon" size="16" aria-hidden="true" />
            {{ badge.label }} {{ badge.count }}
          </li>
        </ul>
        <router-link
          to="/company"
          class="qualification__profile-btn qualification__go"
          :class="{ 'qualification__who--pending': whoPending }"
          >{{ personal ? '내 프로필 확인하기' : '회사 프로필 확인하기'
          }}<v-icon :icon="ArrowRight" size="16" aria-hidden="true"
        /></router-link>
      </div>
      <slot name="aside" />
    </div>

    <template v-if="auth.isLoggedIn && !failed && result">
      <p
        v-if="docNotice"
        role="status"
        class="qualification__body-text ui-sub mb-2"
        data-testid="qualification-doc-notice"
      >
        {{ docNotice }}
      </p>
      <!-- FR-BID-06.12: 표 의미는 role로 지키고, 960 미만에서는 줄마다 위아래로 쌓는다 -->
      <table class="qualification__table" role="table">
        <colgroup>
          <col
            v-if="showPick"
            class="qualification__col-pick"
            :class="{ 'qualification__col-pick--taken': hasTaken }"
          />
          <col class="qualification__col-name" />
          <col />
          <col class="qualification__col-company" />
          <col class="qualification__col-status" />
          <col v-if="hasPages" class="qualification__col-pages" />
          <col v-if="hasUnknown" class="qualification__col-action" />
        </colgroup>
        <thead role="rowgroup">
          <tr role="row">
            <th v-if="showPick" scope="col" role="columnheader" class="qualification__pick">
              담기
            </th>
            <th scope="col" role="columnheader">항목</th>
            <th scope="col" role="columnheader">공고 조건</th>
            <th
              scope="col"
              role="columnheader"
              :class="{ 'qualification__who--pending': whoPending }"
              data-testid="qualification-company-head"
            >
              {{ whoName }}
            </th>
            <th scope="col" role="columnheader" class="qualification__status-head">판정</th>
            <th v-if="hasPages" scope="col" role="columnheader">근거</th>
            <td v-if="hasUnknown" role="cell" aria-hidden="true"></td>
          </tr>
        </thead>
        <tbody role="rowgroup">
          <tr
            v-for="row in rows"
            :key="row.key"
            role="row"
            class="qualification__row"
            :class="{
              'qualification__row--pick': showPick,
              'qualification__row--taken': showPick && takenRow(row),
            }"
          >
            <td v-if="showPick" role="cell" class="qualification__pick">
              <!-- FR-BID-03.25: 찜 체크리스트에 이미 있는 줄은 체크 칸 대신 「이미 담김」 (고를 수 없다) -->
              <span v-if="takenRow(row)" class="qualification__taken" data-testid="checklist-taken">
                <v-icon :icon="CircleCheck" size="16" aria-hidden="true" />
                {{ PICK_TAKEN_LABEL }}
              </span>
              <input
                v-else-if="pickableRow(row)"
                type="checkbox"
                class="qualification__check"
                :checked="pick.isPicked(row.key)"
                :disabled="!pick.canPick(row.key)"
                :aria-label="`${row.name} 고르기`"
                @change="pick.toggle(row.key, pickTitle(row))"
              />
            </td>
            <th scope="row" role="rowheader" class="qualification__item">
              <span class="qualification__name">{{ row.name }}</span>
              <span class="qualification__source">{{ row.sourceLabel }}</span>
            </th>
            <td role="cell" class="qualification__requirement">
              <template v-if="row.licenseGroups?.length">
                <p class="qualification__lead">{{ licenseLead(row.licenseGroups) }}</p>
                <div
                  v-for="(names, index) in row.licenseGroups"
                  :key="index"
                  class="qualification__method"
                  data-testid="license-method"
                >
                  <span v-if="row.licenseGroups.length > 1" class="qualification__method-name">
                    방법 {{ index + 1 }}
                  </span>
                  <span class="qualification__chips">
                    <UiChip v-for="name in visibleChips(names, index)" :key="name" tone="line">
                      {{ name }}
                    </UiChip>
                    <button
                      v-if="names.length > visibleChips(names, index).length"
                      type="button"
                      class="qualification__more"
                      :aria-label="`방법 ${index + 1} 면허 ${names.length - CHIP_LIMIT}개 더 보기`"
                      @click="showAllChips(index)"
                    >
                      +{{ names.length - CHIP_LIMIT }}
                    </button>
                  </span>
                </div>
              </template>
              <template v-else>{{ row.requirement }}</template>
            </td>
            <td role="cell" class="qualification__company">
              <span
                class="qualification__company-label"
                :class="{ 'qualification__who--pending': whoPending }"
                >{{ whoName }}<span class="qualification__colon">: </span></span
              >{{ row.company }}
            </td>
            <td role="cell" class="qualification__status">
              <!-- FR-BID-01.66 9번: 첫 줄 높이의 칸 가운데에 칩을 두어 옆 칸 첫 줄과 높이를 맞춘다 -->
              <span class="qualification__verdict-line">
                <UiChip
                  :tone="statusInfo(row.status).tone"
                  class="qualification__verdict"
                  :class="`qualification__verdict--${statusInfo(row.status).tone}`"
                >
                  <v-icon :icon="statusInfo(row.status).icon" size="16" aria-hidden="true" />
                  {{ statusInfo(row.status).label }}
                </UiChip>
              </span>
            </td>
            <td v-if="hasPages" role="cell" class="qualification__pages ui-num">
              {{ row.pages?.length ? row.pages.join(', ') : '-' }}
            </td>
            <td v-if="hasUnknown" role="cell" class="qualification__action">
              <router-link
                v-if="row.status === 'UNKNOWN'"
                to="/company"
                class="qualification__fill"
                data-testid="qualification-fill"
                >프로필 채우기</router-link
              >
            </td>
          </tr>
          <!-- FR-BID-06.14: AI 설명을 기다리는 동안 맨 아래 AI 줄 -->
          <tr
            v-if="aiPending"
            role="row"
            class="qualification__row qualification__row--pending"
            :class="{ 'qualification__row--pick': showPick }"
            data-testid="qualification-ai-pending"
          >
            <td v-if="showPick" role="cell" class="qualification__pick"></td>
            <th scope="row" role="rowheader" class="qualification__item">
              <span class="qualification__name">AI 항목</span>
              <span class="qualification__source">AI</span>
            </th>
            <td role="cell" :colspan="pendingSpan" class="qualification__pending">
              <span role="status" class="qualification__pending-text">
                <UiSpinner :size="16" />
                AI가 공고문을 읽는 중입니다
              </span>
            </td>
          </tr>
        </tbody>
      </table>
      <!-- FR-PLAN-06.5: 표 아래 오른쪽에 담기 버튼 하나 (찜 안 했으면 안내) -->
      <div class="qualification__pick-bar" data-testid="qualification-pick-bar">
        <ChecklistPickButton
          v-if="canPick"
          :count="pick.count"
          :sending="pick.sending"
          :all-taken="allTaken"
          @pick="pick.submit()"
        />
        <p
          v-else-if="needWatch"
          class="qualification__watch-note"
          data-testid="checklist-watch-note"
        >
          {{ PICK_WATCH_NEEDED_MESSAGE }}
        </p>
      </div>
      <ChecklistPickStatus v-if="canPick" :pick="pick" class="qualification__pick-status" />
      <!-- FR-BID-06.14 4-1 · 4-2: 경고가 아니라 안내라 빨강 없이 회색 한 줄, 낭독기에는 role="status"로 알린다 -->
      <div
        v-if="explainNoteText"
        role="status"
        class="d-flex flex-wrap align-center ga-2 mt-2 ui-sub"
        data-testid="qualification-explain-note"
      >
        <span class="qualification__body-text">{{ explainNoteText }}</span>
        <UiButton variant="text" small class="qualification__explain-again" @click="loadExplain()">
          다시 확인
        </UiButton>
      </div>
      <p v-else-if="explainNotice" class="qualification__body-text ui-sub mt-2">
        {{ explainNotice }}
      </p>
      <!-- FR-BID-03.22 5번: 「나라장터 제한 조건 · 기준 시각」 · 「지역 · 면허는 …」 안내는 제목 옆 물음표 창으로 옮겼다 -->
      <p v-if="hasAiRows" class="qualification__note ui-sub mt-2" data-testid="qualification-note">
        <span data-testid="qualification-ai-note">AI 항목은 공고문 원문을 확인해 주십시오</span>
      </p>
    </template>
  </section>
</template>

<style scoped>
/* FR-BID-01.68: 「다시 검사」는 옆의 프로필 링크와 같은 --ink (UiButton 글자 버튼의 --sub !important를 이긴다) */
.qualification__again.v-btn {
  flex: none;
  color: var(--ink) !important;
}

.qualification__again :deep(.v-btn__content) {
  gap: 4px;
}

/* 실패: 문장 옆에 버튼. 판정 상자 대신 aside 옆 칸을 차지한다 */
.qualification__failed {
  display: flex;
  flex-wrap: wrap;
  align-content: flex-start;
  align-items: center;
  column-gap: 8px;
}

/* 판정 · 3줄 요약 상자: 테두리 없이 미색 바탕, 모서리 6 (디자이너 검수 FR-BID-06.13). 높이는 .qualification__top이 늘려 같게 */
.qualification__box {
  padding: 20px 24px;
  border-radius: var(--radius-md);
  background: var(--surface-soft);
  font-size: calc(var(--fs-small) + 2px);
}

.qualification__top {
  display: flex;
  gap: 16px;
  align-items: stretch;
}

.qualification__top > * {
  flex: 1 1 0;
  min-width: 0;
}

/* FR-BID-01.75: 요약이 덜 꺾이게 판정 상자는 최대 478(안쪽 430 + 좌우 여백 48), 나머지는 요약이 쓴다. 혼자면 줄을 다 쓴다 */
@media (min-width: 960px) {
  .qualification__top > :first-child:not(:only-child) {
    flex: 0 1 min(478px, calc(50% - 8px));
  }
}

@media (max-width: 959.98px) {
  .qualification__top {
    flex-direction: column;
  }
}

/* 위에서 아래로 쌓고, 링크(.qualification__go)는 상자가 늘어나도 오른쪽 아래 */
.qualification__box--guest {
  display: flex;
  flex-direction: column;
}

/* FR-BID-01.75: 제목 줄 · 「n개 항목 중」 · 판정 글자는 한 줄씩, 배지(왼쪽 칸)와 프로필 링크(오른쪽 칸)는 마지막 한 줄.
   상자가 옆 요약만큼 늘어나면 남는 높이는 모두 첫 줄(1fr)인 제목 줄 아래로 가고, 나머지는 한 덩어리로 상자 아래쪽에 붙는다. 배지 · 링크 글자 크기는 이 상자 안쪽 폭으로 정한다(@container) */
.qualification__box--summary {
  display: grid;
  grid-template-rows: 1fr;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  column-gap: 8px;
  container-type: inline-size;
}

.qualification__box--summary
  > :is(.qualification__who-line, .qualification__total, .qualification__overall) {
  grid-column: 1 / -1;
}

/* FR-BID-01.68: 첫 줄 오른쪽 끝에 「다시 검사」 */
.qualification__who-line {
  display: flex;
  gap: 8px;
  align-items: flex-start;
  align-self: flex-start;
}

/* FR-BID-03.23: 제목 · 기준 시각 한 줄 (좁으면 기준 시각이 다음 줄로) */
.qualification__who-title {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  column-gap: 8px;
  min-width: 0;
  overflow-wrap: anywhere;
}

/* 버튼 높이(28)만큼 상자가 높아지지 않게 위아래로 4씩 내보내고, 글자 끝은 안쪽 여백에 맞춘다(오른쪽 -12) */
.qualification__who-line .qualification__again.v-btn {
  max-width: none; /* Vuetify의 100%면 여백만큼 버튼이 줄어든다 */
  margin: -4px -12px -4px auto;
}

.qualification__asof {
  color: var(--sub);
  font-size: var(--fs-small);
  font-weight: 400;
}

/* FR-MYPAGE-01.33: 「{회사명} 지원 판정 결과」 16 Bold --ink */
.qualification__who {
  color: var(--ink);
  font-size: 16px;
  font-weight: 700;
}

/* FR-BID-03.21 2번: 판정 상자 바탕 · 판정 글자를 판정 색으로 */
.qualification__box--ok {
  background: var(--ok-bg);
}

.qualification__box--ok .qualification__overall {
  color: var(--ok-fg);
}

.qualification__box--warn {
  background: var(--warn-bg);
}

.qualification__box--warn .qualification__overall {
  color: var(--warn-fg);
}

.qualification__box--danger {
  background: var(--danger-soft);
}

.qualification__box--danger .qualification__overall {
  color: var(--danger);
}

.qualification__total {
  margin-top: 14px;
  color: var(--ink-soft);
  font-size: 16px;
}

.qualification__overall {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-top: 4px;
  font-size: 26px;
  font-weight: 700;
  line-height: 1.4;
}

/* 채운 원: 원은 판정 색으로 채우고 안쪽 표시는 흰 선 */
.qualification__overall :deep(circle) {
  fill: currentColor;
}

.qualification__overall :deep(path) {
  stroke: var(--white);
}

/* FR-MYPAGE-01.33: 흰 바탕 개수 배지. 좁은 상자의 크기는 아래 @container (안쪽 280px에 두 자리 수 3개가 한 줄) */
.qualification__counts {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 14px;
  padding: 0;
  list-style: none;
}

.qualification__count {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  height: 32px;
  padding: 0 10px;
  border-radius: var(--radius-sm);
  background: var(--white);
  font-size: 16px;
  font-weight: 700;
  white-space: nowrap;
}

.qualification__count--ok {
  color: var(--ok-fg);
}

.qualification__count--warn {
  color: var(--warn-fg);
}

.qualification__count--danger {
  color: var(--danger);
}

.qualification__count--zero {
  color: var(--sub);
  font-weight: 400;
}

/* 「로그인하러 가기 →」 · 「회사(내) 프로필 확인하기 →」: 테두리 · 바탕 없는 글자 링크 (FR-BID-01.66 4차-2, 6번 · 3차-4 · 3차-5의 흰 바탕 버튼을 바꿈).
   누르는 높이 40은 그대로. 5차-2: 상자 오른쪽 아래. 글자 줄(24) 아래 끝이 상자 안쪽 여백에 닿게 누르는 영역의 남는 8을 여백 쪽으로 내보낸다 */
.qualification__go {
  display: inline-flex;
  align-items: center;
  align-self: end;
  gap: 4px;
  min-height: 40px;
  margin-top: auto;
  margin-bottom: -8px;
  color: var(--ink);
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 700;
  text-decoration: none;
}

.qualification__go:hover {
  text-decoration: underline;
  text-underline-offset: 4px;
}

.qualification__go:focus-visible {
  border-radius: var(--radius-sm);
  outline: 2px solid var(--accent-deep);
  outline-offset: 2px;
}

/* FR-BID-01.75: 프로필 링크는 배지와 같은 줄 오른쪽 끝, 높이도 배지와 같은 32 (「로그인하러 가기」는 위 모양 그대로) */
.qualification__profile-btn {
  align-self: center;
  min-height: 32px;
  margin: 14px 0 0;
}

/* 상자 안쪽이 좁으면 글자를 조금 줄여 배지와 링크를 한 줄로 */
@container (max-width: 520px) {
  .qualification__counts {
    gap: 4px;
  }

  .qualification__count {
    gap: 3px;
    padding: 0 8px;
    font-size: 15px;
  }

  .qualification__profile-btn {
    font-size: 15px;
  }
}

@container (max-width: 467.98px) {
  .qualification__count {
    gap: 2px;
    padding: 0 6px;
    font-size: 14px;
  }
}

/* 430 미만은 링크가 다음 줄로 내려가므로 15px 그대로 */
@container (min-width: 430px) and (max-width: 467.98px) {
  .qualification__profile-btn {
    font-size: 14px;
  }
}

/* 430 미만: 배지 아래 줄 오른쪽 끝에 링크 혼자. 누르는 높이 40이고 더한 8은 위아래 여백에서 4씩 빼 글자 자리와 상자 높이는 같다 */
@container (max-width: 429.98px) {
  .qualification__counts,
  .qualification__profile-btn {
    grid-column: 1 / -1;
  }

  .qualification__profile-btn {
    justify-self: end;
    min-height: 40px;
    margin: 10px 0 -4px;
  }
}

/* 12~16px 안내 글(AI 오류 · 설명 안내): 2px 크게 */
.qualification__body-text {
  font-size: calc(var(--fs-small) + 2px);
}

.qualification__note {
  font-size: var(--fs-meta);
}

.qualification__canceled {
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  background: var(--warn-bg);
}

/* FR-BID-06.12: 줄 목록. 줄 바탕은 없다(흰 바탕, FR-BID-03.21 2번). 판정은 칩 색으로만 */
/* FR-BID-03.20 1번(배포 검수 41): 머리줄은 회색 바탕 · 진한 글자 · 아래 진한 선, 칸 사이 세로선, 줄 사이 선을 한 단계 진하게.
   본문 글자는 상세 공통 14px (47) */
.qualification__table {
  width: 100%;
  border-collapse: collapse;
  border-top: 1px solid var(--line);
  font-size: calc(var(--fs-small) + 2px);
  line-height: 1.65;
  letter-spacing: 0;
  table-layout: fixed;
}

.qualification__table :is(th, td) {
  padding: 14px 12px;
  border-bottom: 1px solid var(--border);
  text-align: left;
  vertical-align: top;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.qualification__table thead :is(th, td) {
  padding-block: 10px;
  border-bottom: 1px solid var(--ink);
  background: var(--bg);
  color: var(--ink);
  font-size: calc(var(--fs-meta) + 2px);
  font-weight: 700;
}

.qualification__table :is(th, td) + :is(th, td) {
  border-left: 1px solid var(--line);
}

.qualification__col-name {
  width: 18%;
}

/* FR-PLAN-06.5 체크 칸 (06.6과 같은 52px 칸, 검정 채움) */
.qualification__col-pick {
  width: 52px;
}

.qualification__table :is(th, td).qualification__pick {
  padding-inline: 0;
  text-align: center;
}

/* FR-BID-03.21 5번: 머리 칸 「담기」는 작은 글자 --sub */
.qualification__table thead th.qualification__pick {
  color: var(--sub);
  font-size: calc(var(--fs-chip) + 2px);
  font-weight: 500;
}

.qualification__check {
  width: 18px;
  height: 18px;
  margin-top: 4px;
  accent-color: var(--accent-strong);
  cursor: pointer;
}

.qualification__check:disabled {
  cursor: not-allowed;
}

/* FR-BID-03.25: 이미 담긴 줄은 체크 칸 자리에 작은 회색 「이미 담김」 + 체크 아이콘. 한 줄이 들어가게 열만 넓힌다 */
.qualification__col-pick--taken {
  width: 92px;
}

.qualification__taken {
  display: inline-flex;
  gap: 2px;
  align-items: center;
  margin-top: 3px;
  color: var(--sub);
  font-size: var(--fs-chip);
  line-height: 1.3;
  white-space: nowrap;
}

.qualification__pick-bar {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.qualification__pick-bar:empty {
  display: none;
}

.qualification__pick-status {
  text-align: right;
}

.qualification__pick-status :deep(.pick-status__result) {
  justify-content: flex-end;
}

.qualification__watch-note {
  margin: 0;
  color: var(--sub);
  font-size: calc(var(--fs-small) + 2px);
}

.qualification__col-company {
  width: 24%;
}

/* FR-BID-01.66 9번: 「확인 필요」 칩 + 좌우 여백이 들어가는 폭 */
.qualification__col-status {
  width: 128px;
}

.qualification__col-pages {
  width: 72px;
}

.qualification__col-action {
  width: 140px;
}

.qualification__pending-text {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  color: var(--sub);
}

/* FR-BID-03.21 1번: 판정 칩은 테두리 없이 바탕 + 글자 색, 모서리 4 (UiChip 톤 모양은 그대로) */
.qualification__status .qualification__verdict {
  border-color: transparent;
  border-radius: var(--radius-sm);
}

.qualification__status .qualification__verdict--ok {
  background: var(--ok-bg);
  color: var(--ok-fg);
}

.qualification__status .qualification__verdict--warn {
  background: var(--warn-bg);
  color: var(--warn-fg);
}

.qualification__status .qualification__verdict--danger {
  background: var(--danger-soft);
  color: var(--danger);
}

.qualification__table .qualification__action {
  text-align: right;
}

/* 흰 바탕 · 회색 테두리 보조 버튼 (시안 「버튼/프로필 채우기」) */
.qualification__fill {
  display: inline-flex;
  align-items: center;
  height: 34px;
  padding: 0 12px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--ink);
  font-size: calc(var(--fs-meta) + 2px);
  font-weight: 700;
  white-space: nowrap;
  text-decoration: none;
}

.qualification__fill:hover,
.qualification__fill:focus-visible {
  border-color: var(--accent-strong);
}

.qualification__item {
  font-weight: 700;
}

.qualification__name,
.qualification__source {
  display: block;
}

.qualification__source {
  margin-top: 2px;
  color: var(--sub);
  font-size: calc(var(--fs-meta) + 2px);
  font-weight: 400;
}

.qualification__who--pending {
  visibility: hidden;
}

.qualification__company-label {
  display: none;
  color: var(--sub);
  font-weight: 700;
}

.qualification__status {
  min-width: 96px;
  white-space: nowrap;
}

/* FR-BID-01.66 9번: 「판정」 머리글과 칩은 칸 가운데 */
.qualification__table :is(th, td).qualification__status-head,
.qualification__table :is(th, td).qualification__status {
  text-align: center;
}

/* 높이는 표의 한 줄(line-height 1.65)이라 칩의 세로 가운데가 옆 칸 첫 줄 가운데와 같다 */
.qualification__verdict-line {
  display: flex;
  align-items: center;
  justify-content: center;
  height: 1.65em;
}

.qualification__lead {
  margin: 0 0 6px;
}

.qualification__method {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px 10px;
  padding: 6px 0;
}

.qualification__method + .qualification__method {
  border-top: 1px dashed var(--line);
}

.qualification__method-name {
  flex: 0 0 auto;
  color: var(--accent-strong);
  font-size: calc(var(--fs-meta) + 2px);
  font-weight: 700;
}

.qualification__chips {
  display: flex;
  flex: 1 1 0;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

/* FR-BID-01.66 8번: 긴 면허 이름 칩은 칸 폭 안에서 줄바꿈 (UiChip은 한 줄 고정이라 이 구역에서만 푼다) */
.qualification__chips :deep(.ui-chip) {
  flex: 0 1 auto;
  max-width: 100%;
  min-width: 0;
  white-space: normal;
  overflow-wrap: anywhere;
}

.qualification__more {
  padding: 0 8px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  /* 작은 청록 글자 링크는 흰 바탕 대비 4.5 이상인 --accent-deep (5.85, FR-MYPAGE-01.19) */
  color: var(--accent-deep);
  font-size: calc(var(--fs-chip) + 2px);
  font-weight: 700;
}

/* 960 미만: 줄마다 항목 · 공고 조건 · 우리 회사를 위아래로, 판정 칩은 오른쪽 */
@media (max-width: 959.98px) {
  .qualification__table,
  .qualification__table tbody {
    display: block;
  }

  .qualification__table colgroup {
    display: none;
  }

  .qualification__table thead {
    position: absolute;
    width: 1px;
    height: 1px;
    overflow: hidden;
    clip-path: inset(50%);
  }

  .qualification__row {
    display: grid;
    grid-template-areas:
      'item status'
      'requirement requirement'
      'company company'
      'pages action';
    grid-template-columns: minmax(0, 1fr) auto;
    column-gap: 12px;
    padding: 14px 0;
    border-bottom: 1px solid var(--border);
  }

  .qualification__table .qualification__row > :is(th, td) {
    padding: 0;
    border: 0;
  }

  /* 960 미만은 머리줄이 숨으므로 칸마다 이름(공고 조건 · 우리 회사)을 위에 작게 붙이고 점선으로 나눈다 */
  .qualification__table .qualification__row > .qualification__requirement,
  .qualification__table .qualification__row > .qualification__company {
    padding-top: 8px;
    border-top: 1px dashed var(--border);
  }

  /* 머리줄은 낭독기에 그대로 읽히므로 이 글자는 읽지 않게 대체 글자를 비운다 (지원 안 하는 브라우저는 윗줄) */
  .qualification__requirement::before {
    content: '공고 조건';
    content: '공고 조건' / '';
    display: block;
    margin-bottom: 2px;
    color: var(--sub);
    font-size: calc(var(--fs-meta) + 2px);
    font-weight: 700;
  }

  .qualification__item {
    grid-area: item;
  }

  /* FR-BID-03.22 10번: 카드로 쌓일 때 큰 분류 이름(면허 · 기업 규모 · 직접생산 여부 …)은 Bold · 2px 더 크게 */
  .qualification__name {
    font-size: calc(var(--fs-small) + 4px);
    font-weight: 700;
  }

  .qualification__status {
    grid-area: status;
    min-width: 0;
  }

  /* 쌓인 모양에서는 옆 칸이 2px 더 큰 항목 이름이라 그 첫 줄 높이에 맞춘다 (FR-BID-01.66 9번) */
  .qualification__verdict-line {
    height: calc((var(--fs-small) + 4px) * 1.65);
  }

  .qualification__requirement {
    grid-area: requirement;
    margin-top: 10px;
  }

  .qualification__company {
    grid-area: company;
    margin-top: 8px;
  }

  .qualification__company-label {
    display: block;
    margin-bottom: 2px;
    font-size: calc(var(--fs-meta) + 2px);
  }

  .qualification__colon {
    display: none;
  }

  .qualification__pending {
    grid-area: requirement;
    margin-top: 6px;
  }

  .qualification__table .qualification__row--pending > .qualification__pick {
    display: none;
  }

  .qualification__pages {
    grid-area: pages;
    margin-top: 4px;
    color: var(--sub);
  }

  .qualification__pages::before {
    content: '근거 ';
  }

  .qualification__table .qualification__action {
    grid-area: action;
    margin-top: 6px;
  }

  /* FR-PLAN-06.5: 체크 칸은 줄 왼쪽 위에 */
  .qualification__row--pick {
    position: relative;
    padding-left: 30px;
  }

  .qualification__table .qualification__row--pick > .qualification__pick {
    position: absolute;
    top: 14px;
    left: 0;
  }

  /* FR-BID-03.25: 이미 담긴 줄은 「이미 담김」을 줄 맨 위 한 줄로 (아이콘은 다른 줄 체크 칸 자리에) */
  .qualification__row--taken {
    grid-template-areas:
      'pick pick'
      'item status'
      'requirement requirement'
      'company company'
      'pages action';
  }

  .qualification__table .qualification__row--taken > .qualification__pick {
    position: static;
    grid-area: pick;
    margin: 0 0 6px -30px;
    text-align: left;
  }

  .qualification__row--taken .qualification__taken {
    margin-top: 0;
  }
}

/* 600 미만: 배지와 프로필 링크 사이 6 */
@media (max-width: 599.98px) {
  .qualification__box--summary {
    column-gap: 6px;
  }
}

/* 이 구역의 공용 부품(칩 · 버튼) 글자도 2px 키운다 */
.qualification :deep(.ui-chip) {
  font-size: calc(var(--fs-chip) + 2px);
}

.qualification :deep(.ui-btn) {
  font-size: calc(var(--fs-small) + 2px);
}
</style>
