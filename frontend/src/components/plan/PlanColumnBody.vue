<script setup>
import PlanCard from '@/components/plan/PlanCard.vue'

// FR-PLAN-01.13: 보드 목록 판의 내용. 줄이 없으면 「이 단계에 공고가 없습니다」, 아니면 줄 목록.
// 줄의 open(메모)·move·give-up은 그대로 다시 올린다 (부모가 대화상자·API·확인 창을 맡는다).
defineProps({
  cards: { type: Array, required: true },
  now: { type: Date, required: true },
  messages: { type: Object, required: true },
})

const emit = defineEmits(['open', 'move', 'give-up'])
</script>

<template>
  <p v-if="cards.length === 0" class="plan-empty" data-testid="plan-empty">
    이 단계에 공고가 없습니다
  </p>
  <div v-else>
    <PlanCard
      v-for="card in cards"
      :key="card.watchId"
      :card="card"
      :now="now"
      :message="messages[card.watchId] ?? ''"
      @open="(target) => emit('open', target)"
      @move="(target, to) => emit('move', target, to)"
      @give-up="(target) => emit('give-up', target)"
    />
  </div>
</template>

<style scoped>
.plan-empty {
  padding: 48px 24px;
  color: var(--sub);
  font-size: var(--fs-body);
  text-align: center;
}
</style>
