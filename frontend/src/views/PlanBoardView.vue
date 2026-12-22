<script setup>
import { computed, nextTick, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import ConfirmDialog from '@/components/ConfirmDialog.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PlanCardDialog from '@/components/plan/PlanCardDialog.vue'
import PlanColumnBody from '@/components/plan/PlanColumnBody.vue'
import { usePlanBoard } from '@/composables/usePlanBoard'
import { useSectionCollectedAt } from '@/composables/useSectionCollectedAt'
import { PLAN_STAGES as STAGES } from '@/utils/planStages'
import { Check } from '@lucide/vue'

// 입찰 진행 보드 화면. FR-PLAN-01.13(3차 시안 C-1): 5칸 칸반과 끌어 옮기기를 없애고, 탭(전체 · 사전규격 · 공고 · 준비 · 투찰 · 결과) + 흰 목록 판이다.
// FR-MYPAGE-01.30: 탭은 칩 모양이고 단계 칩 5개는 뒤로 갈수록 청록이 짙다. 고른 칩은 굵은 글자 + ✓ + 바깥 고리.
// 줄의 「진행 단계」 드롭다운(move)은 옮기기 API로, 「⋯ → 메모」(open)는 카드 대화상자(FR-PLAN-02.8)로, 「⋯ → 포기」(give-up)는 확인 창 하나를 거쳐 giveUp으로 간다 (FR-PLAN-01.11).
const route = useRoute()
const router = useRouter()
const {
  loading,
  error,
  items,
  collectedAt,
  now,
  messages,
  givingUp,
  load,
  retry,
  move,
  giveUp,
  setChecklistCount,
  addChecklistDone,
  addChecklistTotal,
} = usePlanBoard()
// 수집 시각은 LNB 아래 기준 시각 상자로 보낸다 (FR-MYPAGE-01.11)
useSectionCollectedAt(() => collectedAt.value)

// 로딩 스켈레톤: 칸마다 카드 틀 몇 장 (PC 5칸 틀)
const SKELETON_ROWS = 4

load()

const ready = computed(() => !loading.value && !error.value)
const isEmpty = computed(() => ready.value && items.value.length === 0)
const showBoard = computed(() => ready.value && items.value.length > 0)

// 탭 (FR-PLAN-01.13): 처음은 「전체」. 고른 탭은 주소 ?stage=(단계 값)에 남긴다. 알 수 없는 값은 「전체」다.
const ALL = 'ALL'
// tone은 칩 색 클래스다. 「전체」는 단계가 아니라 흰 칩이고, 단계는 순서대로 --step-1 ~ 5다.
const tabs = computed(() => [
  { key: ALL, label: '전체', tone: 'all', count: items.value.length },
  ...STAGES.map((stage, index) => ({
    key: stage.value,
    label: stage.title,
    tone: `step-${index + 1}`,
    count: items.value.filter((card) => card.stage === stage.value).length,
  })),
])
const selectedKey = computed(() => {
  const stage = route.query.stage
  return STAGES.some((s) => s.value === stage) ? stage : ALL
})
// 줄 순서는 서버가 준 그대로다 (다시 정렬하지 않는다)
const visibleCards = computed(() =>
  selectedKey.value === ALL
    ? items.value
    : items.value.filter((card) => card.stage === selectedKey.value),
)

function selectTab(key) {
  if (key === selectedKey.value) return
  const query = { ...route.query }
  if (key === ALL) delete query.stage
  else query.stage = key
  router.replace({ query })
}

// ←→: 초점만 옮긴다 (끝에서 처음으로 돈다). 고르는 것은 Enter · Space · 누르기 (버튼 기본 동작)
const tabRefs = ref([])
async function onTabKeydown(event, index) {
  const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key]
  if (!step) return
  event.preventDefault()
  const next = (index + step + tabs.value.length) % tabs.value.length
  await nextTick()
  tabRefs.value[next]?.focus()
}

// 단계 옮기기 안내 (FR-PLAN-01.13): 옮기기에 성공하면 화면 아래에 5초쯤 「투찰로 옮겼습니다 · 되돌리기」를 보인다.
// 「되돌리기」는 같은 API로 이전 단계로 옮기고, 성공하면 안내를 닫는다. 안내는 한 번에 하나다.
// 되돌리기가 실패하면 같은 안내 띠를 「되돌리지 못했습니다 · 다시 시도」로 바꿔 다시 띄운다.
// 고른 탭에서 그 줄이 빠져 줄 안 문구가 안 보여도 알 수 있게 (12/17 예진 결정)
const NOTICE_MS = 5000
const notice = ref(null) // { id, watchId, from, text, action }
const noticeOpen = ref(false)
let noticeSeq = 0

const stageTitle = (value) => STAGES.find((s) => s.value === value)?.title ?? value

// 「로」 · 「으로」: 마지막 글자가 받침이 없거나 ㄹ 받침이면 「로」
function withRo(word) {
  const code = word.charCodeAt(word.length - 1) - 0xac00
  const finalConsonant = code >= 0 && code <= 11171 ? code % 28 : 0
  return `${word}${finalConsonant === 0 || finalConsonant === 8 ? '로' : '으로'}`
}

async function moveCard(card, stage) {
  const result = await move(card, stage)
  if (!result?.ok) return
  noticeSeq += 1
  notice.value = {
    id: noticeSeq,
    watchId: card.watchId,
    from: result.from,
    text: `${withRo(stageTitle(stage))} 옮겼습니다`,
    action: '되돌리기',
  }
  noticeOpen.value = true
}

async function undoMove() {
  const target = notice.value
  if (!target) return
  const result = await move({ watchId: target.watchId }, target.from)
  if (!result) return
  if (result.ok) {
    noticeOpen.value = false
    return
  }
  noticeSeq += 1
  notice.value = { ...target, id: noticeSeq, text: '되돌리지 못했습니다', action: '다시 시도' }
  noticeOpen.value = true
}

// 카드 대화상자 (FR-PLAN-02.8). 연 카드는 watchId로 보드 items의 최신 카드를 다시 찾아 머리 진행률이 n/m과 같이 바뀐다.
const dialogOpen = ref(false)
const giveUpMessage = ref('') // 대화상자에서 한 포기가 실패했을 때 대화상자 안 문구
const openedWatchId = ref(null)
const openedCard = computed(
  () => items.value.find((card) => card.watchId === openedWatchId.value) ?? null,
)

function openCard(card) {
  giveUpMessage.value = ''
  openedWatchId.value = card.watchId
  dialogOpen.value = true
}

// 포기 (FR-PLAN-01.11). 확인 창 하나를 두 곳(줄 메뉴·대화상자)이 같이 쓴다. 어디서 눌렀는지(fromDialog)에 따라 실패 문구 자리가 다르다.
const confirmOpen = ref(false)
const giveUpTarget = ref(null)
let giveUpFromDialog = false

function askGiveUp(card, fromDialog) {
  giveUpTarget.value = card
  giveUpFromDialog = fromDialog
  confirmOpen.value = true
}

// 「포기」: 확인 창을 먼저 닫고 요청한다. 성공하면 카드가 빠지고(대화상자도 닫힌다), 실패하면 누른 자리에 문구를 둔다 (대화상자를 그사이 닫았으면 줄 안).
async function confirmGiveUp() {
  const card = giveUpTarget.value
  const fromDialog = giveUpFromDialog
  confirmOpen.value = false
  giveUpTarget.value = null
  if (!card) return
  if (fromDialog) giveUpMessage.value = ''
  const result = await giveUp(card)
  if (!result || result.ok) return // 성공이면 카드가 빠지며 그 카드의 대화상자는 openedCard가 null이 돼 저절로 닫힌다
  if (fromDialog && dialogOpen.value && openedWatchId.value === card.watchId) {
    giveUpMessage.value = result.message
  } else {
    messages.value[card.watchId] = result.message
  }
}
</script>

<template>
  <div class="plan-board">
    <div class="mb-4">
      <h1 class="plan-board__title mb-1">입찰 진행 보드</h1>
      <p class="text-body-2 text-medium-emphasis" data-testid="board-subtitle">
        찜한 공고를 단계별로 나눠 준비합니다
      </p>
    </div>

    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <template v-if="loading">
      <div role="status">
        <span class="d-sr-only">보드를 불러오는 중입니다</span>
      </div>
      <!-- 뼈대도 탭 + 목록 판 모양을 따른다 (FR-PLAN-01.13 6번, 12/17 예진) -->
      <div class="plan-skel" aria-hidden="true" data-testid="board-skeleton">
        <div class="plan-tabs">
          <span
            v-for="(tab, index) in tabs"
            :key="tab.key"
            class="plan-tabs__tab plan-skel__tab"
            :class="[`plan-tabs__tab--${tab.tone}`, { 'plan-tabs__tab--on': index === 0 }]"
          />
        </div>
        <div class="plan-panel">
          <div
            v-for="n in SKELETON_ROWS"
            :key="n"
            class="plan-skel__row"
            data-testid="board-skeleton-row"
          >
            <div class="plan-skel__main">
              <span class="plan-skel__bone plan-skel__title" />
              <span class="plan-skel__bone plan-skel__meta" />
            </div>
            <div class="plan-skel__progress">
              <span class="plan-skel__bone plan-skel__label" />
              <span class="plan-skel__bone plan-skel__bar" />
            </div>
            <span class="plan-skel__bone plan-skel__select" />
          </div>
        </div>
      </div>
    </template>

    <RetryNotice v-else-if="error" message="보드를 불러오지 못했습니다" @retry="retry" />

    <div v-else-if="isEmpty" class="text-center py-8">
      <p class="text-body-1 mb-2">아직 찜한 공고가 없습니다</p>
      <p class="text-body-2 text-medium-emphasis mb-4">공고를 찜하면 보드에 카드가 생깁니다</p>
      <v-btn color="grey-darken-4" to="/bids">공고 검색으로</v-btn>
    </div>

    <!-- 단계 칩 탭 + 흰 목록 판 (FR-MYPAGE-01.30) -->
    <template v-else-if="showBoard">
      <div class="plan-tabs" role="tablist" aria-label="진행 단계">
        <button
          v-for="(tab, index) in tabs"
          :id="`plan-tab-${tab.key}`"
          :key="tab.key"
          ref="tabRefs"
          type="button"
          role="tab"
          class="plan-tabs__tab"
          :class="[
            `plan-tabs__tab--${tab.tone}`,
            { 'plan-tabs__tab--on': tab.key === selectedKey },
          ]"
          :aria-selected="tab.key === selectedKey ? 'true' : 'false'"
          aria-controls="plan-panel"
          :tabindex="tab.key === selectedKey ? 0 : -1"
          :data-testid="`plan-tab-${tab.key}`"
          @click="selectTab(tab.key)"
          @keydown="onTabKeydown($event, index)"
        >
          <v-icon v-if="tab.key === selectedKey" :icon="Check" size="16" aria-hidden="true" />
          {{ tab.label }}
          <span class="plan-tabs__count ui-num">{{ tab.count }}</span>
        </button>
      </div>
      <div
        id="plan-panel"
        class="plan-panel"
        role="tabpanel"
        :aria-labelledby="`plan-tab-${selectedKey}`"
        data-testid="plan-panel"
      >
        <PlanColumnBody
          :cards="visibleCards"
          :now="now"
          :messages="messages"
          @open="openCard"
          @move="moveCard"
          @give-up="askGiveUp($event, false)"
        />
      </div>
    </template>

    <PlanCardDialog
      :model-value="dialogOpen && openedCard !== null"
      :card="openedCard"
      :now="now"
      :giving-up="openedCard !== null && givingUp.has(openedCard.watchId)"
      :give-up-message="giveUpMessage"
      @update:model-value="dialogOpen = $event"
      @give-up="askGiveUp($event, true)"
      @counts="setChecklistCount"
      @done-change="addChecklistDone"
      @total-change="addChecklistTotal"
    />

    <ConfirmDialog
      v-model="confirmOpen"
      title="보드에서 빼시겠습니까?"
      message="보드에서 뺍니다. 찜한 공고에서 되돌릴 수 있습니다"
      confirm-text="포기"
      cancel-text="취소"
      @confirm="confirmGiveUp"
    />

    <!-- 단계 옮기기 안내 (FR-PLAN-01.13): 5초쯤 뜨고, 새 안내가 오면 새로 센다 -->
    <v-snackbar
      v-if="notice"
      :key="notice.id"
      v-model="noticeOpen"
      :timeout="NOTICE_MS"
      location="bottom"
      data-testid="move-notice"
    >
      {{ notice.text }}
      <template #actions>
        <v-btn variant="text" data-testid="move-undo" @click="undoMove">{{ notice.action }}</v-btn>
      </template>
    </v-snackbar>
  </div>
</template>

<style scoped>
.plan-board__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

/* 로딩 스켈레톤용 5칸 틀 (로딩은 지금 그대로, FR-PLAN-01.13) */
/* 로딩 뼈대: 줄(PlanCard)과 같은 칸 나눔. 장식이라 움직임은 없다 */
.plan-skel__row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 150px 140px;
  align-items: center;
  gap: 12px 40px;
  padding: 20px 24px;
  border-bottom: 1px solid var(--line);
}

.plan-skel__row:last-child {
  border-bottom: 0;
}

.plan-skel__main,
.plan-skel__progress {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.plan-skel__bone {
  display: block;
  border-radius: 4px;
  background: var(--line);
}

.plan-skel__title {
  width: 70%;
  height: 18px;
}

.plan-skel__meta {
  width: 45%;
  height: 12px;
}

.plan-skel__label {
  width: 90px;
  height: 12px;
}

.plan-skel__bar {
  width: 150px;
  height: 6px;
  border-radius: 999px;
}

.plan-skel__select {
  width: 140px;
  height: 40px;
  border-radius: var(--radius-md);
}

@media (max-width: 599.98px) {
  .plan-skel__row {
    grid-template-columns: minmax(0, 1fr);
  }

  .plan-skel__select {
    width: 100%;
  }
}

/* FR-MYPAGE-01.30 단계 칩. 안쪽 여백 8px은 고른 칩의 고리와 초점 선이 overflow에 잘리지 않을 자리다.
   바깥으로는 4px만 당겨, 고리(4px)의 왼쪽 끝이 아래 판의 왼쪽 끝과 맞는다 */
.plan-tabs {
  display: flex;
  gap: 8px;
  margin: -8px -4px 4px;
  padding: 8px;
  overflow-x: auto;
}

.plan-tabs__tab {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  gap: 5px;
  box-sizing: border-box;
  height: 40px;
  padding: 0 14px;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  font-size: var(--fs-meta);
  font-weight: 500;
  white-space: nowrap;
}

.plan-skel__tab {
  width: 72px;
}

.plan-tabs__tab--all {
  border-color: var(--border);
  background: var(--white);
  color: var(--ink);
}

.plan-tabs__tab--step-1 {
  background: var(--step-1-bg);
  color: var(--step-1-fg);
}

.plan-tabs__tab--step-2 {
  background: var(--step-2-bg);
  color: var(--step-2-fg);
}

.plan-tabs__tab--step-3 {
  background: var(--step-3-bg);
  color: var(--step-3-fg);
}

.plan-tabs__tab--step-4 {
  background: var(--step-4-bg);
  color: var(--step-4-fg);
}

.plan-tabs__tab--step-5 {
  background: var(--step-5-bg);
  color: var(--step-5-fg);
}

/* 고른 칩: 색은 그대로 두고 굵은 글자 + ✓ + 바깥 고리 */
.plan-tabs__tab--on {
  box-shadow:
    0 0 0 2px var(--white),
    0 0 0 4px var(--accent-deep);
  font-weight: 700;
}

/* 좁은 화면: 옆으로 넘기지 않고 3개씩 두 줄 (2차). 안쪽을 줄이고, ✓나 세 자리 수로 내용이 안 들어갈 때만 그 열이 넓어진다 */
@media (max-width: 599.98px) {
  .plan-tabs {
    display: grid;
    grid-template-columns: repeat(3, minmax(min-content, 1fr));
    overflow: visible;
  }

  .plan-tabs__tab {
    gap: 3px;
    padding: 0 4px;
  }

  .plan-skel__tab {
    width: auto;
  }
}

/* 키보드 초점: 고리 밖에 한 칸 띄운 검은 선 */
.plan-tabs__tab:focus-visible {
  outline: 2px solid var(--ink);
  outline-offset: 6px;
}

.plan-panel {
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: var(--shadow-card);
}
</style>
