<script setup>
import { computed, ref } from 'vue'
import { useDisplay } from 'vuetify'

import RetryNotice from '@/components/RetryNotice.vue'
import PlanCardDialog from '@/components/plan/PlanCardDialog.vue'
import PlanColumnBody from '@/components/plan/PlanColumnBody.vue'
import { usePlanBoard } from '@/composables/usePlanBoard'
import { formatCollectedAt } from '@/utils/dateText'
import { PLAN_STAGES as STAGES } from '@/utils/planStages'

// 입찰 과정 보드 화면 (FR-PLAN-01.9). 응답 items를 stage로 나눠 PC는 5칸, 360은 단계 탭 한 칸씩 보인다.
// 카드의 move(「…」 메뉴·360 선택)와 PC 끌어다 놓기는 같은 move 함수로 간다 (FR-PLAN-01.10). 카드의 open은 카드 대화상자를 연다 (FR-PLAN-02.8). give-up은 아직 듣지 않는다 (01.11 포기 몫).
const { mdAndUp } = useDisplay()
const {
  loading,
  error,
  items,
  collectedAt,
  now,
  messages,
  load,
  retry,
  move,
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
const openedWatchId = ref(null)
const openedCard = computed(
  () => items.value.find((card) => card.watchId === openedWatchId.value) ?? null,
)

function openCard(card) {
  openedWatchId.value = card.watchId
  dialogOpen.value = true
}

const selectedColumn = computed(() => columns.value.find((c) => c.value === selectedStage.value))
</script>

<template>
  <v-container class="py-8">
    <div class="d-flex flex-wrap align-end justify-space-between ga-2 mb-6">
      <div>
        <h1 class="text-h5 font-weight-bold mb-1">입찰 과정 보드</h1>
        <p class="text-body-2 text-medium-emphasis" data-testid="board-subtitle">
          {{ mdAndUp ? '찜한 공고를 단계별로 옮기며 준비해요' : '단계 탭을 눌러 한 칸씩 봐요' }}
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
        카드를 끌어 다른 칸으로 옮겨요
      </p>
    </div>

    <!-- 로딩: 읽기 프로그램에는 한 번만 알리고, 스켈레톤은 감춘다 -->
    <template v-if="loading">
      <div role="status">
        <span class="d-sr-only">보드를 불러오는 중이에요</span>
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

    <RetryNotice v-else-if="error" message="보드를 불러오지 못했어요" @retry="retry" />

    <div v-else-if="isEmpty" class="text-center py-8">
      <p class="text-body-1 mb-2">아직 찜한 공고가 없어요</p>
      <p class="text-body-2 text-medium-emphasis mb-4">공고를 찜하면 보드에 카드가 생겨요</p>
      <v-btn color="grey-darken-4" to="/bids">공고 검색으로</v-btn>
    </div>

    <!-- PC: 5칸 나란히 -->
    <div v-else-if="showBoard && mdAndUp" class="board-grid">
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
          @drag-start="dragStart"
          @drag-end="dragEnd"
        />
      </section>
    </div>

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
      />
    </template>

    <PlanCardDialog
      :model-value="dialogOpen && openedCard !== null"
      :card="openedCard"
      :now="now"
      @update:model-value="dialogOpen = $event"
      @counts="setChecklistCount"
      @done-change="addChecklistDone"
      @total-change="addChecklistTotal"
    />
  </v-container>
</template>

<style scoped>
.board-grid {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
}
/* v-tab은 기본 최소 폭 90px이라 5개가 360px를 넘는다. 최소 폭을 풀고 grow로 나눠 가진다 */
.board-tabs :deep(.v-tab.v-tab.v-btn) {
  min-width: 0;
  letter-spacing: normal;
}
</style>
