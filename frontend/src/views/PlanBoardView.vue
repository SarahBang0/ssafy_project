<script setup>
import { computed, ref } from 'vue'
import { useDisplay } from 'vuetify'

import ConfirmDialog from '@/components/ConfirmDialog.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PlanCardDialog from '@/components/plan/PlanCardDialog.vue'
import PlanColumnBody from '@/components/plan/PlanColumnBody.vue'
import { usePlanBoard } from '@/composables/usePlanBoard'
import { formatCollectedAt } from '@/utils/dateText'
import { PLAN_STAGES as STAGES } from '@/utils/planStages'

// 입찰 진행 보드 화면 (FR-PLAN-01.9). 응답 items를 stage로 나눠 PC는 5칸, 360은 단계 탭 한 칸씩 보인다.
// 카드의 move(「…」 메뉴·360 선택)와 PC 끌어다 놓기는 같은 move 함수로 간다 (FR-PLAN-01.10). 카드의 open은 카드 대화상자를 연다 (FR-PLAN-02.8). give-up(카드 「…」 메뉴·대화상자 「포기」)은 확인 창 하나를 거쳐 giveUp으로 간다 (FR-PLAN-01.11).
const { mdAndUp } = useDisplay()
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

// 로딩 스켈레톤: 칸마다 카드 틀 몇 장 (PC 5칸 틀)
const SKELETON_CARDS = [2, 2, 2, 1, 1]

// 360 처음 탭은 「준비」. 주소(쿼리)는 쓰지 않아서 새로고침하면 다시 「준비」다.
const selectedStage = ref('PREP')

load()

const ready = computed(() => !loading.value && !error.value)
const isEmpty = computed(() => ready.value && items.value.length === 0)
const showBoard = computed(() => ready.value && items.value.length > 0)
const collectedText = computed(() => formatCollectedAt(collectedAt.value))

// 칸 안 순서는 서버가 준 그대로다 (다시 정렬하지 않는다)
const columns = computed(() =>
  STAGES.map((stage) => ({
    ...stage,
    cards: items.value.filter((card) => card.stage === stage.value),
  })),
)

// PC 끌어다 놓기: 끌고 있는 카드와, 포인터가 올라간 칸(테두리를 보인다)
const dragged = ref(null)
const overStage = ref(null)

function dragStart(card) {
  dragged.value = card
}

function dragEnd() {
  dragged.value = null
  overStage.value = null
}

function dragOver(event, stage) {
  if (!dragged.value) return
  event.preventDefault()
  overStage.value = stage
}

function dragLeave(event, stage) {
  // 칸 안의 자식으로 옮겨 간 것이면 아직 칸 위다
  if (event.currentTarget.contains(event.relatedTarget)) return
  if (overStage.value === stage) overStage.value = null
}

function drop(event, stage) {
  if (!dragged.value) return
  event.preventDefault()
  const card = dragged.value
  dragEnd()
  move(card, stage)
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

// 포기 (FR-PLAN-01.11). 확인 창 하나를 두 곳(카드 메뉴·대화상자)이 같이 쓴다. 어디서 눌렀는지(fromDialog)에 따라 실패 문구 자리가 다르다.
const confirmOpen = ref(false)
const giveUpTarget = ref(null)
let giveUpFromDialog = false

function askGiveUp(card, fromDialog) {
  giveUpTarget.value = card
  giveUpFromDialog = fromDialog
  confirmOpen.value = true
}

// 「포기」: 확인 창을 먼저 닫고 요청한다. 성공하면 카드가 빠지고(대화상자도 닫힌다), 실패하면 누른 자리에 문구를 둔다 (대화상자를 그사이 닫았으면 카드 안).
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

const selectedColumn = computed(() => columns.value.find((c) => c.value === selectedStage.value))

// PC 단계 탭 (FR-MYPAGE-01.8): 누른 단계 칸이 보이게 옆으로 넘긴다. 칸 순서는 columns 순서다.
const boardGrid = ref(null)
const jumpStage = ref(null)
function jumpTo(stage) {
  jumpStage.value = stage
  const index = columns.value.findIndex((c) => c.value === stage)
  const column = boardGrid.value?.children?.[index]
  column?.scrollIntoView?.({ behavior: 'smooth', block: 'nearest', inline: 'start' })
}
</script>

<template>
  <div class="plan-board">
    <div class="d-flex flex-wrap align-end justify-space-between ga-2 mb-4">
      <div>
        <h1 class="plan-board__title mb-1">입찰 진행 보드</h1>
        <p class="text-body-2 text-medium-emphasis" data-testid="board-subtitle">
          {{ mdAndUp ? '찜한 공고를 단계별로 옮기며 준비합니다' : '단계 탭을 눌러 한 칸씩 봅니다' }}
        </p>
        <p
          v-if="ready && collectedText"
          class="text-caption text-medium-emphasis"
          data-testid="board-collected"
        >
          {{ collectedText }}
        </p>
      </div>
      <p
        v-if="showBoard && mdAndUp"
        class="text-caption text-medium-emphasis"
        data-testid="board-hint"
      >
        카드를 끌어 다른 칸으로 옮깁니다
      </p>
    </div>

    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <template v-if="loading">
      <div role="status">
        <span class="d-sr-only">보드를 불러오는 중입니다</span>
      </div>
      <div v-if="mdAndUp" class="board-grid" aria-hidden="true" data-testid="board-skeleton">
        <div
          v-for="(count, i) in SKELETON_CARDS"
          :key="i"
          class="bg-grey-lighten-4 rounded-lg pa-3 d-flex flex-column ga-3"
        >
          <v-skeleton-loader boilerplate type="text" color="transparent" />
          <v-card v-for="n in count" :key="n" variant="outlined" rounded="lg" class="pa-3">
            <v-skeleton-loader boilerplate type="chip, heading, text" color="transparent" />
          </v-card>
        </div>
      </div>
      <div v-else class="d-flex flex-column ga-3" aria-hidden="true" data-testid="board-skeleton">
        <v-card v-for="n in 2" :key="n" variant="outlined" rounded="lg" class="pa-3">
          <v-skeleton-loader boilerplate type="chip, heading, text" color="transparent" />
        </v-card>
      </div>
    </template>

    <RetryNotice v-else-if="error" message="보드를 불러오지 못했습니다" @retry="retry" />

    <div v-else-if="isEmpty" class="text-center py-8">
      <p class="text-body-1 mb-2">아직 찜한 공고가 없습니다</p>
      <p class="text-body-2 text-medium-emphasis mb-4">공고를 찜하면 보드에 카드가 생깁니다</p>
      <v-btn color="grey-darken-4" to="/bids">공고 검색으로</v-btn>
    </div>

    <template v-else-if="showBoard && mdAndUp">
      <!-- PC (확정 시안 C3): 단계 탭(이름 + 개수)을 누르면 그 칸으로 옆으로 넘긴다. 칸은 옆으로 넘겨 본다 -->
      <nav class="board-jump mb-3" aria-label="단계로 가기">
        <button
          v-for="column in columns"
          :key="column.value"
          type="button"
          class="board-jump__tab"
          :class="{ 'board-jump__tab--current': jumpStage === column.value }"
          :aria-pressed="jumpStage === column.value ? 'true' : 'false'"
          @click="jumpTo(column.value)"
        >
          {{ column.title }} {{ column.cards.length }}
        </button>
      </nav>
      <!-- PC: 5칸 나란히, 좁으면 옆으로 넘긴다 -->
      <div ref="boardGrid" class="board-grid">
        <section
          v-for="column in columns"
          :key="column.value"
          class="bg-grey-lighten-4 rounded-lg pa-3 border-md"
          :class="
            overStage === column.value ? 'border-primary border-opacity-100' : 'border-opacity-0'
          "
          :data-testid="`board-column-${column.value}`"
          @dragover="dragOver($event, column.value)"
          @dragleave="dragLeave($event, column.value)"
          @drop="drop($event, column.value)"
        >
          <h2 class="text-subtitle-1 font-weight-bold mb-3">
            {{ column.title }}
            <span class="text-body-2 font-weight-regular text-medium-emphasis">
              {{ column.cards.length }}
            </span>
          </h2>
          <PlanColumnBody
            :stage="column.value"
            :cards="column.cards"
            :now="now"
            :messages="messages"
            draggable
            @open="openCard"
            @move="move"
            @give-up="askGiveUp($event, false)"
            @drag-start="dragStart"
            @drag-end="dragEnd"
          />
        </section>
      </div>
    </template>

    <!-- 360: 단계 탭 5개, 한 번에 한 칸 -->
    <template v-else-if="showBoard">
      <v-tabs v-model="selectedStage" grow class="board-tabs mb-4" aria-label="단계">
        <v-tab
          v-for="column in columns"
          :key="column.value"
          :value="column.value"
          :aria-label="`${column.title} ${column.cards.length}건`"
          class="px-0"
        >
          <span class="d-flex flex-column align-center">
            <span class="text-body-2">{{ column.title }}</span>
            <span class="text-caption text-medium-emphasis">{{ column.cards.length }}</span>
          </span>
        </v-tab>
      </v-tabs>
      <PlanColumnBody
        :stage="selectedColumn.value"
        :cards="selectedColumn.cards"
        :now="now"
        :messages="messages"
        @open="openCard"
        @move="move"
        @give-up="askGiveUp($event, false)"
      />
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
      title="보드에서 뺄까요?"
      message="보드에서 뺍니다. 찜한 공고에서 되돌릴 수 있습니다"
      confirm-text="포기"
      cancel-text="취소"
      @confirm="confirmGiveUp"
    />
  </div>
</template>

<style scoped>
.plan-board__title {
  font-size: var(--fs-page-title);
  font-weight: 700;
  color: var(--ink);
}

/* 확정 시안 C3: 칸은 220px 이상, 넘치면 옆으로 넘긴다 */
.board-grid {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: minmax(220px, 1fr);
  gap: 12px;
  overflow-x: auto;
  padding-bottom: 8px;
}

.board-jump {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.board-jump__tab {
  padding: 4px 10px;
  border: 1px solid var(--border);
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--ink);
  font-size: var(--fs-meta);
}

.board-jump__tab--current {
  border-color: var(--ink);
  background: var(--ink);
  color: var(--white);
  font-weight: 700;
}
/* v-tab은 기본 최소 폭 90px이라 5개가 360px를 넘는다. 최소 폭을 풀고 grow로 나눠 가진다 */
.board-tabs :deep(.v-tab.v-tab.v-btn) {
  min-width: 0;
  letter-spacing: normal;
}
</style>
