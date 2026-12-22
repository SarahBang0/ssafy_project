<script setup>
// 정렬 칸 「최신순 ▾」 (FR-BID-01.39): 160×40 --bg 칸 + 흰 목록. 직접 만든 listbox다.
// v-model(값) · options [{ value, label }] · label(읽기 프로그램용 이름). 바뀌면 update:modelValue만 알리고 적용은 부모 몫이다.
// FR-MYPAGE-01.22 3차 시안 Z12: variant="outlined"(테두리형)를 더했다. 기본 모양(variant 안 줌)은 그대로다.
//   테두리형: 흰 바탕 + 1px --border, 모서리 6, 높이 38, 폭 150(width로 바꾼다). 칸 안에 작은 회색 라벨(fieldLabel) + 값(굵게) + 오른쪽 청록 꺾쇠(SVG).
//   목록은 칸과 같은 폭. 폭은 width(숫자 px 또는 CSS 길이) 또는 쓰는 쪽이 class로 --ui-select-w를 정해도 된다.
// 키보드: 칸에서 Enter · Space · ↓로 열면 고른 항목이 활성, ↑↓로 옮기고(끝에서 멈춤) Enter로 고른다. Esc는 고르지 않고 닫는다.
import { computed, nextTick, onBeforeUnmount, ref, useId, watch } from 'vue'
import { Check, ChevronDown } from '@lucide/vue'

const props = defineProps({
  modelValue: { type: String, required: true },
  options: { type: Array, required: true },
  label: { type: String, default: '정렬' },
  // FR-MYPAGE-01.22: 'default'(지금 정렬 칸) | 'outlined'(테두리형)
  variant: {
    type: String,
    default: 'default',
    validator: (v) => ['default', 'outlined'].includes(v),
  },
  // 테두리형 칸 안 작은 회색 라벨(예 「종류」). 화면 읽기 이름은 label이 따로 맡는다
  fieldLabel: { type: String, default: '' },
  // 테두리형 폭. 숫자면 px, 문자열이면 CSS 길이(예 '100%'). 안 주면 150px
  width: { type: [Number, String], default: null },
})
const emit = defineEmits(['update:modelValue'])

const uid = useId()
const listId = `${uid}-list`
const optionId = (index) => `${uid}-option-${index}`

const root = ref(null)
const field = ref(null)
const list = ref(null)
const open = ref(false)
const activeIndex = ref(0)
// 360처럼 목록이 화면 오른쪽을 넘으면 목록 오른쪽을 칸 오른쪽에 맞춘다
const alignEnd = ref(false)

const outlined = computed(() => props.variant === 'outlined')
const rootStyle = computed(() => {
  if (props.width === null || props.width === '') return undefined
  return { '--ui-select-w': typeof props.width === 'number' ? `${props.width}px` : props.width }
})

const selectedIndex = computed(() => props.options.findIndex((o) => o.value === props.modelValue))
const selectedLabel = computed(() => props.options[selectedIndex.value]?.label ?? '')

async function openList() {
  if (open.value) return
  activeIndex.value = Math.max(selectedIndex.value, 0)
  alignEnd.value = false
  open.value = true
  await nextTick()
  const box = root.value?.getBoundingClientRect()
  const width = list.value?.offsetWidth ?? 0
  if (box && box.left + width > document.documentElement.clientWidth) alignEnd.value = true
  list.value?.focus()
}

function close({ refocus }) {
  if (!open.value) return
  open.value = false
  if (refocus) field.value?.focus()
}

function choose(index) {
  const option = props.options[index]
  if (option && option.value !== props.modelValue) emit('update:modelValue', option.value)
  close({ refocus: true })
}

function onFieldClick() {
  if (open.value) close({ refocus: true })
  else openList()
}

function onFieldKeydown(event) {
  if (['Enter', ' ', 'ArrowDown'].includes(event.key)) {
    event.preventDefault()
    openList()
  }
}

function onListKeydown(event) {
  if (event.key === 'ArrowDown') {
    event.preventDefault()
    activeIndex.value = Math.min(activeIndex.value + 1, props.options.length - 1)
  } else if (event.key === 'ArrowUp') {
    event.preventDefault()
    activeIndex.value = Math.max(activeIndex.value - 1, 0)
  } else if (event.key === 'Enter') {
    event.preventDefault()
    choose(activeIndex.value)
  } else if (event.key === 'Escape') {
    event.preventDefault()
    close({ refocus: true })
  }
}

// 초점이 칸 밖으로 나가면 닫는다 (Tab 등)
function onFocusout(event) {
  if (!root.value?.contains(event.relatedTarget)) close({ refocus: false })
}

// 바깥을 누르면 닫는다
function onOutsidePointer(event) {
  if (!root.value?.contains(event.target)) close({ refocus: false })
}

watch(open, (isOpen) => {
  if (isOpen) document.addEventListener('pointerdown', onOutsidePointer)
  else document.removeEventListener('pointerdown', onOutsidePointer)
})
onBeforeUnmount(() => document.removeEventListener('pointerdown', onOutsidePointer))
</script>

<template>
  <div
    ref="root"
    class="ui-select"
    :class="{ 'ui-select--outlined': outlined }"
    :style="rootStyle"
    @focusout="onFocusout"
  >
    <button
      ref="field"
      type="button"
      class="ui-select__field"
      :class="{ 'ui-select__field--open': open }"
      aria-haspopup="listbox"
      :aria-expanded="open ? 'true' : 'false'"
      :aria-controls="open ? listId : undefined"
      :aria-label="label"
      @click="onFieldClick"
      @keydown="onFieldKeydown"
      @keyup.space.prevent
    >
      <template v-if="outlined">
        <span v-if="fieldLabel" class="ui-select__field-label">{{ fieldLabel }}</span>
        <span class="ui-select__text ui-select__text--value">{{ selectedLabel }}</span>
        <svg
          class="ui-select__chevron ui-select__chevron--svg"
          :class="{ 'ui-select__chevron--open': open }"
          width="16"
          height="16"
          viewBox="0 0 16 16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <path d="M3.5 6l4.5 4.5L12.5 6" />
        </svg>
      </template>
      <template v-else>
        <span class="ui-select__text">{{ selectedLabel }}</span>
        <v-icon
          :icon="ChevronDown"
          size="20"
          class="ui-select__chevron"
          :class="{ 'ui-select__chevron--open': open }"
          aria-hidden="true"
        />
      </template>
    </button>
    <ul
      v-if="open"
      :id="listId"
      ref="list"
      class="ui-select__list"
      :class="{ 'ui-select__list--end': alignEnd }"
      role="listbox"
      tabindex="-1"
      :aria-label="label"
      :aria-activedescendant="optionId(activeIndex)"
      @keydown="onListKeydown"
      @mousedown.prevent
    >
      <li
        v-for="(option, index) in options"
        :id="optionId(index)"
        :key="option.value"
        class="ui-select__option"
        :class="{
          'ui-select__option--selected': option.value === modelValue,
          'ui-select__option--active': index === activeIndex,
        }"
        role="option"
        :aria-selected="option.value === modelValue ? 'true' : 'false'"
        @click="choose(index)"
        @mousemove="activeIndex = index"
      >
        <span>{{ option.label }}</span>
        <svg
          v-if="option.value === modelValue && outlined"
          class="ui-select__check"
          width="16"
          height="16"
          viewBox="0 0 16 16"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          stroke-linecap="round"
          stroke-linejoin="round"
          aria-hidden="true"
        >
          <path d="M3 8.5l3.2 3.2L13 4.8" />
        </svg>
        <v-icon
          v-else-if="option.value === modelValue"
          :icon="Check"
          size="20"
          class="ui-select__check"
          aria-hidden="true"
        />
      </li>
    </ul>
  </div>
</template>

<style scoped>
.ui-select {
  position: relative;
  display: inline-block;
  flex: 0 0 auto;
}

.ui-select__field {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  box-sizing: border-box;
  width: 160px;
  height: var(--field-h);
  padding: 0 10px 0 14px;
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: var(--field-bg);
  color: var(--ink);
  font-size: var(--fs-body);
  text-align: left;
  cursor: pointer;
}

.ui-select__field--open {
  border-color: var(--accent-strong);
}

.ui-select__text {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ui-select__chevron {
  flex: 0 0 auto;
  color: var(--ink);
  transition: transform 0.15s;
}

.ui-select__chevron--open {
  transform: rotate(180deg);
}

.ui-select__list {
  position: absolute;
  top: 100%;
  left: 0;
  z-index: 20;
  box-sizing: border-box;
  min-width: 100%;
  width: max-content;
  max-width: calc(100vw - 32px);
  margin: 4px 0 0;
  padding: 4px 0;
  list-style: none;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
  /* 활성 항목이 초점 표시를 대신한다 */
  outline: none;
}

.ui-select__list--end {
  left: auto;
  right: 0;
}

.ui-select__option {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-height: var(--field-h);
  padding: 0 14px;
  color: var(--ink);
  font-size: var(--fs-body);
  white-space: nowrap;
  cursor: pointer;
}

.ui-select__option--active,
.ui-select__option:hover {
  background: var(--teal-50);
}

.ui-select__option--selected {
  color: var(--accent-deep);
  font-weight: 500;
}

/* FR-MYPAGE-01.22 테두리형 (3차 시안 Z12): 흰 바탕 + 1px --border, 모서리 6, 높이 38, 폭 150 */
.ui-select--outlined {
  display: block;
  width: var(--ui-select-w, 150px);
}

.ui-select--outlined .ui-select__field {
  gap: 6px;
  width: 100%;
  height: 38px;
  padding: 0 10px 0 12px;
  border-color: var(--border);
  border-radius: var(--radius-md);
  background: var(--white);
  font-size: 14px;
}

.ui-select--outlined .ui-select__field--open {
  border-color: var(--accent-strong);
  box-shadow: 0 0 0 3px color-mix(in srgb, var(--accent) 18%, transparent);
}

.ui-select__field-label {
  flex: 0 0 auto;
  color: var(--mute);
  font-size: 12px;
  line-height: 1;
}

.ui-select--outlined .ui-select__text {
  flex: 1 1 auto;
  min-width: 0;
  font-weight: 700;
}

.ui-select__chevron--svg {
  color: var(--accent);
}

.ui-select--outlined .ui-select__list {
  margin-top: 8px;
  width: 100%;
  min-width: 0;
  max-width: none;
  padding: 7px;
  border: 1px solid var(--teal-100);
  border-radius: 8px;
  box-shadow: 0 8px 24px rgba(14, 138, 156, 0.14);
}

.ui-select--outlined .ui-select__option {
  min-height: 34px;
  padding: 0 10px;
  border-radius: var(--radius-md);
  font-size: 14px;
}

.ui-select--outlined .ui-select__option--selected {
  color: var(--accent-deep);
  font-weight: 700;
}

.ui-select--outlined .ui-select__check {
  flex: 0 0 auto;
}

@media (prefers-reduced-motion: reduce) {
  .ui-select__chevron {
    transition: none;
  }
}
</style>
