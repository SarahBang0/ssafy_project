<script setup>
// FR-USER-04.9·04.10 내 조건 폼. 불러온 조건의 6키(관심·제외 키워드, 예산 최소·최대 글자, 분류, 협상)를
// 자기 상태로 복사해 각 칸에 넘긴다. 저장(04.11)은 이 폼이 모은 값으로 한다. 지금은 저장 처리가 없다.
import { ref } from 'vue'

import BudgetField from '@/components/conditions/BudgetField.vue'
import CategoryField from '@/components/conditions/CategoryField.vue'
import KeywordField from '@/components/conditions/KeywordField.vue'

const props = defineProps({
  // 불러온 조건 (6키 객체)
  conditions: { type: Object, required: true },
  // 분류 선택지 (toCategoryItems 결과)와 불러오기 상태 (조건과 따로 부른다)
  categoryItems: { type: Array, default: () => [] },
  categoriesLoading: { type: Boolean, default: false },
  categoriesFailed: { type: Boolean, default: false },
  categoriesRetrying: { type: Boolean, default: false },
})

defineEmits(['retry-categories'])

// 예산 칸 처음 글자: 숫자는 쉼표 없이, null은 빈 칸
const toText = (value) => (value == null ? '' : String(value))

const includeKeywords = ref([...(props.conditions.includeKeywords ?? [])])
const excludeKeywords = ref([...(props.conditions.excludeKeywords ?? [])])
const budgetMin = ref(toText(props.conditions.budgetMin))
const budgetMax = ref(toText(props.conditions.budgetMax))
const categories = ref([...(props.conditions.categories ?? [])])
const negotiationOnly = ref(props.conditions.negotiationOnly === true)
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
        class="mb-6"
        label="제외 키워드"
        kind="exclude"
        input-id="conditions-exclude-keyword"
        :other-list="includeKeywords"
      />
      <BudgetField
        v-model:min="budgetMin"
        v-model:max="budgetMax"
        class="mb-6"
        id-base="conditions-budget"
      />
      <CategoryField
        v-model="categories"
        class="mb-6"
        input-id="conditions-category"
        :items="categoryItems"
        :loading="categoriesLoading"
        :failed="categoriesFailed"
        :retrying="categoriesRetrying"
        @retry="$emit('retry-categories')"
      />
      <v-checkbox
        v-model="negotiationOnly"
        label="협상에 의한 계약만 보기"
        density="comfortable"
        hide-details
      />
    </form>
  </v-card>
</template>
