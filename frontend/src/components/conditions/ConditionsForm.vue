<script setup>
// FR-USER-04.9 내 조건 폼. 불러온 조건에서 관심·제외 키워드를 자기 상태로 복사해 두 키워드 칸에 넘긴다.
// 예산·분류·협상 칸(04.10)과 저장(04.11)은 이 폼에 더한다. 지금은 저장 처리가 없다.
import { ref } from 'vue'

import KeywordField from '@/components/conditions/KeywordField.vue'

const props = defineProps({
  // 불러온 조건 (6키 객체)
  conditions: { type: Object, required: true },
})

const includeKeywords = ref([...(props.conditions.includeKeywords ?? [])])
const excludeKeywords = ref([...(props.conditions.excludeKeywords ?? [])])
</script>

<template>
  <v-card variant="outlined" class="pa-6">
    <form novalidate @submit.prevent>
      <KeywordField
        v-model="includeKeywords"
        class="mb-6"
        label="관심 키워드"
        kind="include"
        input-id="conditions-include-keyword"
        :other-list="excludeKeywords"
      />
      <KeywordField
        v-model="excludeKeywords"
        label="제외 키워드"
        kind="exclude"
        input-id="conditions-exclude-keyword"
        :other-list="includeKeywords"
      />
    </form>
  </v-card>
</template>
