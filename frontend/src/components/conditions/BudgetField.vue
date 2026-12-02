<script setup>
// FR-USER-04.10 예산 최소·최대 칸 (라벨 → 한 줄 「최소 ~ 최대」 → 칸별 도움·오류 글자 → 역전 오류).
// 칸 글자는 부모가 갖고(v-model:min·max), 읽기 도움 글자는 입력마다 다시 계산한다.
// 오류는 칸을 떠날 때(blur) readBudget으로 두 칸을 읽어 보이고, 칸을 고치면 그 칸 형식 오류와 역전 오류를 지운다.
import { computed, ref } from 'vue'

import { budgetHint, readBudget } from '@/utils/conditionForm'

const props = defineProps({
  // 칸 글자 (원 숫자 그대로, 쉼표 없이)
  min: { type: String, default: '' },
  max: { type: String, default: '' },
  // 칸·글자 id의 바탕
  idBase: { type: String, required: true },
})

const emit = defineEmits(['update:min', 'update:max'])

const labelId = computed(() => `${props.idBase}-label`)
const rangeId = computed(() => `${props.idBase}-range`)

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

function onBlur() {
  errors.value = readBudget(props.min, props.max).errors
}
</script>

<template>
  <div>
    <div :id="labelId" class="text-body-2 font-weight-medium mb-2">예산 범위 (원)</div>
    <div class="d-flex align-start ga-2" role="group" :aria-labelledby="labelId">
      <template v-for="(field, index) in FIELDS" :key="field.key">
        <span v-if="index === 1" class="text-medium-emphasis py-3">~</span>
        <div class="flex-1-1" style="min-width: 0">
          <v-text-field
            :id="field.id"
            :model-value="field.value"
            type="text"
            :placeholder="field.placeholder"
            :aria-label="field.label"
            inputmode="numeric"
            variant="outlined"
            density="comfortable"
            hide-details
            autocomplete="off"
            :error="invalid(index)"
            :aria-invalid="invalid(index)"
            :aria-describedby="describedBy(index)"
            @update:model-value="onInput(field, $event)"
            @blur="onBlur"
          />
          <p
            v-if="notes[index].text"
            :id="field.noteId"
            class="text-caption mt-1 mb-0"
            :class="notes[index].error ? 'text-error' : 'text-medium-emphasis'"
          >
            {{ notes[index].text }}
          </p>
        </div>
      </template>
    </div>
    <p v-if="errors.range" :id="rangeId" class="text-caption text-error mt-1 mb-0">
      {{ errors.range }}
    </p>
  </div>
</template>
