<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'

import { searchBids } from '@/api/bids'
import { getCategories } from '@/api/categories'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'

// FR-BID-01.33 5(배포 검수 7, 시안 377:10569): 홈 「오늘 올라온 공고」 구역의 분야 카드.
// 왼쪽 분야 카드 3장 = 분류 목록(GET /api/bids/categories)에서 마감 전 건수가 많은 중분류 3개(이름 · 건수),
// 오른쪽 = 고른 분야의 최신 공고 4줄(GET /api/bids?category=&sort=latest&size=4, FR-BID-01.36 H3: 5 → 4). 줄 모양은 부모가 rows 슬롯으로 그린다.
// 3초마다 다음 분야로(H3: 5 → 3.5초, X1 FR-BID-01.42: 3.5 → 3초, 마지막 다음은 처음), 오른쪽 목록은 아래에서 떠오르듯 바뀐다.
// H3: 왼쪽 분야 카드 묶음은 오른쪽 4줄 높이에 맞춰 늘어난다(카드 3장이 높이를 나눠 가짐). 마우스 · 초점이 구역 안이거나
// 동작 줄이기 · 탭이 안 보일 때는 넘기지 않는다. 분류 목록을 아직 못 받았거나 실패 · 비면 fallback 슬롯(오늘 공고 3줄)을 보인다.
// 서버가 「오늘 올라온 공고」의 분야별 건수를 주지 않아, 건수는 분류 목록의 마감 전 건수다 (backlog).
const emit = defineEmits(['change'])

const FIELD_COUNT = 3
const ROW_COUNT = 4
const AUTO_MS = 3000

const fields = ref([])
// 분류 목록을 불러오는 중인가 (그동안은 분야 카드 · 줄 자리 뼈대)
const loadingFields = ref(true)
// 응답이 오기 전에 화면을 떠났으면 타이머 · 상태를 더 만들지 않는다
let alive = true
const selected = ref(0)
// 분야 이름 → { status: 'loading' | 'ready' | 'error', items }
const lists = reactive({})

const current = computed(() => fields.value[selected.value] ?? null)
const currentList = computed(() => (current.value ? lists[current.value.name] : null))

async function loadList(name) {
  lists[name] = { status: 'loading', items: [] }
  try {
    const page = await searchBids({ category: name, sort: 'latest', page: 1, size: ROW_COUNT })
    if (!alive) return
    lists[name] = { status: 'ready', items: (page?.items ?? []).slice(0, ROW_COUNT) }
  } catch {
    if (alive) lists[name] = { status: 'error', items: [] }
  }
}

async function loadFields() {
  try {
    const data = await getCategories()
    const all = (data?.groups ?? []).flatMap((group) => group.categories ?? [])
    fields.value = all
      .filter((field) => field?.name && field.count > 0)
      .sort((a, b) => b.count - a.count)
      .slice(0, FIELD_COUNT)
  } catch {
    fields.value = []
  }
  if (!alive) return
  loadingFields.value = false
  // 세 분야 줄을 한 번에 받아 두고, 분야를 다시 고를 때는 받아 둔 줄을 쓴다
  fields.value.forEach((field) => loadList(field.name))
  reschedule()
}

// 부모에게 지금 분야와 그 줄을 알린다 (변경됨 배지. FR-BID-01.41부터 「전체 공고 보기 →」 주소는 분야를 따르지 않는다)
watch(
  () => [current.value?.name, currentList.value?.items],
  () =>
    emit('change', {
      category: current.value?.name ?? null,
      items: currentList.value?.items ?? [],
    }),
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
  fields.value.length > 1 && !hover && !focused && !reduced.value && !document.hidden

function reschedule() {
  clearTimeout(timer)
  timer = null
  if (!alive) return
  running.value = canRun()
  round.value += 1
  if (!running.value) return
  timer = setTimeout(() => {
    selected.value = (selected.value + 1) % fields.value.length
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
  const last = fields.value.length - 1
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
  loadFields()
})

onBeforeUnmount(() => {
  alive = false
  clearTimeout(timer)
  motionQuery?.removeEventListener?.('change', onMotionChange)
  document.removeEventListener('visibilitychange', reschedule)
})
</script>

<template>
  <div>
    <!-- 분류 목록을 불러오는 중: 분야 카드 3칸 · 줄 4칸 뼈대 -->
    <div
      v-if="loadingFields"
      class="today-fields"
      aria-hidden="true"
      data-testid="today-fields-loading"
    >
      <div class="today-fields__tabs">
        <v-skeleton-loader
          v-for="n in FIELD_COUNT"
          :key="n"
          boilerplate
          type="list-item-two-line"
          color="transparent"
          class="bid-card-skeleton today-fields__tab-skeleton"
        />
      </div>
      <div class="today-fields__panel">
        <v-skeleton-loader
          v-for="n in ROW_COUNT"
          :key="n"
          boilerplate
          type="list-item-two-line"
          color="transparent"
          class="bid-card-skeleton today-fields__row-skeleton"
        />
      </div>
    </div>
    <div
      v-else-if="fields.length"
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
        :aria-labelledby="`today-field-${selected}`"
      >
        <Transition name="today-fields-rise" mode="out-in">
          <div :key="current.name" class="today-fields__rows">
            <div
              v-if="!currentList || currentList.status === 'loading'"
              class="today-fields__loading"
              aria-hidden="true"
            >
              <v-skeleton-loader
                v-for="n in ROW_COUNT"
                :key="n"
                boilerplate
                type="list-item-two-line"
                color="transparent"
                class="bid-card-skeleton today-fields__row-skeleton"
              />
            </div>
            <div v-else-if="currentList.status === 'error'" class="today-fields__empty">
              <p>공고를 불러오지 못했습니다</p>
              <v-btn
                variant="outlined"
                class="today-fields__retry"
                data-testid="today-field-retry"
                @click="loadList(current.name)"
              >
                다시 시도
              </v-btn>
            </div>
            <p v-else-if="currentList.items.length === 0" class="today-fields__empty">
              이 분야에 마감 전 공고가 없습니다
            </p>
            <slot v-else name="rows" :items="currentList.items" />
          </div>
        </Transition>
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
  min-width: 0;
  border-top: 2px solid var(--ink);
}

/* 목록 바로 아래. 왼쪽 분야 카드 묶음 높이(= 목록 높이)에 들어가지 않게 안내 글처럼 따로 띄운다 */
.today-fields__all {
  position: absolute;
  top: 100%;
  left: 0;
  margin-top: 14px;
  font-size: var(--fs-small);
}

.today-fields__tab-skeleton {
  border-left: 3px solid var(--line);
}

.today-fields__row-skeleton {
  border-bottom: 1px solid var(--line);
}

.today-fields__empty {
  padding: 32px 0;
  color: var(--sub);
  font-size: var(--fs-body);
  text-align: center;
}

.today-fields__retry {
  margin-top: 12px;
}

/* 분야가 바뀌면 오른쪽 목록이 아래에서 떠오른다 */
.today-fields-rise-enter-active,
.today-fields-rise-leave-active {
  transition:
    opacity 0.25s ease,
    transform 0.25s ease;
}

.today-fields-rise-enter-from {
  opacity: 0;
  transform: translateY(16px);
}

.today-fields-rise-leave-to {
  opacity: 0;
  transform: translateY(-8px);
}

@media (prefers-reduced-motion: reduce) {
  .today-fields-rise-enter-active,
  .today-fields-rise-leave-active,
  .today-fields__tab {
    transition: none;
  }
}

/* 600 미만: 분야 카드가 위에 가로 3칸, 목록이 아래 */
@media (max-width: 599.98px) {
  .today-fields {
    grid-template-columns: minmax(0, 1fr);
    gap: 20px;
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
