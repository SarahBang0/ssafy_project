<script setup>
// 팔로워 창 (와이어프레임 D8): 「팔로워 N」 + 스크롤되는 회사 목록. 회사명을 누르면 그 회사 화면으로 간다.
// 목록은 아직 API가 없어 목 데이터다 (api/companyCards.js). 회사 화면에서만 열리므로,
// 가짜 데이터를 끈 배포(utils/mockMode.js)에서는 회사 화면과 함께 열 길이 없다.
import { ref, watch } from 'vue'

import { getFollowers } from '@/api/companyCards'
import CompanyRow from '@/components/follow/CompanyRow.vue'
import UiDialog from '@/components/ui/UiDialog.vue'
import UiMockNote from '@/components/ui/UiMockNote.vue'

const props = defineProps({
  modelValue: { type: Boolean, default: false },
  companyId: { type: Number, required: true },
  count: { type: Number, default: 0 },
})
const emit = defineEmits(['update:modelValue'])

const items = ref(null)

watch(
  () => [props.modelValue, props.companyId],
  async ([open]) => {
    if (!open) return
    items.value = null
    const result = await getFollowers(props.companyId)
    items.value = result.items
  },
  { immediate: true },
)

const close = () => emit('update:modelValue', false)
</script>

<template>
  <UiDialog
    :model-value="modelValue"
    :title="`팔로워 ${count.toLocaleString('ko-KR')}`"
    :max-width="400"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <UiMockNote />
    <ul v-if="items" class="follower-list">
      <li v-for="company in items" :key="company.companyId">
        <CompanyRow :company="company" mock @navigate="close" />
      </li>
    </ul>
  </UiDialog>
</template>

<style scoped>
.follower-list {
  max-height: 336px;
  overflow-y: auto;
  padding: 0 8px 0 0;
  list-style: none;
  scrollbar-width: thin;
}

.follower-list li + li {
  border-top: 1px solid var(--line);
}
</style>
