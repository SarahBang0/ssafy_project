<script setup>
// 정렬 칸 「최신순 ▾」 (FR-BID-01.39): 160×40 --bg 칸 + 흰 목록. 직접 만든 listbox다.
// v-model(값) · options [{ value, label }] · label(읽기 프로그램용 이름). 바뀌면 update:modelValue만 알리고 적용은 부모 몫이다.
// 키보드: 칸에서 Enter · Space · ↓로 열면 고른 항목이 활성, ↑↓로 옮기고(끝에서 멈춤) Enter로 고른다. Esc는 고르지 않고 닫는다.
import { computed, nextTick, onBeforeUnmount, ref, useId, watch } from 'vue'

const props = defineProps({
  modelValue: { type: String, required: true },
  options: { type: Array, required: true },
  label: { type: String, default: '정렬' },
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
  <div ref="root" class="ui-select" @focusout="onFocusout">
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
      <span class="ui-select__text">{{ selectedLabel }}</span>
      <v-icon
        icon="mdi-chevron-down"
        size="20"
        class="ui-select__chevron"
        :class="{ 'ui-select__chevron--open': open }"
        aria-hidden="true"
      />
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
        <v-icon
          v-if="option.value === modelValue"
          icon="mdi-check"
          size="18"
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
  background: var(--bg);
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
  color: var(--mute);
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

@media (prefers-reduced-motion: reduce) {
  .ui-select__chevron {
    transition: none;
  }
}
</style>
