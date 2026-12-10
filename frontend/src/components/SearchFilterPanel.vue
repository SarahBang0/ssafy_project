<script setup>
import { computed, reactive, ref, watch } from 'vue'

import UiChip from '@/components/ui/UiChip.vue'
import { toFilterChips } from '@/utils/filterChips'
import { readFilterForm } from '@/utils/filterForm'

// FR-BID-02.12 필터 패널의 입력 칸·칸별 검증, FR-BID-02.13 적용·초기화·포함 토글·접기.
// FR-BID-02.22 (확정 시안 B1 · 312:3838): 「조건 검색」 줄의 「접기」/「펼치기」가 모든 폭에서 칸을 접고 편다.
// 처음에는 적용한 조건이 없으면 펼치고 있으면 접는다. 접혀 있으면 적용한 조건이 칩으로 보이고, 칩의 ×는 그 조건만 뺀 필터를 apply로 올린다.
// 칸 글자는 「적용」·「초기화」를 누를 때만 `apply`로 올린다 (BID.md FR-BID-02 정한 것 23번 ㉠).
// FR-BID-02.24: 두 체크 칸(협상 · 마감 지난 공고 포함)은 누르면 바로 올린다. 올리는 값은 지금 적용한 필터에 그 칸만 바꾼 것이라
// 「적용」을 안 누른 칸 글자는 보내지 않고, 칸에서 지우지도 않는다. 「적용」 · 「초기화」를 눌러도 접지 않는다 (「접기」만 접는다).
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

const TOGGLE_KEYS = ['negotiation', 'includeClosed']

const form = reactive(toForm(props.filter))
// 적용한 필터에서 체크 칸만 바뀌었으면(02.24 바로 적용 · 체크 칸 칩 ×) 체크 칸만 맞추고 입력 중인 칸 글자는 둔다.
// 다른 칸이 바뀌었으면(뒤로 가기 · 적용 · 초기화 · 칩 ×) 모든 칸을 그 값으로 다시 채운다.
watch(
  () => props.filter,
  (filter, previous = {}) => {
    const next = toForm(filter)
    const keys = new Set([...Object.keys(filter), ...Object.keys(previous)])
    const onlyToggles = [...keys].every(
      (key) => TOGGLE_KEYS.includes(key) || filter[key] === previous[key],
    )
    if (!onlyToggles) return Object.assign(form, next)
    form.negotiation = next.negotiation
    form.includeClosed = next.includeClosed
  },
  { deep: true },
)

const result = computed(() => readFilterForm(form))
const errors = computed(() => result.value.errors)
const canApply = computed(() => result.value.canApply)

const chips = computed(() => toFilterChips(props.filter))
const expanded = ref(chips.value.length === 0)
const showBody = computed(() => expanded.value)

// 지금 적용한 필터 (두 체크 칸은 늘 true/false)
const appliedFilter = () => ({
  ...props.filter,
  negotiation: props.filter.negotiation === true,
  includeClosed: props.filter.includeClosed === true,
})

// 칩 하나 빼기: 지금 적용한 필터에서 그 칩의 칸만 지워 올린다 (토글은 false)
function removeChip(chip) {
  const next = appliedFilter()
  for (const key of chip.keys) {
    if (key === 'negotiation' || key === 'includeClosed') next[key] = false
    else delete next[key]
  }
  emit('apply', next)
}

// 체크 칸 하나를 누르면 바로 올린다 (02.24). 다른 칸은 적용한 값 그대로라 오류가 있어도 올린다.
function toggleNow(key, value) {
  form[key] = value === true
  emit('apply', { ...appliedFilter(), [key]: value === true })
}

function apply() {
  if (!canApply.value) return
  emit('apply', {
    ...result.value.values,
    negotiation: form.negotiation,
    includeClosed: form.includeClosed,
  })
}

// 이미 비어 있어도 올린다 (같은 조건이면 이동할지는 02.17이 정한다)
function reset() {
  Object.assign(form, toForm({}))
  emit('apply', { negotiation: false, includeClosed: false })
}

// 적용 가능 여부와 읽은 값 (칸만, 토글은 form에 있다)
defineExpose({
  canApply,
  values: computed(() => result.value.values),
})
</script>

<template>
  <section class="filter-panel">
    <div class="filter-panel__head d-flex align-center justify-space-between">
      <h2 class="filter-panel__title">조건 검색</h2>
      <v-btn
        variant="text"
        size="small"
        class="filter-panel__toggle"
        :append-icon="expanded ? 'mdi-chevron-up' : 'mdi-chevron-down'"
        :aria-expanded="String(expanded)"
        aria-controls="filter-panel-body"
        @click="expanded = !expanded"
      >
        {{ expanded ? '접기' : '펼치기' }}
      </v-btn>
    </div>

    <!-- 접혀 있을 때: 적용한 조건 칩 (× 하나 빼기) -->
    <div v-if="!expanded" class="d-flex flex-wrap align-center ga-2" data-testid="filter-chips">
      <span v-if="chips.length === 0" class="filter-panel__none ui-mute"
        >적용한 조건이 없습니다</span
      >
      <UiChip v-for="chip in chips" :key="chip.key" tone="keyword" class="filter-panel__chip">
        {{ chip.label }}
        <button
          type="button"
          class="filter-panel__chip-x"
          :aria-label="`${chip.label} 조건 빼기`"
          @click="removeChip(chip)"
        >
          ×
        </button>
      </UiChip>
    </div>

    <div v-show="showBody" id="filter-panel-body">
      <v-row dense>
        <v-col cols="12" md="5">
          <label for="filter-category" class="d-sr-only">공공조달분류</label>
          <v-select
            id="filter-category"
            v-model="form.category"
            :items="categories"
            placeholder="공공조달분류 (중분류)"
            variant="outlined"
            density="comfortable"
            bg-color="white"
            hide-details
            clearable
            :menu-props="{ contentClass: 'filter-panel__category-menu' }"
          >
            <template #selection="{ item }">{{ item.value }}</template>
          </v-select>
        </v-col>
        <v-col cols="12" md="7">
          <label for="filter-agency" class="d-sr-only">수요기관</label>
          <v-text-field
            id="filter-agency"
            v-model="form.agency"
            placeholder="수요기관"
            variant="outlined"
            density="comfortable"
            bg-color="white"
            hide-details
            :maxlength="MAX_AGENCY_LENGTH"
          />
        </v-col>

        <v-col cols="12" md="6">
          <div
            class="filter-panel__group d-flex align-start ga-2"
            role="group"
            aria-labelledby="filter-price-label"
          >
            <div id="filter-price-label" class="filter-panel__label filter-panel__label--inline">
              금액
            </div>
            <v-text-field
              id="filter-min-price"
              v-model="form.minPrice"
              placeholder="최소 금액 (원)"
              aria-label="예산 최소"
              inputmode="numeric"
              variant="outlined"
              density="comfortable"
              bg-color="white"
              hide-details="auto"
              :error-messages="errors.minPrice"
            />
            <span class="ui-mute py-3">~</span>
            <v-text-field
              id="filter-max-price"
              v-model="form.maxPrice"
              placeholder="최대 금액 (원)"
              aria-label="예산 최대"
              inputmode="numeric"
              variant="outlined"
              density="comfortable"
              bg-color="white"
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
        </v-col>

        <v-col cols="12" md="6">
          <div
            class="filter-panel__group d-flex align-start ga-2"
            role="group"
            aria-labelledby="filter-date-label"
          >
            <div id="filter-date-label" class="filter-panel__label filter-panel__label--inline">
              마감일
            </div>
            <v-text-field
              id="filter-close-from"
              v-model="form.closeFrom"
              type="date"
              aria-label="마감일 시작"
              variant="outlined"
              density="comfortable"
              bg-color="white"
              hide-details
            />
            <span class="ui-mute py-3">~</span>
            <v-text-field
              id="filter-close-to"
              v-model="form.closeTo"
              type="date"
              aria-label="마감일 끝"
              variant="outlined"
              density="comfortable"
              bg-color="white"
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
        </v-col>
      </v-row>

      <!-- 협상 · 마감 지난 공고 포함은 둘 다 체크 칸 (디자인 시안 v2 377:4160, FR-BID-02.23) -->
      <div class="d-flex flex-wrap align-center ga-2 mt-2">
        <v-checkbox
          id="filter-negotiation"
          :model-value="form.negotiation"
          label="협상에 의한 계약만"
          @update:model-value="toggleNow('negotiation', $event)"
          color="grey-darken-4"
          density="compact"
          hide-details
          class="flex-0-0"
        />
        <v-checkbox
          id="filter-include-closed"
          :model-value="form.includeClosed"
          label="마감 지난 공고 포함"
          @update:model-value="toggleNow('includeClosed', $event)"
          color="grey-darken-4"
          density="compact"
          hide-details
          class="filter-panel__closed flex-0-0"
        />
        <v-spacer />
        <v-btn variant="outlined" class="filter-panel__reset" @click="reset">초기화</v-btn>
        <v-btn variant="flat" class="filter-panel__apply" :disabled="!canApply" @click="apply">
          적용
        </v-btn>
      </div>
    </div>
  </section>
</template>

<style scoped>
/* 디자인 시안 v2 조건 검색 377:4160 (FR-BID-02.23): 제목 16 굵게 · 「접기」 청록 · 칸 높이 48 · 버튼 40 */
.filter-panel__head {
  margin: 12px 0 10px;
  padding-inline: 4px;
  color: var(--ink);
}

.filter-panel__title {
  font-size: var(--fs-body);
  font-weight: 700;
}

.filter-panel__toggle {
  /* 작은 청록 글자 링크는 흰 바탕 대비 4.5 이상인 --accent-deep (5.85, FR-MYPAGE-01.19) */
  color: var(--accent-deep);
  font-size: var(--fs-small);
  font-weight: 500;
}

.filter-panel__none {
  font-size: var(--fs-small);
}

.filter-panel__label {
  display: block;
  margin-bottom: 4px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
}

.filter-panel__label--inline {
  flex: 0 0 auto;
  margin: 0;
  line-height: var(--ctl-h);
}

/* 1440px 미만(1280 · 태블릿 · 360): 칸 이름(금액 · 마감일)은 칸 위 한 줄로 올려 입력 칸 폭을 지킨다.
   옆에 두면 1280에서 날짜 칸이 141px로 좁아 달력 아이콘이 잘린다 (FR-BID-02.23) */
@media (max-width: 1439.98px) {
  .filter-panel__group {
    flex-wrap: wrap;
  }

  .filter-panel__label--inline {
    flex-basis: 100%;
    line-height: 1.5;
  }

  /* 날짜 칸은 안쪽 여백을 줄여 「연도. 월. 일.」과 달력 아이콘이 함께 들어가게 한다 */
  .filter-panel__group :deep(input[type='date']) {
    padding-inline: 10px;
  }
}

/* 600~1439px: 두 칸이 한 줄에 나란히 남게 줄어들 수 있게 한다 (360은 위아래로 내려감) */
@media (min-width: 600px) and (max-width: 1439.98px) {
  .filter-panel__group > :deep(.v-input) {
    flex: 1 1 0;
    min-width: 0;
  }
}

.filter-panel__chip-x {
  margin-left: 2px;
  font-size: var(--fs-small);
  line-height: 1;
  color: var(--accent-strong);
}

.filter-panel__reset,
.filter-panel__apply {
  height: var(--ctl-h-sm) !important;
  padding-inline: 17px;
  font-size: var(--fs-small);
}

.filter-panel__reset {
  color: var(--ink);
  border-color: var(--border);
  background: var(--white);
}

.filter-panel__apply {
  color: var(--white);
  background: var(--ink);
}
</style>

<!-- FR-BID-02.26 1번(배포 검수 30): 분류 목록은 body로 옮겨 그려져 scoped가 닿지 않는다. 대분류 묶음 제목은 굵은 짙은 글자 · 연한 청록 바탕,
     둘째 묶음부터 위에 선을 두어 묶음끼리 나누고, 중분류 항목은 한 칸 들여 묶음 아래에 있음을 보인다 -->
<style>
.filter-panel__category-menu .v-list-subheader {
  min-height: 36px;
  padding-inline: 16px !important;
  background: var(--teal-50);
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 700;
  opacity: 1;
}

.filter-panel__category-menu .v-list-subheader ~ .v-list-subheader {
  margin-top: 6px;
  border-top: 1px solid var(--line);
}

.filter-panel__category-menu .v-list-item {
  padding-inline-start: 28px !important;
}
</style>
