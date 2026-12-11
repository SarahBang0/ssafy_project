<script setup>
// 범위 칸 (FR-BID-02.27 S1): 입력 칸 하나(01.35 G2 모양) 안에 「시작 ~ 끝」 두 입력.
// 칸의 빈 곳을 누르면 시작 입력으로 가고, Tab이면 끝 입력으로 간다.
// type="price": 숫자만 쓰면 1,000 단위 쉼표로 보이고 v-model에는 쉼표 없는 숫자 글자가 들어간다. 숫자가 아닌 글자는 그대로 둔다(검증은 부모 몫).
// type="date": 브라우저 달력 입력 두 개 (YYYY-MM-DD).
// FR-MATCH-02.6 M4: 맞춤 조건 예산 칸도 쓴다. 입력마다 다른 도움 · 오류 글을 잇고(fromDescribedby · toDescribedby),
// 칸을 떠날 때(blur) · 키를 누를 때(keydown)를 올리며, focus('from' | 'to')를 연다. 저장 중에는 readonly.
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

const fromRef = { value: null }
const toRef = { value: null }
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
    <input
      :id="fromId"
      :ref="setFromRef"
      :type="type === 'date' ? 'date' : 'text'"
      :inputmode="type === 'price' ? 'numeric' : undefined"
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
      :type="type === 'date' ? 'date' : 'text'"
      :inputmode="type === 'price' ? 'numeric' : undefined"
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
  </div>
</template>

<style scoped>
/* 01.35 G2 입력 칸: 테두리 없이 --bg, 높이 --field-h, 모서리 6, 누르면 청록 1px, 오류면 빨간 1px */
.ui-range {
  display: flex;
  align-items: center;
  gap: 8px;
  height: var(--field-h);
  padding: 0 12px;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: var(--bg);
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

/* 날짜 칸은 「연도. 월. 일.」과 달력 아이콘이 함께 들어가게 간격을 줄인다 */
.ui-range--date {
  gap: 4px;
  padding-inline: 8px;
}
</style>
