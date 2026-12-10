<script setup>
import PlanCard from '@/components/plan/PlanCard.vue'

// 보드 한 칸의 내용 (FR-PLAN-01.10 체크리스트 [10]). PC 5칸과 360 탭이 같이 쓴다.
// 결과 칸이 비면 안내 상자, 다른 칸이 비면 「카드가 없어요」, 아니면 카드 목록.
// 카드의 open은 그대로 다시 올린다 (FR-PLAN-02.8: 부모가 카드 대화상자를 연다). give-up도 그대로 올린다 (FR-PLAN-01.11: 부모가 확인 창을 연다).
// draggable이면 카드를 감싼 요소에 끌기를 켜고 시작·끝을 올린다 (PC만).
defineProps({
  stage: { type: String, required: true },
  cards: { type: Array, required: true },
  now: { type: Date, required: true },
  messages: { type: Object, required: true },
  draggable: { type: Boolean, default: false },
})

const emit = defineEmits(['open', 'move', 'give-up', 'drag-start', 'drag-end'])

function dragStart(event, card) {
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    // 파이어폭스는 데이터가 있어야 끌기가 시작된다
    event.dataTransfer.setData('text/plain', String(card.watchId))
  }
  emit('drag-start', card)
}
</script>

<template>
  <div
    v-if="cards.length === 0 && stage === 'RESULT'"
    class="board-result-empty border rounded-lg pa-3 text-body-2 text-medium-emphasis"
  >
    옮겨 두기만 합니다. 낙찰·유찰 같은 결과 입력은 아직 없습니다
  </div>
  <p v-else-if="cards.length === 0" class="text-body-2 text-medium-emphasis">카드가 없습니다</p>
  <div v-else class="d-flex flex-column ga-3">
    <div
      v-for="card in cards"
      :key="card.watchId"
      :draggable="draggable ? 'true' : null"
      data-testid="plan-draggable"
      @dragstart="dragStart($event, card)"
      @dragend="emit('drag-end')"
    >
      <PlanCard
        :card="card"
        :now="now"
        :message="messages[card.watchId] ?? ''"
        @open="(target) => emit('open', target)"
        @move="(target, to) => emit('move', target, to)"
        @give-up="(target) => emit('give-up', target)"
      />
    </div>
  </div>
</template>
