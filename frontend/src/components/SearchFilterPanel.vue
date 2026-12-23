<script setup>
import { computed, reactive, ref, watch } from 'vue'
import { useDisplay } from 'vuetify'

import UiChip from '@/components/ui/UiChip.vue'
import UiRangeField from '@/components/ui/UiRangeField.vue'
import UiToggleChip from '@/components/ui/UiToggleChip.vue'
import { toFilterChips } from '@/utils/filterChips'
import { splitCategoryTitle } from '@/utils/categoryItems'
import { readFilterForm } from '@/utils/filterForm'
import { Check, ChevronDown, ChevronUp } from '@lucide/vue'

// FR-BID-02.12 필터 패널의 입력 칸·칸별 검증, FR-BID-02.13 적용·초기화·포함 토글·접기.
// FR-BID-02.22 (확정 시안 B1 · 312:3838): 「상세 검색」(FR-BID-01.66에서 「조건 검색」을 바꿈) 줄의 「접기」/「펼치기」가 모든 폭에서 칸을 접고 편다.
// 처음에는 적용한 조건이 없으면 펼치고 있으면 접는다. 접혀 있으면 적용한 조건이 칩으로 보이고, 칩의 ×는 그 조건만 뺀 필터를 apply로 올린다.
// 칸 글자는 「적용」·「초기화」를 누를 때만 `apply`로 올린다 (BID.md FR-BID-02 정한 것 23번 ㉠).
// FR-BID-02.24: 두 체크 칸(협상 · 마감 지난 공고 포함)은 누르면 바로 올린다. 올리는 값은 지금 적용한 필터에 그 칸만 바꾼 것이라
// 「적용」을 안 누른 칸 글자는 보내지 않고, 칸에서 지우지도 않는다. 「적용」 · 「초기화」를 눌러도 접지 않는다 (「접기」만 접는다).
const props = defineProps({
  // 현재 적용된 필터 값 (02.8 검색 조건의 일부). 바뀌면 칸을 그 값으로 다시 채운다.
  filter: { type: Object, default: () => ({}) },
  // 공공조달분류 이름 배열 (부르는 건 화면, 02.17)
  categories: { type: Array, default: () => [] },
  // FR-BID-02.38 사전규격 탭 모드: 분류 · 협상은 disabled · 값 비움 · 분류 칸 자리 글자가 안내(FR-BID-01.72), 마감일·마감 포함 문구는 의견 마감, 올리는 값에 분류 · 협상이 없다
  preSpec: { type: Boolean, default: false },
})

const emit = defineEmits({
  // 값은 02.8 출력과 같은 모양: 칸은 값이 있을 때만, negotiation·includeClosed는 늘 true/false
  apply: (filter) => typeof filter === 'object' && filter !== null,
})

const MAX_AGENCY_LENGTH = 100 // 정한 것 48번

const toText = (value) => (value == null ? '' : String(value)) // 예산은 쉼표 없이

function toForm(filter) {
  const preSpec = props.preSpec
  return {
    agency: toText(filter.agency),
    minPrice: toText(filter.minPrice),
    maxPrice: toText(filter.maxPrice),
    closeFrom: toText(filter.closeFrom),
    closeTo: toText(filter.closeTo),
    category: preSpec ? null : (filter.category ?? null), // 빈 분류는 ''가 아닌 null (고르기 칸이 '' 를 고른 값으로 본다)
    negotiation: !preSpec && filter.negotiation === true,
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

// 분류 칸에 치고 있는 글자 (FR-BID-01.66 1번). 치는 동안에는 고른 이름을 감춰 글자가 겹치지 않는다
const categorySearch = ref('')

// FR-BID-01.66 2차-6: 목록 맨 아래 고정 줄 「선택 지우기」 · 「닫기」 (칸의 × 는 없다)
const categoryBox = ref(null)
const categoryFooter = ref(null)
const categoryMenu = ref(false)

// 목록은 연 채 비운다. 「선택 지우기」가 사라지기 전에 초점을 입력칸으로 옮긴다
function clearCategory() {
  categoryBox.value.focus()
  form.category = null
  categorySearch.value = ''
}

function closeCategory() {
  categoryMenu.value = false
  categoryBox.value.focus()
}

// 목록은 body에 그려져 입력칸의 Tab이 그냥은 아래 줄에 닿지 않는다. 닫혀 있으면 원래대로 둔다
function onCategoryKeydown(event) {
  if (event.key !== 'Tab' || event.shiftKey || !categoryMenu.value) return
  const button = categoryFooter.value?.querySelector('button')
  if (!button) return
  event.preventDefault()
  button.focus()
}

const result = computed(() => readFilterForm(form))
const errors = computed(() => result.value.errors)
// 금액 칸 아래 한 줄: 최소 > 최대가 먼저, 다음 형식 오류 (두 입력이 한 칸이라 글도 한 곳, FR-BID-02.27)
const priceError = computed(
  () => errors.value.price ?? errors.value.minPrice ?? errors.value.maxPrice ?? '',
)
const canApply = computed(() => result.value.canApply)

const chips = computed(() => toFilterChips(props.filter, { preSpec: props.preSpec }))
const expanded = ref(chips.value.length === 0)
const showBody = computed(() => expanded.value)
// FR-BID-01.72: 접혀 있고 적용한 조건이 없으면 안내 글자가 제목 옆 같은 줄에 온다
const noneShown = computed(() => !expanded.value && chips.value.length === 0)
// FR-BID-01.73: 폭 600 미만은 「펼치기」와 붙지 않게 짧은 문구를 쓴다
const { xs } = useDisplay()
const noneText = computed(() => (xs.value ? '적용한 조건 없음' : '적용한 조건이 없습니다'))

// 올릴 값에서 사전규격 탭이면 분류 · 협상 키를 뺀다
function forTab(filter) {
  if (props.preSpec) {
    delete filter.category
    delete filter.negotiation
  }
  return filter
}

// 지금 적용한 필터 (두 체크 칸은 늘 true/false)
const appliedFilter = () =>
  forTab({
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
  emit(
    'apply',
    forTab({
      ...result.value.values,
      negotiation: form.negotiation,
      includeClosed: form.includeClosed,
    }),
  )
}

// 이미 비어 있어도 올린다 (같은 조건이면 이동할지는 02.17이 정한다)
function reset() {
  Object.assign(form, toForm({}))
  emit('apply', forTab({ negotiation: false, includeClosed: false }))
}

// 적용 가능 여부와 읽은 값 (칸만, 토글은 form에 있다)
defineExpose({
  canApply,
  values: computed(() => result.value.values),
})
</script>

<template>
  <section class="filter-panel">
    <div
      class="filter-panel__head d-flex align-center justify-space-between"
      :class="{ 'filter-panel__head--none': noneShown }"
    >
      <div class="filter-panel__heading">
        <h2 class="filter-panel__title">상세 검색</h2>
        <span v-if="noneShown" class="filter-panel__none ui-mute">{{ noneText }}</span>
      </div>
      <v-btn
        variant="text"
        size="small"
        class="filter-panel__toggle"
        :aria-expanded="String(expanded)"
        aria-controls="filter-panel-body"
        @click="expanded = !expanded"
      >
        {{ expanded ? '접기' : '펼치기' }}
        <template #append>
          <v-icon :icon="expanded ? ChevronUp : ChevronDown" size="20" aria-hidden="true" />
        </template>
      </v-btn>
    </div>

    <!-- 접혀 있을 때: 적용한 조건 칩 (× 하나 빼기) -->
    <div
      v-if="!expanded && chips.length > 0"
      class="d-flex flex-wrap align-center ga-2"
      data-testid="filter-chips"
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
      <!-- FR-BID-02.27 S1: 이름표는 모두 칸 위(분류 · 수요기관 · 금액 (원) · 마감일), 칸은 01.35 G2 모양 -->
      <v-row dense>
        <v-col cols="12" md="5">
          <label
            for="filter-category"
            class="ui-field-label"
            :class="{ 'filter-panel__label--off': preSpec }"
            >분류</label
          >
          <!-- FR-BID-01.66 1번: 글자를 치면 이름(value)에 그 글자가 든 분류만 남는다. 건수 숫자로는 찾지 않고, 남은 항목이 없는 묶음 제목은 Vuetify가 뺀다 -->
          <v-autocomplete
            id="filter-category"
            ref="categoryBox"
            v-model="form.category"
            v-model:search="categorySearch"
            v-model:menu="categoryMenu"
            :items="categories"
            filter-keys="value"
            no-data-text="맞는 분류가 없습니다"
            :placeholder="preSpec ? '사전규격에는 분류·협상 정보가 없습니다' : '중분류'"
            :menu-icon="preSpec ? '' : undefined"
            variant="outlined"
            density="comfortable"
            hide-details
            :disabled="preSpec"
            class="ui-field filter-panel__category"
            :class="{
              'filter-panel__category--typing': categorySearch,
              'filter-panel__category--off': preSpec,
            }"
            :menu-props="{ contentClass: 'ui-category-menu' }"
            @keydown="onCategoryKeydown"
          >
            <template #selection="{ item }">
              <span class="v-autocomplete__selection-text">{{ item.value }}</span>
            </template>
            <!-- FR-BID-02.29: 건수는 옅은 색으로 따로 감싸고, 고른 항목은 오른쪽에 ✓ (목록 모양은 tokens.css .ui-category-menu) -->
            <template #item="{ props: itemProps, item }">
              <v-list-item v-bind="itemProps" role="option">
                <template #title>
                  <span class="ui-category-menu__name">{{ splitCategoryTitle(item).name }}</span
                  >{{ ' '
                  }}<span class="ui-category-menu__count">{{
                    splitCategoryTitle(item).count
                  }}</span>
                </template>
                <template #append="{ isActive }">
                  <v-icon
                    v-if="isActive"
                    :icon="Check"
                    size="20"
                    class="ui-category-menu__check"
                    aria-hidden="true"
                  />
                </template>
              </v-list-item>
            </template>
            <!-- Enter는 VMenu가 가로채 click이 안 나므로 여기서 멈춘다. mousedown은 초점을 입력칸에 둔다 -->
            <template #menu-footer>
              <div ref="categoryFooter" class="ui-category-menu__footer">
                <button
                  v-if="form.category || categorySearch"
                  type="button"
                  class="ui-category-menu__action"
                  @mousedown.prevent
                  @keydown.enter.stop
                  @click="clearCategory"
                >
                  선택 지우기
                </button>
                <button
                  type="button"
                  class="ui-category-menu__action ui-category-menu__action--close"
                  @mousedown.prevent
                  @keydown.enter.stop
                  @click="closeCategory"
                >
                  닫기
                </button>
              </div>
            </template>
          </v-autocomplete>
        </v-col>
        <v-col cols="12" md="7">
          <label for="filter-agency" class="ui-field-label">수요기관</label>
          <v-text-field
            id="filter-agency"
            v-model="form.agency"
            placeholder="수요기관"
            variant="outlined"
            density="comfortable"
            hide-details
            class="ui-field"
            :maxlength="MAX_AGENCY_LENGTH"
          />
        </v-col>

        <!-- 금액: 한 칸 안에 「최소 ~ 최대」. 칸을 누르면 최소, Tab이면 최대. 1,000 단위 쉼표 -->
        <v-col cols="12" md="6">
          <div role="group" aria-labelledby="filter-price-label">
            <div id="filter-price-label" class="ui-field-label">금액 (원)</div>
            <UiRangeField
              v-model:from="form.minPrice"
              v-model:to="form.maxPrice"
              type="price"
              from-id="filter-min-price"
              to-id="filter-max-price"
              from-label="예산 최소"
              to-label="예산 최대"
              from-placeholder="최소"
              to-placeholder="최대"
              :from-invalid="Boolean(errors.minPrice || errors.price)"
              :to-invalid="Boolean(errors.maxPrice || errors.price)"
              :describedby="priceError ? 'filter-price-error' : undefined"
            />
          </div>
          <div
            v-if="priceError"
            id="filter-price-error"
            class="filter-price-error text-caption text-error mt-1"
            role="alert"
          >
            {{ priceError }}
          </div>
        </v-col>

        <!-- 마감일: 한 칸 안에 시작 · 끝 날짜(브라우저 달력) -->
        <v-col cols="12" md="6">
          <div role="group" aria-labelledby="filter-date-label">
            <div id="filter-date-label" class="ui-field-label">
              {{ preSpec ? '의견 마감일' : '마감일' }}
            </div>
            <UiRangeField
              v-model:from="form.closeFrom"
              v-model:to="form.closeTo"
              type="date"
              from-id="filter-close-from"
              to-id="filter-close-to"
              :from-label="preSpec ? '의견 마감일 시작' : '마감일 시작'"
              :to-label="preSpec ? '의견 마감일 끝' : '마감일 끝'"
              from-placeholder="시작일"
              to-placeholder="종료일"
              :from-invalid="Boolean(errors.closeDate)"
              :to-invalid="Boolean(errors.closeDate)"
              :describedby="errors.closeDate ? 'filter-date-error' : undefined"
            />
          </div>
          <div
            v-if="errors.closeDate"
            id="filter-date-error"
            class="filter-date-error text-caption text-error mt-1"
            role="alert"
          >
            {{ errors.closeDate }}
          </div>
        </v-col>
      </v-row>

      <!-- 협상 · 마감 지난 공고 포함은 토글 칩(01.35 G4), 누르면 바로 적용(02.24). 「초기화」는 글자 링크, 「적용」은 검정 -->
      <div class="filter-panel__actions d-flex flex-wrap align-center ga-2 mt-4">
        <UiToggleChip
          input-id="filter-negotiation"
          :model-value="form.negotiation"
          label="제안서로 평가하는 공고만"
          :disabled="preSpec"
          :class="{ 'filter-panel__off-chip': preSpec }"
          @update:model-value="toggleNow('negotiation', $event)"
        />
        <UiToggleChip
          input-id="filter-include-closed"
          :model-value="form.includeClosed"
          :label="preSpec ? '의견 마감 지난 사전규격 포함' : '마감 지난 공고 포함'"
          class="filter-panel__closed"
          @update:model-value="toggleNow('includeClosed', $event)"
        />
        <!-- FR-BID-01.73: 두 버튼은 한 묶음이라 자리가 모자라면 함께 다음 줄로 내려가고, 늘 오른쪽 끝에 붙는다 -->
        <div class="filter-panel__buttons">
          <button type="button" class="filter-panel__reset" @click="reset">초기화</button>
          <v-btn variant="flat" class="filter-panel__apply" :disabled="!canApply" @click="apply">
            적용
          </v-btn>
        </div>
      </div>
    </div>
  </section>
</template>

<style scoped>
/* 디자인 시안 v2 조건 검색 377:4160 (FR-BID-02.23): 제목 16 굵게 · 「접기」 청록 · 칸 높이 48 · 버튼 40 */
/* FR-BID-02.27 S1(배포 검수 1.5차): 칸 높이 40(--field-h) · 모서리 6, 토글 칩 · 「적용」 모서리 4, 이름표는 칸 위 */
.filter-panel__head {
  margin: 12px 0 10px;
  padding-inline: 4px;
  color: var(--ink);
}

/* FR-BID-01.72: 접혀 있고 조건이 없으면 머리 줄 한 줄로 끝난다 */
.filter-panel__head--none {
  margin-bottom: 0;
}

.filter-panel__heading {
  display: flex;
  align-items: baseline;
  gap: 12px;
  white-space: nowrap;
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

@media (max-width: 599.98px) {
  .filter-panel__heading {
    gap: 8px;
  }

  .filter-panel__none {
    font-size: 13px;
  }
}

/* FR-BID-01.72: 사전규격 탭에서 못 쓰는 분류 칸 · 협상 칩은 흐리게 하지 않고 빗금 바탕이다. 이 검색 상자에만 있다.
   공통 규칙(vuetify-theme.css 칸, UiToggleChip 마우스 올림)은 클래스 3개라 4개로 이긴다 */
.filter-panel__label--off {
  color: var(--mute);
}

/* 커서: Vuetify가 못 쓰는 칸의 pointer-events를 꺼서 뿌리만 되살린다 (안쪽 칸은 그대로라 목록은 안 열린다) */
.filter-panel__category--off {
  pointer-events: auto;
  cursor: not-allowed;
}

.filter-panel__category--off :deep(.v-field.v-field--disabled) {
  opacity: 1;
  background: var(--field-off-bg);
}

.filter-panel__category--off :deep(.v-field input::placeholder) {
  color: var(--field-off-fg);
  opacity: 1;
  font-size: 14px;
}

@media (min-width: 960px) and (max-width: 1099.98px) {
  .filter-panel__category--off :deep(.v-field input::placeholder) {
    font-size: 13px;
  }
}

.filter-panel__actions .filter-panel__off-chip.ui-toggle-chip--disabled {
  opacity: 1;
  background: var(--field-off-bg);
  color: var(--field-off-fg);
  cursor: not-allowed;
}

/* 분류 칸은 늘 한 줄(높이 --field-h): 긴 이름은 …로 줄이고, 글자를 치는 동안에는 고른 이름을 감춘다 (FR-BID-01.66 1번) */
.filter-panel__category :deep(.v-field__input) {
  flex-wrap: nowrap;
}

.filter-panel__category :deep(.v-autocomplete__selection) {
  min-width: 0;
}

/* 입력은 고른 이름을 보이고 남는 폭만 쓴다 */
.filter-panel__category :deep(.v-field__input > input) {
  flex-basis: 0;
}

.filter-panel__category--typing :deep(.v-autocomplete__selection) {
  display: none;
}

.filter-panel__chip-x {
  margin-left: 2px;
  font-size: var(--fs-small);
  line-height: 1;
  color: var(--accent-strong);
}

.filter-panel__buttons {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.filter-panel__apply {
  height: var(--field-h) !important;
  padding-inline: 20px;
  border-radius: var(--radius-sm);
  font-size: var(--fs-small);
  color: var(--white);
  background: var(--accent-deep);
}

.filter-panel__apply:hover {
  background: var(--accent-deeper);
}

/* 「초기화」: 글자 링크 (보조 회색 글자, 마우스 · 키보드 초점이면 밑줄) */
.filter-panel__reset {
  padding: 0 8px;
  border: 0;
  background: none;
  color: var(--sub);
  font-size: var(--fs-small);
  font-weight: 500;
  cursor: pointer;
}

.filter-panel__reset:hover,
.filter-panel__reset:focus-visible {
  color: var(--ink);
  text-decoration: underline;
}
</style>
