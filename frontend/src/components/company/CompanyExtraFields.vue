<script setup>
// FR-BID-06.11 기업 규모·직접생산확인증명서 칸. 자격 검사(FR-BID-06)의 AI 설명이 이 값과 공고문을 견준다.
// 대표는 고르고, 구성원은 보기만 한다. 서버(#831)가 없어 예시 데이터 표시를 붙인다 (api/companyExtra.js).
import { computed } from 'vue'

import { COMPANY_SCALES } from '@/api/companyExtra'
import UiMockNote from '@/components/ui/UiMockNote.vue'

const scale = defineModel('scale', { type: String, default: null })
// true·false·null(모름). Boolean으로 두면 값이 없을 때 false로 바뀌어 type을 적지 않는다
const directProduction = defineModel('directProduction', { default: null })

defineProps({
  // 대표만 고칠 수 있다
  editable: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
})

const emit = defineEmits(['edit'])

// 라디오는 null을 값으로 쓰기 어려워 빈 글자로 「선택 안 함·모름」을 나타낸다
const PRODUCTION = [
  { value: 'true', label: '있음' },
  { value: 'false', label: '없음' },
  { value: '', label: '모름' },
]

const scaleChoice = computed({
  get: () => scale.value ?? '',
  set: (value) => {
    scale.value = value || null
    emit('edit')
  },
})
const productionChoice = computed({
  get: () => (directProduction.value === null ? '' : String(directProduction.value)),
  set: (value) => {
    directProduction.value = value === '' ? null : value === 'true'
    emit('edit')
  },
})

const scaleText = computed(
  () => COMPANY_SCALES.find((item) => item.value === scale.value)?.label ?? '선택 안 함',
)
const productionText = computed(
  () => PRODUCTION.find((item) => item.value === productionChoice.value).label,
)
</script>

<template>
  <fieldset class="company-extra" data-testid="company-extra">
    <legend class="text-body-2 font-weight-medium">자격 검사용 정보</legend>
    <UiMockNote />
    <template v-if="editable">
      <p id="company-scale-label" class="text-body-2 mb-1">기업 규모 (선택)</p>
      <v-radio-group
        v-model="scaleChoice"
        inline
        hide-details
        density="compact"
        aria-labelledby="company-scale-label"
        :disabled="disabled"
      >
        <v-radio
          v-for="item in COMPANY_SCALES"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
        <v-radio label="선택 안 함" value="" />
      </v-radio-group>
      <p id="company-production-label" class="text-body-2 mt-3 mb-1">직접생산확인증명서</p>
      <v-radio-group
        v-model="productionChoice"
        inline
        hide-details
        density="compact"
        aria-labelledby="company-production-label"
        :disabled="disabled"
      >
        <v-radio
          v-for="item in PRODUCTION"
          :key="item.label"
          :label="item.label"
          :value="item.value"
        />
      </v-radio-group>
    </template>
    <dl v-else class="company-extra__view text-body-2">
      <dt>기업 규모</dt>
      <dd data-testid="company-scale-text">{{ scaleText }}</dd>
      <dt>직접생산확인증명서</dt>
      <dd data-testid="company-production-text">{{ productionText }}</dd>
    </dl>
  </fieldset>
</template>

<style scoped>
.company-extra {
  padding: 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
}

.company-extra legend {
  padding: 0 4px;
}

.company-extra__view {
  display: grid;
  grid-template-columns: max-content 1fr;
  gap: 6px 16px;
}

.company-extra__view dd {
  margin: 0;
}
</style>
