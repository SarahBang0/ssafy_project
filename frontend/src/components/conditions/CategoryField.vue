<script setup>
// FR-USER-04.10·04.11 관심 분류 칸 (라벨 → 중분류 선택 칸 → 20개·불러오기 실패 안내 → 칩 줄).
// FR-MYPAGE-01.36: 칩은 관심 키워드 칸처럼 아래에 더해진다 (위에 두면 분류를 더할 때마다 선택 칸이 밀린다).
// 선택 칸은 값을 담지 않는 「더하기 칸」이다: 고르면 칩 목록 맨 뒤에 더하고 칸은 다시 비어 있다.
// 선택지(items)·불러오기 상태는 부모가 넘기고, 다시 시도는 이벤트로 올린다.
import { computed } from 'vue'

import { splitCategoryTitle } from '@/utils/categoryItems'
import { Check } from '@lucide/vue'

const MAX_COUNT = 20

const props = defineProps({
  // 고른 분류 이름 목록
  modelValue: { type: Array, default: () => [] },
  // toCategoryItems가 만든 선택지 (묶음 제목 + 항목)
  items: { type: Array, default: () => [] },
  // 선택지를 부르는 중
  loading: { type: Boolean, default: false },
  // 선택지 불러오기 실패
  failed: { type: Boolean, default: false },
  // 실패 뒤 다시 부르는 중
  retrying: { type: Boolean, default: false },
  // 선택 칸 id (라벨 for와 연결)
  inputId: { type: String, required: true },
  // 저장 요청 중: 칩 ×와 선택 칸 막힘
  disabled: { type: Boolean, default: false },
})

const emit = defineEmits(['update:modelValue', 'retry'])

const full = computed(() => props.modelValue.length >= MAX_COUNT)
const fullId = computed(() => `${props.inputId}-full`)
const busy = computed(() => props.loading || props.retrying)

// 이미 고른 항목은 복사본에 비활성을 붙인다 (묶음 제목은 그대로)
const selectableItems = computed(() =>
  props.items.map((item) =>
    item.type !== 'subheader' && props.modelValue.includes(item.value)
      ? { ...item, props: { ...item.props, disabled: true } }
      : item,
  ),
)

// 선택지의 항목 값만 받는다. v-select는 글자 키를 누르면 그 글자로 시작하는 첫 줄을 고르는데,
// 묶음 제목(대분류)도 골라 제목을 값으로 내보낸다 (#468 지은 리뷰). 대분류는 맞춤 점수에 쓰이지 않는다.
const isOption = (name) =>
  props.items.some((item) => item.type !== 'subheader' && item.value === name)

function add(name) {
  if (props.disabled || !isOption(name) || props.modelValue.includes(name) || full.value) return
  emit('update:modelValue', [...props.modelValue, name])
}

function remove(name) {
  if (props.disabled) return
  emit(
    'update:modelValue',
    props.modelValue.filter((item) => item !== name),
  )
}
</script>

<template>
  <div>
    <label :for="inputId" class="ui-field-label">관심 분류 (공공조달 중분류)</label>
    <!-- 값은 늘 null로 고정한다: 고르면 add로 칩만 더하고 칸은 자리표시자로 남는다 -->
    <v-select
      :id="inputId"
      :model-value="null"
      :items="selectableItems"
      class="ui-field"
      placeholder="중분류"
      variant="outlined"
      density="comfortable"
      hide-details
      :loading="busy"
      :disabled="busy || failed || full || disabled"
      :aria-describedby="full ? fullId : undefined"
      :menu-props="{ contentClass: 'ui-category-menu' }"
      @update:model-value="add"
    >
      <!-- FR-BID-02.29: 건수는 옅은 색으로 따로, 이미 넣은 분류(고를 수 없음)는 고른 항목처럼 ✓ (모양은 tokens.css .ui-category-menu) -->
      <template #item="{ props: itemProps, item }">
        <v-list-item
          v-bind="itemProps"
          role="option"
          :aria-disabled="itemProps.disabled || undefined"
          :class="{ 'ui-category-menu__picked': itemProps.disabled }"
        >
          <template #title>
            <span class="ui-category-menu__name">{{ splitCategoryTitle(item).name }}</span
            >{{ ' '
            }}<span class="ui-category-menu__count">{{ splitCategoryTitle(item).count }}</span>
          </template>
          <template #append>
            <v-icon
              v-if="itemProps.disabled"
              :icon="Check"
              size="20"
              class="ui-category-menu__check"
              aria-hidden="true"
            />
          </template>
        </v-list-item>
      </template>
    </v-select>
    <p v-if="full" :id="fullId" class="text-caption text-medium-emphasis mt-1 mb-0">
      관심 분류는 {{ MAX_COUNT }}개까지 넣을 수 있습니다
    </p>
    <div v-if="failed" class="d-flex align-center flex-wrap ga-2 mt-1">
      <p class="text-caption text-error mb-0">분류를 불러오지 못했습니다</p>
      <v-btn
        variant="text"
        size="small"
        :disabled="retrying"
        :loading="retrying"
        @click="emit('retry')"
      >
        다시 시도
      </v-btn>
    </div>
    <div v-if="modelValue.length > 0" class="d-flex flex-wrap ga-2 mt-2">
      <v-chip
        v-for="name in modelValue"
        :key="name"
        class="category-field__chip"
        variant="flat"
        closable
        :disabled="disabled"
        :close-label="`${name} 삭제`"
        @click:close="remove(name)"
      >
        <span class="text-break">{{ name }}</span>
      </v-chip>
    </div>
  </div>
</template>

<style scoped>
/* 긴 분류 이름은 칩 안에서 줄바꿈해 360px에서도 가로로 넘치지 않는다 (KeywordField와 같은 모양).
   FR-MATCH-02.6 M4(1.5차): 모서리 4, 관심 키워드와 같은 연한 청록 (관심 조건이라서) */
.category-field__chip {
  max-width: 100%;
  height: auto;
  min-height: 32px;
  border-radius: var(--radius-sm);
  background: var(--teal-50);
  color: var(--accent-deep);
}
.category-field__chip :deep(.v-chip__content) {
  white-space: normal;
  min-width: 0;
}
</style>
