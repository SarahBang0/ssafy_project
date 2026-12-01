<script setup>
import { computed, reactive, watch } from 'vue'

import { readFilterForm } from '@/utils/filterForm'

// FR-BID-02.12 필터 패널의 입력 칸·칸별 검증. 적용·초기화·토글은 02.13.
// 칸 글자는 이 안에서만 쓰고 바깥으로 이벤트를 올리지 않는다 (BID.md FR-BID-02 정한 것 23번 ㉠).
const props = defineProps({
  // 현재 적용된 필터 값 (02.8 검색 조건의 일부). 바뀌면 칸을 그 값으로 다시 채운다.
  filter: { type: Object, default: () => ({}) },
  // 공공조달분류 이름 배열 (부르는 건 화면, 02.17)
  categories: { type: Array, default: () => [] },
})

const MAX_AGENCY_LENGTH = 100 // 정한 것 48번

const toText = (value) => (value == null ? '' : String(value)) // 예산은 쉼표 없이

function toForm(filter) {
  return {
    agency: toText(filter.agency),
    minPrice: toText(filter.minPrice),
    maxPrice: toText(filter.maxPrice),
    closeFrom: toText(filter.closeFrom),
    closeTo: toText(filter.closeTo),
    category: filter.category ?? null, // 빈 분류는 ''가 아닌 null (v-select가 '' 를 고른 값으로 본다)
  }
}

const form = reactive(toForm(props.filter))
watch(
  () => props.filter,
  (filter) => Object.assign(form, toForm(filter)),
  { deep: true },
)

const result = computed(() => readFilterForm(form))
const errors = computed(() => result.value.errors)

// 02.13이 읽는다: 적용 가능 여부와 읽은 값
defineExpose({
  canApply: computed(() => result.value.canApply),
  values: computed(() => result.value.values),
})
</script>

<template>
  <v-card variant="outlined" rounded="lg" class="pa-4">
    <h2 class="text-subtitle-1 font-weight-bold mb-3">필터</h2>

    <div class="mb-3">
      <label for="filter-agency" class="d-block text-body-2 font-weight-bold mb-1">수요기관</label>
      <v-text-field
        id="filter-agency"
        v-model="form.agency"
        placeholder="기관 이름"
        variant="outlined"
        density="comfortable"
        hide-details
        :maxlength="MAX_AGENCY_LENGTH"
      />
    </div>

    <div class="mb-3">
      <div id="filter-price-label" class="text-body-2 font-weight-bold mb-1">예산 범위 (원)</div>
      <div class="d-flex align-start ga-2" role="group" aria-labelledby="filter-price-label">
        <v-text-field
          id="filter-min-price"
          v-model="form.minPrice"
          placeholder="최소"
          aria-label="예산 최소"
          inputmode="numeric"
          variant="outlined"
          density="comfortable"
          hide-details="auto"
          :error-messages="errors.minPrice"
        />
        <span class="text-medium-emphasis py-3">~</span>
        <v-text-field
          id="filter-max-price"
          v-model="form.maxPrice"
          placeholder="최대"
          aria-label="예산 최대"
          inputmode="numeric"
          variant="outlined"
          density="comfortable"
          hide-details="auto"
          :error-messages="errors.maxPrice"
        />
      </div>
      <div v-if="errors.price" class="filter-price-error text-caption text-error mt-1" role="alert">
        {{ errors.price }}
      </div>
    </div>

    <div class="mb-3">
      <div id="filter-date-label" class="text-body-2 font-weight-bold mb-1">마감일</div>
      <div class="d-flex flex-column ga-2" role="group" aria-labelledby="filter-date-label">
        <v-text-field
          id="filter-close-from"
          v-model="form.closeFrom"
          type="date"
          prefix="시작"
          aria-label="마감일 시작"
          variant="outlined"
          density="comfortable"
          hide-details
        />
        <v-text-field
          id="filter-close-to"
          v-model="form.closeTo"
          type="date"
          prefix="끝"
          aria-label="마감일 끝"
          variant="outlined"
          density="comfortable"
          hide-details
        />
      </div>
      <div
        v-if="errors.closeDate"
        class="filter-date-error text-caption text-error mt-1"
        role="alert"
      >
        {{ errors.closeDate }}
      </div>
    </div>

    <div>
      <label for="filter-category" class="d-block text-body-2 font-weight-bold mb-1">
        공공조달분류
      </label>
      <v-select
        id="filter-category"
        v-model="form.category"
        :items="categories"
        placeholder="중분류 선택"
        variant="outlined"
        density="comfortable"
        hide-details
        clearable
      />
    </div>
  </v-card>
</template>
