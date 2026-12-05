<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useDisplay } from 'vuetify'

import { readFilterForm } from '@/utils/filterForm'

// FR-BID-02.12 필터 패널의 입력 칸·칸별 검증, FR-BID-02.13 적용·초기화·포함 토글·접기.
// 칸 글자·토글은 「적용」·「초기화」를 누를 때만 `apply`로 올린다 (BID.md FR-BID-02 정한 것 23번 ㉠).
const props = defineProps({
  // 현재 적용된 필터 값 (02.8 검색 조건의 일부). 바뀌면 칸을 그 값으로 다시 채운다.
  filter: { type: Object, default: () => ({}) },
  // 공공조달분류 이름 배열 (부르는 건 화면, 02.17)
  categories: { type: Array, default: () => [] },
})

const emit = defineEmits({
  // 값은 02.8 출력과 같은 모양: 칸은 값이 있을 때만, negotiation·includeClosed는 늘 true/false
  apply: (filter) => typeof filter === 'object' && filter !== null,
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
    negotiation: filter.negotiation === true,
    includeClosed: filter.includeClosed === true,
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
const canApply = computed(() => result.value.canApply)

// 접기는 md 미만(패널이 결과 위로 쌓이는 폭)에서만 한다. md 이상은 「필터」 버튼 없이 늘 펼친다 (정한 것 45번).
const { smAndDown } = useDisplay()
const expanded = ref(false)
const showBody = computed(() => !smAndDown.value || expanded.value)

function apply() {
  if (!canApply.value) return
  emit('apply', {
    ...result.value.values,
    negotiation: form.negotiation,
    includeClosed: form.includeClosed,
  })
  expanded.value = false
}

// 이미 비어 있어도 올린다 (같은 조건이면 이동할지는 02.17이 정한다)
function reset() {
  Object.assign(form, toForm({}))
  emit('apply', { negotiation: false, includeClosed: false })
  expanded.value = false
}

// 적용 가능 여부와 읽은 값 (칸만, 토글은 form에 있다)
defineExpose({
  canApply,
  values: computed(() => result.value.values),
})
</script>

<template>
  <v-card variant="outlined" rounded="lg" class="pa-4">
    <h2 v-if="!smAndDown" class="text-subtitle-1 font-weight-bold mb-3">필터</h2>
    <!-- 좁은 화면: 「필터」 버튼을 h2로 감싸 두 폭 모두 제목 구조가 같다 -->
    <h2 v-else class="text-subtitle-1">
      <v-btn
        block
        variant="outlined"
        color="grey-darken-4"
        :append-icon="expanded ? 'mdi-chevron-up' : 'mdi-chevron-down'"
        :aria-expanded="String(expanded)"
        aria-controls="filter-panel-body"
        @click="expanded = !expanded"
      >
        필터
      </v-btn>
    </h2>

    <div v-show="showBody" id="filter-panel-body" :class="{ 'mt-3': smAndDown }">
      <div class="mb-3">
        <label for="filter-agency" class="d-block text-body-2 font-weight-bold mb-1"
          >수요기관</label
        >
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
        <div
          v-if="errors.price"
          class="filter-price-error text-caption text-error mt-1"
          role="alert"
        >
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

      <div class="mb-3">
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
        >
          <template #selection="{ item }">{{ item.value }}</template>
        </v-select>
      </div>

      <v-checkbox
        id="filter-negotiation"
        v-model="form.negotiation"
        label="협상에 의한 계약만"
        color="grey-darken-4"
        density="compact"
        hide-details
      />
      <v-switch
        id="filter-include-closed"
        v-model="form.includeClosed"
        label="마감 지난 공고 포함"
        color="grey-darken-4"
        density="compact"
        hide-details
      />

      <v-row dense class="mt-2">
        <v-col cols="6">
          <v-btn block variant="outlined" color="grey-darken-4" @click="reset"> 초기화 </v-btn>
        </v-col>
        <v-col cols="6">
          <v-btn block color="grey-darken-4" :disabled="!canApply" @click="apply"> 적용 </v-btn>
        </v-col>
      </v-row>
    </div>
  </v-card>
</template>
