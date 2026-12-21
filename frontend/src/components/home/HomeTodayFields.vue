<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import UiMoreLink from '@/components/ui/UiMoreLink.vue'

// FR-BID-01.33 5(배포 검수 7, 시안 377:10569): 홈 「오늘 올라온 공고」 구역의 분야 카드.
// 왼쪽 분야 카드 3장 = 홈 응답 today.fields(오늘 건수 많은 중분류 3개 · 이름 · 건수),
// 오른쪽 = 고른 분야의 오늘 최신 공고 4줄(그 분야 items 앞 4개, FR-BID-01.36 H3: 5 → 4). 줄 모양은 부모가 rows 슬롯으로 그린다.
// 3초마다 다음 분야로(H3: 5 → 3.5초, X1 FR-BID-01.42: 3.5 → 3초, 마지막 다음은 처음), 오른쪽 목록은 아래에서 떠오르듯 바뀐다
// (고른 칸이 0.25초 동안 떠오르고 나가는 칸은 위로 사라진다. 처음 그릴 때는 떠오르지 않고 동작 줄이기면 움직임이 없다).
// H3: 왼쪽 분야 카드 묶음은 오른쪽 4줄 높이에 맞춰 늘어난다(카드 3장이 높이를 나눠 가짐). 마우스 · 초점이 구역 안이거나
// 동작 줄이기 · 탭이 안 보일 때는 넘기지 않는다. 분야가 없으면(빈 배열) fallback 슬롯(오늘 공고 3줄)을 보인다.
// BUG-1707: 분야마다 목록 칸(.today-fields__rows)을 모두 그려 같은 칸에 겹치고 고른 칸만 보인다. 한 칸만 그리면 분야 줄 수(0~4)·제목 줄 수에 따라
// 칸 높이가 달라져 분야가 바뀔 때 아래 구역이 튀므로, 칸 높이를 가장 높은 목록에 고정한다. 안 보이는 칸은 inert · aria-hidden이다.
// BUG-1349: 전에는 분류 목록(마감 전 전체 건수) · 검색 API를 따로 불러 카드 건수가 오늘 건수보다 컸다. 이제 부모가 today.fields를 prop으로 넘기고 따로 부르지 않는다.
const props = defineProps({
  // 홈 응답 today.fields: [{ name, count, items }] (건수 많은 순 · items 오늘 최신순). 없으면 빈 배열.
  fields: { type: Array, default: () => [] },
})
const emit = defineEmits(['change'])

const ROW_COUNT = 4
const AUTO_MS = 3000

const selected = ref(0)
// 분야가 한 번이라도 바뀐 뒤에만 목록이 떠오른다 (처음 그릴 때는 움직이지 않는다)
const moved = ref(false)
watch(selected, () => {
  moved.value = true
})

// 칸마다 그 분야 앞 4줄 (고른 분야의 줄 = currentItems와 같다)
const rowsOf = (field) => (field.items ?? []).slice(0, ROW_COUNT)

const current = computed(() => props.fields[selected.value] ?? null)
const currentItems = computed(() => (current.value?.items ?? []).slice(0, ROW_COUNT))

// 부모에게 지금 분야와 그 줄을 알린다 (변경됨 배지. FR-BID-01.41부터 「전체 공고 보기 →」 주소는 분야를 따르지 않는다)
watch(
  () => [current.value?.name, currentItems.value],
  () =>
    emit('change', {
      category: current.value?.name ?? null,
      items: currentItems.value,
    }),
  { immediate: true },
)

// 자동 넘김: 멈출 이유가 없을 때만 3초 뒤 다음 분야. 이유가 바뀌거나 직접 고르면 처음부터 센다
let hover = false
let focused = false
let timer = null
const reduced = ref(false)
// 진행선을 처음부터 다시 그리게 하는 열쇠
const round = ref(0)
const running = ref(false)
const canRun = () =>
  props.fields.length > 1 && !hover && !focused && !reduced.value && !document.hidden

function reschedule() {
  clearTimeout(timer)
  timer = null
  running.value = canRun()
  round.value += 1
  if (!running.value) return
  timer = setTimeout(() => {
    selected.value = (selected.value + 1) % props.fields.length
    reschedule()
  }, AUTO_MS)
}

function choose(index) {
  selected.value = index
  reschedule()
}

// 분야 카드 사이 ←/→ · Home/End (탭 목록 키보드)
const tabRefs = ref([])
function onTabKeydown(event, index) {
  const last = props.fields.length - 1
  const next = {
    ArrowRight: index === last ? 0 : index + 1,
    ArrowDown: index === last ? 0 : index + 1,
    ArrowLeft: index === 0 ? last : index - 1,
    ArrowUp: index === 0 ? last : index - 1,
    Home: 0,
    End: last,
  }[event.key]
  if (next === undefined) return
  event.preventDefault()
  choose(next)
  tabRefs.value[next]?.focus()
}

function setHover(value) {
  hover = value
  reschedule()
}
function onFocusIn() {
  focused = true
  reschedule()
}
function onFocusOut(event) {
  focused = event.currentTarget.contains(event.relatedTarget)
  reschedule()
}

// 홈 데이터를 다시 받아 분야가 바뀌면 처음 분야로 돌리고 3초를 다시 센다
watch(
  () => props.fields,
  () => {
    selected.value = 0
    reschedule()
  },
)

let motionQuery = null
const onMotionChange = (event) => {
  reduced.value = event.matches
  reschedule()
}

onMounted(() => {
  motionQuery = window.matchMedia?.('(prefers-reduced-motion: reduce)') ?? null
  reduced.value = motionQuery?.matches ?? false
  motionQuery?.addEventListener?.('change', onMotionChange)
  document.addEventListener('visibilitychange', reschedule)
  reschedule()
})

onBeforeUnmount(() => {
  clearTimeout(timer)
  motionQuery?.removeEventListener?.('change', onMotionChange)
  document.removeEventListener('visibilitychange', reschedule)
})
</script>

<template>
  <div>
    <div
      v-if="fields.length"
      class="today-fields"
      data-testid="today-fields"
      @pointerenter="setHover(true)"
      @pointerleave="setHover(false)"
      @focusin="onFocusIn"
      @focusout="onFocusOut"
    >
      <div class="today-fields__side">
        <div class="today-fields__tabs" role="tablist" aria-label="분야">
          <button
            v-for="(field, index) in fields"
            :id="`today-field-${index}`"
            :key="field.name"
            ref="tabRefs"
            type="button"
            role="tab"
            class="today-fields__tab"
            :class="{ 'today-fields__tab--on': index === selected }"
            :aria-selected="index === selected ? 'true' : 'false'"
            aria-controls="today-fields-panel"
            :tabindex="index === selected ? 0 : -1"
            data-testid="today-field"
            @click="choose(index)"
            @keydown="onTabKeydown($event, index)"
          >
            <span class="today-fields__name">{{ field.name }}</span>
            <span class="today-fields__count ui-num"
              >{{ field.count.toLocaleString('ko-KR') }}건</span
            >
            <span
              v-if="index === selected && running"
              :key="round"
              class="today-fields__progress"
              aria-hidden="true"
            />
          </button>
        </div>
        <p v-if="!reduced" class="today-fields__hint">
          3초마다 자동 전환 · 마우스를 올리면 멈춥니다
        </p>
      </div>

      <div
        id="today-fields-panel"
        role="tabpanel"
        class="today-fields__panel"
        :class="{ 'today-fields__panel--moved': moved }"
        :aria-labelledby="`today-field-${selected}`"
      >
        <div
          v-for="(field, index) in fields"
          :key="field.name"
          class="today-fields__rows"
          :class="{ 'today-fields__rows--on': index === selected }"
          :inert="index === selected ? null : ''"
          :aria-hidden="index === selected ? null : 'true'"
        >
          <p v-if="rowsOf(field).length === 0" class="today-fields__empty">
            이 분야에 오늘 올라온 공고가 없습니다
          </p>
          <slot v-else name="rows" :items="rowsOf(field)" />
        </div>
        <!-- FR-BID-01.41 4(L4 · P8): 오른쪽 목록 아래 「이 분야 전체 보기 →」. 누르면 공고 검색에 그 중분류를 건다 -->
        <UiMoreLink
          :to="{ path: '/bids', query: { category: current.name } }"
          class="today-fields__all"
          data-testid="today-field-all"
          >이 분야 전체 보기</UiMoreLink
        >
      </div>
    </div>
    <slot v-else name="fallback" />
  </div>
</template>

<style scoped>
/* 시안 377:10569: 왼쪽 분야 카드 열(약 190) · 오른쪽 목록 */
.today-fields {
  display: grid;
  grid-template-columns: minmax(160px, 216px) minmax(0, 1fr);
  gap: 36px;
  /* FR-BID-01.36 H3: 왼쪽 분야 카드 묶음을 오른쪽 4줄 높이에 맞춘다 */
  align-items: stretch;
}

/* 안내 글은 묶음 아래에 따로 띄워 묶음 높이(= 오른쪽 목록 높이)에 들어가지 않게 한다 */
.today-fields__side {
  position: relative;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.today-fields__tabs {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
}

/* 고르지 않은 분야: 왼쪽 가는 선 · 회색 글자. 고른 분야: 흰 카드 · 왼쪽 청록 선 · 아래 진행선 */
.today-fields__tab {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  /* H3: 세 카드가 묶음 높이를 똑같이 나누고 글자는 카드 세로 가운데 */
  flex: 1 1 0;
  justify-content: center;
  gap: 4px;
  width: 100%;
  padding: 18px 20px;
  border: 0;
  border-left: 3px solid var(--line);
  border-radius: 0;
  background: none;
  color: var(--placeholder);
  text-align: left;
  cursor: pointer;
  transition:
    background-color 0.2s ease,
    color 0.2s ease;
}

.today-fields__tab--on {
  border-left-color: var(--accent-strong);
  border-radius: 0 var(--radius-sm) var(--radius-sm) 0;
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
}

.today-fields__tab:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: -2px;
}

.today-fields__name {
  max-width: 100%;
  font-size: var(--fs-small);
  font-weight: 500;
  overflow-wrap: anywhere;
}

.today-fields__tab:not(.today-fields__tab--on) .today-fields__name {
  color: var(--sub);
}

.today-fields__count {
  font-size: var(--fs-band-title);
  font-weight: 700;
  line-height: 1.2;
}

/* 진행선: 카드 아래 끝, 청록 그라데이션 · 끝에 빛 */
.today-fields__progress {
  position: absolute;
  bottom: 0;
  left: 0;
  height: 2px;
  background: linear-gradient(to right, var(--accent-soft), var(--accent));
  box-shadow: var(--shadow-progress-glow);
  /* 자동 넘김 3초(AUTO_MS, FR-BID-01.42)와 같은 길이 */
  animation: today-fields-progress 3s linear forwards;
}

@keyframes today-fields-progress {
  from {
    width: 0;
  }

  to {
    width: 100%;
  }
}

.today-fields__hint {
  position: absolute;
  top: 100%;
  left: 0;
  margin-top: 14px;
  /* 묶음 폭(216)보다 조금 길어도 한 줄 (오른쪽 목록과의 간격 안으로 넘친다) */
  white-space: nowrap;
  color: var(--mute);
  font-size: calc(var(--fs-small) - 2px);
}

.today-fields__panel {
  position: relative;
  /* BUG-1707: 분야마다 목록 칸을 한 칸에 겹쳐 두어 칸 높이 = 가장 높은 목록. 줄 4개 높이 아래로는 줄지 않는다 */
  display: grid;
  min-width: 0;
  min-height: calc(var(--bid-row-min, 124px) * 4);
  border-top: 1px solid var(--line);
}

.today-fields__rows {
  grid-area: 1 / 1;
  min-width: 0;
}

/* 고르지 않은 칸: 자리는 지키고 보이지 않는다. 나갈 때는 위로 사라진 뒤(0.25초) 숨는다 */
.today-fields__rows:not(.today-fields__rows--on) {
  visibility: hidden;
  opacity: 0;
  transform: translateY(-8px);
  transition:
    opacity 0.25s ease,
    transform 0.25s ease,
    visibility 0s linear 0.25s;
}

/* 분야가 바뀐 뒤 새로 고른 칸은 아래에서 떠오른다 */
.today-fields__panel--moved .today-fields__rows--on {
  animation: today-fields-rise 0.25s ease;
}

@keyframes today-fields-rise {
  from {
    opacity: 0;
    transform: translateY(16px);
  }

  to {
    opacity: 1;
    transform: translateY(0);
  }
}

/* 목록 바로 아래. 왼쪽 분야 카드 묶음 높이(= 목록 높이)에 들어가지 않게 안내 글처럼 따로 띄운다 */
.today-fields__all {
  position: absolute;
  top: 100%;
  left: 0;
  margin-top: 14px;
  font-size: var(--fs-small);
}

.today-fields__empty {
  padding: 32px 0;
  color: var(--sub);
  font-size: var(--fs-body);
  text-align: center;
}

@media (prefers-reduced-motion: reduce) {
  .today-fields__rows:not(.today-fields__rows--on),
  .today-fields__tab {
    transition: none;
  }

  .today-fields__panel--moved .today-fields__rows--on {
    animation: none;
  }
}

/* 600 미만: 분야 카드가 위에 가로 3칸, 목록이 아래 */
@media (max-width: 599.98px) {
  .today-fields {
    grid-template-columns: minmax(0, 1fr);
    gap: 20px;
  }

  .today-fields__panel {
    min-height: 0;
  }

  .today-fields__tabs {
    flex-direction: row;
  }

  .today-fields__side {
    display: block;
  }

  .today-fields__tab {
    flex: 1 1 0;
    min-width: 0;
    padding: 12px 10px;
    border-left: 0;
    border-bottom: 3px solid var(--line);
  }

  .today-fields__tab--on {
    border-bottom-color: var(--accent-strong);
    border-radius: var(--radius-sm) var(--radius-sm) 0 0;
  }

  .today-fields__name {
    font-size: calc(var(--fs-small) - 2px);
  }

  .today-fields__count {
    font-size: var(--fs-section);
  }

  .today-fields__hint {
    display: none;
  }
}
</style>
