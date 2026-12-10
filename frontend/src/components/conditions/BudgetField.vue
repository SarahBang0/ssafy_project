<script setup>
// FR-USER-04.10·04.11 예산 최소·최대 칸 (라벨 → 한 줄 「최소 ~ 최대」 → 칸별 도움·오류 글자 → 역전 오류).
// 칸 글자는 부모가 갖고(v-model:min·max), 읽기 도움 글자는 입력마다 다시 계산한다.
// 오류는 칸을 떠날 때(blur) readBudget으로 두 칸을 읽어 보이고, 칸을 고치면 그 칸 형식 오류와 역전 오류를 지운다.
// 04.11: 저장 때 폼이 validate()로 두 칸을 새로 읽어 오류를 보이고 결과를 받는다, focus로 칸에 포커스한다. 저장 중에는 readonly.
// 04.11: 칸에서 Enter를 치면 enter를 올려 폼이 저장 버튼과 같이 저장한다 (정한 것 41번). 한글 조합 중 Enter는 무시한다.
// FR-MATCH-02.6 M4(1.5차): 공고 검색 금액(02.27)과 같은 한 칸 「최소 ~ 최대」(UiRangeField, 1,000 단위 쉼표).
// 도움 · 오류 글은 칸 아래 두 칸(왼쪽 최소, 오른쪽 최대)에 두고 입력마다 따로 잇는다.
import { computed, ref } from 'vue'

import UiRangeField from '@/components/ui/UiRangeField.vue'
import { budgetHint, readBudget } from '@/utils/conditionForm'

const props = defineProps({
  // 칸 글자 (원 숫자 그대로, 쉼표 없이)
  min: { type: String, default: '' },
  max: { type: String, default: '' },
  // 칸·글자 id의 바탕
  idBase: { type: String, required: true },
  // 저장 요청 중: 칸 읽기 전용
  readonly: { type: Boolean, default: false },
})

const emit = defineEmits(['update:min', 'update:max', 'enter'])

const labelId = computed(() => `${props.idBase}-label`)
const rangeId = computed(() => `${props.idBase}-range`)

// 범위 칸 (UiRangeField, 화면 순서: 최소, 최대)
const rangeEl = ref(null)

// 보이는 오류 (readBudget의 errors 모양: budgetMin·budgetMax·range)
const errors = ref({})

const FIELDS = computed(() => [
  {
    key: 'budgetMin',
    id: `${props.idBase}-min`,
    noteId: `${props.idBase}-min-note`,
    label: '예산 최소',
    placeholder: '최소',
    value: props.min,
    event: 'update:min',
  },
  {
    key: 'budgetMax',
    id: `${props.idBase}-max`,
    noteId: `${props.idBase}-max-note`,
    label: '예산 최대',
    placeholder: '최대',
    value: props.max,
    event: 'update:max',
  },
])

// 칸 아래 한 줄: 형식 오류가 있으면 오류, 없으면 읽기 도움 글자 (둘 다 없으면 줄 없음)
const notes = computed(() =>
  FIELDS.value.map((field) => {
    const error = errors.value[field.key]
    if (error) return { error: true, text: error }
    return { error: false, text: budgetHint(field.value) }
  }),
)

function describedBy(index) {
  const ids = []
  if (notes.value[index].text) ids.push(FIELDS.value[index].noteId)
  if (errors.value.range) ids.push(rangeId.value)
  return ids.length > 0 ? ids.join(' ') : undefined
}

const invalid = (index) => Boolean(errors.value[FIELDS.value[index].key] || errors.value.range)

function onInput(field, value) {
  const rest = { ...errors.value }
  delete rest[field.key]
  delete rest.range
  errors.value = rest
  emit(field.event, value ?? '')
}

function onKeydown(event) {
  if (event.key !== 'Enter' || event.isComposing || event.keyCode === 229) return
  event.preventDefault()
  emit('enter')
}

function onBlur() {
  errors.value = readBudget(props.min, props.max).errors
}

// 저장 때: blur 없이도 두 칸을 새로 읽어 오류를 보이고 읽은 결과를 돌려준다
function validate() {
  const result = readBudget(props.min, props.max)
  errors.value = result.errors
  return result
}

// 'min' | 'max' 칸에 포커스
function focus(which) {
  rangeEl.value?.focus(which === 'max' ? 'to' : 'from')
}

defineExpose({ validate, focus })
</script>

<template>
  <div>
    <div :id="labelId" class="ui-field-label">예산 범위 (원)</div>
    <div role="group" :aria-labelledby="labelId">
      <UiRangeField
        ref="rangeEl"
        type="price"
        :from="min"
        :to="max"
        :from-id="FIELDS[0].id"
        :to-id="FIELDS[1].id"
        :from-label="FIELDS[0].label"
        :to-label="FIELDS[1].label"
        :from-placeholder="FIELDS[0].placeholder"
        :to-placeholder="FIELDS[1].placeholder"
        :from-invalid="invalid(0)"
        :to-invalid="invalid(1)"
        :from-describedby="describedBy(0)"
        :to-describedby="describedBy(1)"
        :readonly="readonly"
        @update:from="onInput(FIELDS[0], $event)"
        @update:to="onInput(FIELDS[1], $event)"
        @blur="onBlur"
        @keydown="onKeydown"
      />
      <div v-if="notes[0].text || notes[1].text" class="budget-field__notes">
        <template v-for="(field, index) in FIELDS" :key="field.key">
          <p
            v-if="notes[index].text"
            :id="field.noteId"
            class="text-caption mt-1 mb-0"
            :class="[
              notes[index].error ? 'text-error' : 'text-medium-emphasis',
              `budget-field__note--${index === 0 ? 'min' : 'max'}`,
            ]"
          >
            {{ notes[index].text }}
          </p>
        </template>
      </div>
    </div>
    <p v-if="errors.range" :id="rangeId" class="text-caption text-error mt-1 mb-0">
      {{ errors.range }}
    </p>
  </div>
</template>

<style scoped>
/* 칸 아래 글은 두 칸으로 나눠 최소 글은 왼쪽, 최대 글은 오른쪽 반에 둔다 (한쪽만 있어도 자리를 지킨다) */
.budget-field__notes {
  display: grid;
  grid-template-columns: 1fr 1fr;
  column-gap: 8px;
}

.budget-field__note--min {
  grid-column: 1;
}

.budget-field__note--max {
  grid-column: 2;
}
</style>
