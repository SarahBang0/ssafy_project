<script setup>
// 범위 칸 (FR-BID-02.27 S1): 입력 칸 하나(01.35 G2 모양) 안에 「시작 ~ 끝」 두 입력.
// 칸의 빈 곳을 누르면 시작 입력으로 가고, Tab이면 끝 입력으로 간다.
// type="price": 숫자만 쓰면 1,000 단위 쉼표로 보이고 v-model에는 쉼표 없는 숫자 글자가 들어간다. 숫자가 아닌 글자는 그대로 둔다(검증은 부모 몫).
// type="date" (FR-BID-02.33): 읽기 전용 글자 칸 두 개(YYYY-MM-DD). 칸을 누르거나 Enter · Space면 그 칸 아래에 Vuetify 달력(v-date-picker)이 뜬다.
// 날을 고르면 v-model에 YYYY-MM-DD 글자를 올리고 닫는다. 「지우기」는 그 칸을 비운다. Esc · 바깥 누르기로 닫히면 초점은 칸으로 돌아온다.
// FR-MATCH-02.6 M4: 맞춤 조건 예산 칸도 쓴다. 입력마다 다른 도움 · 오류 글을 잇고(fromDescribedby · toDescribedby),
// 칸을 떠날 때(blur) · 키를 누를 때(keydown)를 올리며, focus('from' | 'to')를 연다. 저장 중에는 readonly.
import { ref, shallowRef, watch } from 'vue'

import { formatIsoDate, parseIsoDate } from '@/utils/isoDate'

import UiButton from './UiButton.vue'

const from = defineModel('from', { type: String, default: '' })
const to = defineModel('to', { type: String, default: '' })
const props = defineProps({
  type: { type: String, default: 'price', validator: (value) => ['price', 'date'].includes(value) },
  fromId: { type: String, default: undefined },
  toId: { type: String, default: undefined },
  // 읽기 프로그램용 입력 이름 (보이는 이름표는 칸 위에 부모가 둔다)
  fromLabel: { type: String, required: true },
  toLabel: { type: String, required: true },
  fromPlaceholder: { type: String, default: '' },
  toPlaceholder: { type: String, default: '' },
  fromInvalid: { type: Boolean, default: false },
  toInvalid: { type: Boolean, default: false },
  // 칸 아래 오류 글의 id (aria-describedby). 입력마다 다르면 fromDescribedby · toDescribedby가 이긴다
  describedby: { type: String, default: undefined },
  fromDescribedby: { type: String, default: undefined },
  toDescribedby: { type: String, default: undefined },
  readonly: { type: Boolean, default: false },
})
const emit = defineEmits(['blur', 'keydown'])

const DIGITS = /^[\d,\s]*$/
const withCommas = (digits) => digits.replace(/\B(?=(\d{3})+(?!\d))/g, ',')
const shown = (value) =>
  props.type === 'price' && /^\d+$/.test(value ?? '') ? withCommas(value) : (value ?? '')

// 쉼표를 다시 넣은 뒤에도 커서가 같은 숫자 뒤에 남게 한다
function onPriceInput(event, model) {
  const el = event.target
  const raw = el.value
  if (!DIGITS.test(raw)) {
    model.value = raw
    return
  }
  const digitsBeforeCaret = raw.slice(0, el.selectionStart ?? raw.length).replace(/\D/g, '').length
  const digits = raw.replace(/\D/g, '')
  model.value = digits
  const next = withCommas(digits)
  el.value = next
  let caret = 0
  for (let seen = 0; caret < next.length && seen < digitsBeforeCaret; caret += 1) {
    if (/\d/.test(next[caret])) seen += 1
  }
  el.setSelectionRange?.(caret, caret)
}

// 템플릿에서는 ref가 풀려 글자만 넘어오므로 어느 쪽인지 이름으로 받는다
const models = { from, to }
function onInput(event, side) {
  const model = models[side]
  if (props.type === 'price') onPriceInput(event, model)
  else model.value = event.target.value
}

const fromRef = shallowRef(null)
const toRef = shallowRef(null)
function setFromRef(el) {
  fromRef.value = el
}
function setToRef(el) {
  toRef.value = el
}
// 'from' | 'to' 입력에 초점
function focus(side) {
  ;(side === 'to' ? toRef : fromRef).value?.focus()
}
defineExpose({ focus })
// FR-BID-01.66 4번: 칸과 달력 사이 8px. 기준이 상자 테두리(1px) 안쪽의 input이라 1을 더한다
const PICKER_OFFSET = 9
// 날짜 달력: 어느 칸의 달력이 열려 있는지 ('from' | 'to' | null). 칸마다 달력 하나
const openSide = ref(null)
// 메뉴(v-menu) 객체는 화면을 다시 그리게 하지 않는 보통 객체에 둔다
const menus = { from: { value: null }, to: { value: null } }
const inputs = { from: fromRef, to: toRef }
const isOpen = (side) => openSide.value === side
const openPicker = (side) => {
  if (!props.readonly) openSide.value = side
}
function setMenu(side, el) {
  menus[side].value = el
}
// 메뉴가 스스로 닫힐 때(Esc · 바깥 누름)만 알려 온다. 열기는 칸이 정한다
function onMenuToggle(side, value) {
  if (!value && isOpen(side)) openSide.value = null
}
function onDateClick(side) {
  openSide.value = isOpen(side) || props.readonly ? null : side
}
// 키보드로 열면 달력 안(고른 날 · 오늘 · 첫 날)으로 초점을 옮겨 Tab · Enter로 고를 수 있게 한다.
// 달력은 자리를 잡기 전까지 visibility: hidden이라 그 사이 초점이 먹지 않는다. 먹을 때까지 몇 프레임 다시 시도한다
const FOCUS_RETRIES = 20
function focusPicker(side, retries = FOCUS_RETRIES) {
  if (!isOpen(side)) return
  const root = menus[side].value?.contentEl
  const target =
    root?.querySelector('.v-date-picker-month__day--selected button') ??
    root?.querySelector('button[aria-current="date"]') ??
    root?.querySelector('.v-date-picker-month__day button:not([disabled])')
  target?.focus()
  if (target && document.activeElement === target) return
  if (retries > 0) requestAnimationFrame(() => focusPicker(side, retries - 1))
}
function onDateKeydown(event, side) {
  emit('keydown', event)
  if (event.key === 'Enter' || event.key === ' ') {
    event.preventDefault()
    openPicker(side)
    if (isOpen(side)) focusPicker(side)
  }
}
const pickerDate = (side) => parseIsoDate(models[side].value)
function pickDate(side, date) {
  models[side].value = formatIsoDate(date)
  openSide.value = null
}
function clearDate(side) {
  models[side].value = ''
  openSide.value = null
}
// 닫힐 때 초점이 달력 안이나 바탕(Esc · 빈 곳 누름)이면 칸으로 돌린다. 다른 칸을 눌러 닫혔으면 그 칸 초점을 뺏지 않는다
watch(openSide, (now, before) => {
  if (now !== null || before === null) return
  const active = document.activeElement
  const inPicker = menus[before].value?.contentEl?.contains(active)
  if (inPicker || !active || active === document.body) inputs[before].value?.focus()
})

// 칸의 빈 곳(물결 · 여백)을 누르면 시작 입력으로
// mousedown 기본 동작이 초점을 다시 빼 가지 않게 막는다
function focusFrom(event) {
  if (event.target.tagName === 'INPUT') return
  event.preventDefault()
  fromRef.value?.focus()
}
</script>

<template>
  <div
    class="ui-range"
    :class="{ 'ui-range--invalid': fromInvalid || toInvalid, 'ui-range--date': type === 'date' }"
    @mousedown="focusFrom"
  >
    <template v-if="type === 'date'">
      <input
        :id="fromId"
        :ref="setFromRef"
        type="text"
        readonly
        :value="from"
        :placeholder="fromPlaceholder"
        :aria-label="fromLabel"
        aria-haspopup="dialog"
        :aria-expanded="isOpen('from') ? 'true' : 'false'"
        :aria-invalid="fromInvalid ? 'true' : undefined"
        :aria-describedby="fromDescribedby ?? describedby"
        class="ui-range__input ui-range__input--date"
        @click="onDateClick('from')"
        @blur="emit('blur', $event)"
        @keydown="onDateKeydown($event, 'from')"
      />
      <span class="ui-range__sep" aria-hidden="true">~</span>
      <input
        :id="toId"
        :ref="setToRef"
        type="text"
        readonly
        :value="to"
        :placeholder="toPlaceholder"
        :aria-label="toLabel"
        aria-haspopup="dialog"
        :aria-expanded="isOpen('to') ? 'true' : 'false'"
        :aria-invalid="toInvalid ? 'true' : undefined"
        :aria-describedby="toDescribedby ?? describedby"
        class="ui-range__input ui-range__input--date"
        @click="onDateClick('to')"
        @blur="emit('blur', $event)"
        @keydown="onDateKeydown($event, 'to')"
      />
      <v-menu
        v-for="side in ['from', 'to']"
        :key="side"
        :ref="(el) => setMenu(side, el)"
        :model-value="isOpen(side)"
        :activator="side === 'from' ? fromRef : toRef"
        :open-on-click="false"
        :close-on-content-click="false"
        :activator-props="{ 'aria-haspopup': 'dialog' }"
        location="bottom start"
        :offset="PICKER_OFFSET"
        content-class="ui-range-menu"
        @update:model-value="onMenuToggle(side, $event)"
      >
        <!-- v-menu는 close-on-content-click=false일 때 안쪽 Enter를 막아 날짜 버튼이 눌리지 않는다. 여기서 멈춰 버튼 기본 동작(click)을 살린다 -->
        <div class="ui-range-picker" @keydown.enter.stop>
          <v-date-picker
            :model-value="pickerDate(side)"
            color="secondary"
            hide-header
            control-variant="modal"
            no-month-picker
            elevation="0"
            @update:model-value="pickDate(side, $event)"
          />
          <div class="ui-range-picker__foot">
            <UiButton variant="text" small @click="clearDate(side)">지우기</UiButton>
          </div>
        </div>
      </v-menu>
    </template>
    <template v-else>
      <input
        :id="fromId"
        :ref="setFromRef"
        type="text"
        inputmode="numeric"
        :value="shown(from)"
        :placeholder="fromPlaceholder"
        :aria-label="fromLabel"
        :aria-invalid="fromInvalid ? 'true' : undefined"
        :aria-describedby="fromDescribedby ?? describedby"
        :readonly="readonly"
        class="ui-range__input"
        @input="onInput($event, 'from')"
        @blur="emit('blur', $event)"
        @keydown="emit('keydown', $event)"
      />
      <span class="ui-range__sep" aria-hidden="true">~</span>
      <input
        :id="toId"
        :ref="setToRef"
        type="text"
        inputmode="numeric"
        :value="shown(to)"
        :placeholder="toPlaceholder"
        :aria-label="toLabel"
        :aria-invalid="toInvalid ? 'true' : undefined"
        :aria-describedby="toDescribedby ?? describedby"
        :readonly="readonly"
        class="ui-range__input"
        @input="onInput($event, 'to')"
        @blur="emit('blur', $event)"
        @keydown="emit('keydown', $event)"
      />
    </template>
  </div>
</template>

<style scoped>
/* 01.35 G2 입력 칸: 테두리 없이 --field-bg, 높이 --field-h, 모서리 6, 누르면 청록 1px, 오류면 빨간 1px */
.ui-range {
  display: flex;
  align-items: center;
  gap: 8px;
  height: var(--field-h);
  padding: 0 12px;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: var(--field-bg);
  cursor: text;
}

.ui-range:focus-within {
  border-color: var(--accent-strong);
}

.ui-range--invalid,
.ui-range--invalid:focus-within {
  border-color: var(--danger);
}

.ui-range__input {
  flex: 1 1 0;
  min-width: 0;
  height: 100%;
  border: 0;
  background: transparent;
  color: var(--ink);
  /* FR-BID-02.32 1번: 다른 입력 칸과 같은 --fs-body. 600 미만은 날짜 두 개 · 달력 아이콘 · 큰 금액이 잘려 --fs-small 유지 (12/11 360 실측) */
  font-size: var(--fs-body);
  outline: none;
}

@media (max-width: 599.98px) {
  .ui-range__input {
    font-size: var(--fs-small);
  }
}

.ui-range__input::placeholder {
  color: var(--placeholder);
}

.ui-range__sep {
  flex: none;
  color: var(--mute);
}

/* 날짜 칸(FR-BID-02.33): 글자 칸이라 달력 아이콘이 없다. 누르는 칸이라 손가락 커서 */
.ui-range__input--date {
  cursor: pointer;
}
</style>

<!-- 달력은 body로 옮겨 그려져 scoped가 닿지 않는다 (FR-BID-02.33). 흰 판 · 모서리 6 · --shadow-float, 고른 날 청록 원 · 오늘 청록 테두리 -->
<style>
.v-overlay__content.ui-range-menu {
  overflow: hidden;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
  /* 360에서 화면 밖으로 넘치지 않게: 달력 판은 328, 화면 폭에서 양쪽 12를 뺀 만큼까지만 */
  max-width: calc(100vw - 24px);
}

.ui-range-picker .v-date-picker {
  width: 328px;
  max-width: 100%;
  background: var(--white);
  color: var(--ink);
}

.ui-range-picker .v-date-picker-month__day .v-btn.v-date-picker-month__day-btn {
  /* 사이트 전역 .v-btn--icon(모서리 4)이 날짜 버튼에도 걸려 네모가 되므로, 달력 안 날짜 버튼만 원으로 (이전 · 다음 달 · 지우기는 그대로) */
  border-radius: 50%;
}

.ui-range-picker .v-date-picker-month__day--selected .v-btn.v-date-picker-month__day-btn {
  background: var(--accent-strong);
  color: var(--white);
}

.ui-range-picker .v-date-picker-month__day .v-btn[aria-current='date']:not(.v-btn--variant-flat) {
  border: 1px solid var(--accent-strong);
  background: var(--white);
  color: var(--accent-deep) !important;
}

.ui-range-picker
  .v-date-picker-month__day
  .v-btn[aria-current='date']:not(.v-btn--variant-flat):hover {
  background: var(--accent-soft);
}

.ui-range-picker__foot {
  display: flex;
  justify-content: flex-end;
  padding: 0 12px 12px;
  border-top: 1px solid var(--line);
  padding-top: 8px;
}
</style>
