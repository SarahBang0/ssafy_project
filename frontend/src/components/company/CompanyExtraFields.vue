<script setup>
// FR-BID-06.11 기업 규모·직접생산확인증명서·직접생산 품목 칸 (서버 06.5 키: scale, directProduction, directProductionItems).
// 자격 검사(FR-BID-06)의 AI 설명이 이 값과 공고문을 견준다. 대표는 고르고, 구성원은 보기만 한다.
// 품목 칸은 증명서 「있음」일 때만 보이지만, 숨겨도 값은 그대로 두어 저장 때 지워지지 않는다.
// FR-USER-07.26: 개인 회원은 기업 규모를 숨긴다(hideScale). 값은 그대로 두어 저장 때 지워지지 않는다.
import { computed } from 'vue'

import CompanyFormRow from '@/components/company/CompanyFormRow.vue'
import UiRadioGroup from '@/components/ui/UiRadioGroup.vue'

// 서버 06.5의 4값 (12/08 디자인 시안 v1). 소상공인은 소기업으로 고른다
const COMPANY_SCALES = [
  { value: 'SMALL', label: '소기업' },
  { value: 'SME', label: '중소기업' },
  { value: 'MIDDLE', label: '중견기업' },
  { value: 'LARGE', label: '대기업' },
]
const SCALE_OPTIONS = [...COMPANY_SCALES, { value: '', label: '선택 안 함' }]
const ITEMS_MAX = 200

const scale = defineModel('scale', { type: String, default: null })
// true·false·null(모름). Boolean으로 두면 값이 없을 때 false로 바뀌어 type을 적지 않는다
const directProduction = defineModel('directProduction', { default: null })
const directProductionItems = defineModel('directProductionItems', { type: String, default: '' })

defineProps({
  // 대표만 고칠 수 있다
  editable: { type: Boolean, default: false },
  disabled: { type: Boolean, default: false },
  // 개인 회원이면 기업 규모 칸 · 줄을 숨긴다 (FR-USER-07.26)
  hideScale: { type: Boolean, default: false },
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
const itemsText = computed({
  get: () => directProductionItems.value ?? '',
  set: (value) => {
    directProductionItems.value = value ?? ''
    emit('edit')
  },
})

const scaleText = computed(
  () => COMPANY_SCALES.find((item) => item.value === scale.value)?.label ?? '선택 안 함',
)
const productionText = computed(
  () => PRODUCTION.find((item) => item.value === productionChoice.value).label,
)
const showItems = computed(() => directProduction.value === true)
</script>

<template>
  <fieldset class="company-extra" data-testid="company-extra">
    <legend class="text-body-2 font-weight-medium">자격 검사용 정보</legend>
    <template v-if="editable">
      <CompanyFormRow v-if="!hideScale" compact>
        <template #name>
          <p id="company-scale-label" class="text-body-2 mb-0">기업 규모 (선택)</p>
        </template>
        <UiRadioGroup
          v-model="scaleChoice"
          :options="SCALE_OPTIONS"
          :disabled="disabled"
          aria-labelledby="company-scale-label"
          aria-describedby="company-scale-help"
        />
        <p id="company-scale-help" class="company-extra__help text-caption mt-1 mb-0">
          소상공인은 소기업을 골라 주십시오
        </p>
      </CompanyFormRow>
      <CompanyFormRow compact>
        <template #name>
          <p id="company-production-label" class="text-body-2 mb-0">직접생산확인증명서</p>
        </template>
        <UiRadioGroup
          v-model="productionChoice"
          :options="PRODUCTION"
          :disabled="disabled"
          aria-labelledby="company-production-label"
        />
      </CompanyFormRow>
      <CompanyFormRow v-if="showItems" compact>
        <template #name>
          <label for="company-production-items" class="d-block text-body-2">
            직접생산 품목 (선택)
          </label>
        </template>
        <v-text-field
          id="company-production-items"
          v-model="itemsText"
          type="text"
          placeholder="예: 소프트웨어 개발"
          variant="outlined"
          density="comfortable"
          autocomplete="off"
          :maxlength="ITEMS_MAX"
          :counter="ITEMS_MAX"
          :readonly="disabled"
        />
      </CompanyFormRow>
    </template>
    <dl v-else class="company-extra__view text-body-2">
      <template v-if="!hideScale">
        <dt>기업 규모</dt>
        <dd data-testid="company-scale-text">{{ scaleText }}</dd>
      </template>
      <dt>직접생산확인증명서</dt>
      <dd data-testid="company-production-text">{{ productionText }}</dd>
      <template v-if="directProductionItems">
        <dt>직접생산 품목</dt>
        <dd data-testid="company-production-items-text">{{ directProductionItems }}</dd>
      </template>
    </dl>
  </fieldset>
</template>

<style scoped>
.company-extra {
  margin-top: 24px;
  padding: 16px;
  border: 1px solid var(--line);
  border-radius: var(--radius-md);
}

.company-extra legend {
  padding: 0 4px;
}

.company-extra__help {
  color: var(--sub);
}

.company-extra__view {
  display: grid;
  grid-template-columns: max-content 1fr;
  gap: 6px 16px;
}

.company-extra__view dd {
  margin: 0;
  overflow-wrap: anywhere;
}

/* FR-MYPAGE-01.29 넓은 화면: 상자 속 상자를 없애고, 위 칸들과 같은 줄 모양에 소제목만 둔다 */
@media (min-width: 600px) {
  .company-extra {
    margin-top: 0;
    padding: 0;
    border: 0;
    border-top: 1px solid var(--line);
    border-radius: 0;
  }

  .company-extra legend {
    float: left;
    width: 100%;
    padding: 24px 0 6px;
  }

  .company-extra legend + * {
    clear: both;
  }

  .company-extra__view {
    grid-template-columns: 152px minmax(0, 1fr);
    padding: 8px 0 14px;
  }
}
</style>
