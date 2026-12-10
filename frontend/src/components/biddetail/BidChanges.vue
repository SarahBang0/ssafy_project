<script setup>
// FR-BID-05 공고 상세 「변경 내역」 (와이어프레임 B3). 최근 변경이 위.
// 다 불러오면 loaded({ latestChangedAt })를 올린다 (머리의 「변경됨」 배지가 쓴다).
// 비교 항목이 그대로인 차수(changes: [])는 넣지 않는다: 목록 배지와 같은 기준 (정한 것 1번).
// FR-AI-06.6: 차수마다 바뀐 값 줄 아래에 AI 해설 한 칸 (steps[].explanation, AI.md 06.6). 글자로만 넣는다 (v-html 없음).
//   explanation은 서버 FR-AI-06.5(#1185) 응답 { text, madeAt }(+09:00) 그대로다 (12/10 로컬 서버로 확인).
import { computed, nextTick, ref, shallowRef, watch } from 'vue'

import { getBidChanges } from '@/api/bidChanges'
import RetryNotice from '@/components/RetryNotice.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import { formatCollectedAt, formatExactTime } from '@/utils/dateText'
import { formatWon } from '@/utils/moneyText'

const LABELS = {
  CLOSE_AT: '입찰 마감',
  OPEN_AT: '개찰 일시',
  ESTIMATED_PRICE: '추정가격',
  BUDGET_AMOUNT: '배정예산',
  TITLE: '공고명',
  ATTACHMENT_REMOVED: '첨부 삭제',
  ATTACHMENT_ADDED: '첨부 추가',
}
const TIME_TYPES = ['CLOSE_AT', 'OPEN_AT']
const MONEY_TYPES = ['ESTIMATED_PRICE', 'BUDGET_AMOUNT']

const props = defineProps({
  bidNo: { type: String, required: true },
  // 공고 상세의 status가 CANCELED인지 (05.6 수용 기준 8번): 맨 위에 「취소된 공고입니다」 한 줄
  canceled: { type: Boolean, default: false },
})
const emit = defineEmits(['loaded'])

const body = shallowRef(null)
const failed = ref(false)
let latest = 0

// 「12/03」 · 「12/05 18:00」
const shortDate = (value) => formatExactTime(value)?.slice(5, 10).replace('.', '/') ?? ''
const shortTime = (value) => `${shortDate(value)} ${formatExactTime(value)?.slice(11) ?? ''}`.trim()

function valueText(type, value) {
  if (value === null || value === undefined || value === '') return '없음'
  if (TIME_TYPES.includes(type)) return formatExactTime(value) ? shortTime(value) : value
  if (MONEY_TYPES.includes(type)) {
    const amount = Number(value)
    return Number.isFinite(amount) ? formatWon(amount) : value
  }
  return value
}

function changeText({ type, oldValue, newValue }) {
  if (type === 'ATTACHMENT_ADDED') return valueText(type, newValue)
  if (type === 'ATTACHMENT_REMOVED') return valueText(type, oldValue)
  return `${valueText(type, oldValue)} → ${valueText(type, newValue)}`
}

const rows = computed(() =>
  [...(body.value?.steps ?? [])]
    .sort((a, b) => String(b.bidNoticeOrd).localeCompare(String(a.bidNoticeOrd)))
    .flatMap((step) => {
      const date = shortDate(step.changedAt)
      if (!step.changes?.length) {
        return [
          {
            key: step.bidNoticeOrd,
            date,
            label: `차수 ${step.bidNoticeOrd}`,
            text: '비교한 항목은 그대로입니다',
          },
        ]
      }
      const changed = step.changes.map((change, index) => ({
        key: `${step.bidNoticeOrd}-${index}`,
        date,
        label: LABELS[change.type] ?? change.type,
        text: changeText(change),
      }))
      const note = explanationOf(step)
      return note
        ? [
            ...changed,
            { key: `${step.bidNoticeOrd}-note`, note: true, ord: step.bidNoticeOrd, ...note },
          ]
        : changed
    }),
)

// 해설: text가 비지 않은 글자일 때만. 만든 시각은 읽을 수 있을 때만 붙인다
function explanationOf(step) {
  const explanation = step.explanation
  if (!explanation || typeof explanation !== 'object') return null
  const { text, madeAt } = explanation
  if (typeof text !== 'string' || !text.trim()) return null
  const madeText = formatCollectedAt(madeAt)
  return { text: text.trim(), madeAt: madeText ? madeAt : null, madeText }
}

// 머리 건수: 바뀐 값 줄만 센다 (해설 칸은 세지 않는다)
const changeCount = computed(() => rows.value.filter((row) => !row.note).length)

async function load() {
  const seq = ++latest
  body.value = null
  failed.value = false
  try {
    const result = await getBidChanges(props.bidNo)
    if (seq !== latest) return
    body.value = result
    const steps = result.steps ?? []
    const times = steps
      .filter((step) => step.changes?.length > 0)
      .map((step) => step.changedAt)
      .filter(Boolean)
      .sort()
    emit('loaded', { latestChangedAt: times.at(-1) ?? null })
    // 목록의 「변경됨」 배지로 들어오면 (#bid-changes) 다 그린 뒤 이 구역으로 내려간다
    if (window.location.hash === '#bid-changes') {
      await nextTick()
      document.getElementById('bid-changes')?.scrollIntoView?.({ block: 'start' })
    }
  } catch {
    if (seq === latest) failed.value = true
  }
}
watch(() => props.bidNo, load, { immediate: true })

const collectedText = computed(() => formatCollectedAt(body.value?.collectedAt))
</script>

<template>
  <section id="bid-changes" class="bid-changes" aria-label="변경 내역">
    <UiSectionHead title="변경 내역" :count="body ? changeCount : null" />
    <p v-if="canceled" class="bid-changes__canceled" data-testid="bid-changes-canceled">
      취소된 공고입니다
    </p>
    <RetryNotice v-if="failed" message="변경 내역을 불러오지 못했습니다" @retry="load" />
    <p v-else-if="!body" role="status" class="ui-sub">불러오는 중입니다</p>
    <template v-else>
      <ul class="ui-list">
        <li v-if="rows.length === 0" class="bid-changes__row ui-sub">변경된 내용이 없습니다</li>
        <template v-for="row in rows" :key="row.key">
          <li v-if="row.note" class="bid-changes__note-row" data-testid="bid-change-note">
            <div class="bid-changes__note">
              <span class="bid-changes__note-chip"
                >AI 해설<span class="d-sr-only"> 차수 {{ row.ord }}</span></span
              >
              <p class="bid-changes__note-text">{{ row.text }}</p>
              <time v-if="row.madeText" class="bid-changes__note-time" :datetime="row.madeAt">{{
                row.madeText
              }}</time>
            </div>
          </li>
          <li v-else class="bid-changes__row">
            <span class="ui-mute">{{ row.date }}</span>
            <strong>{{ row.label }}</strong>
            <span class="bid-changes__text">{{ row.text }}</span>
          </li>
        </template>
      </ul>
      <p class="text-caption ui-sub mt-2">
        나라장터 차수 기준<template v-if="collectedText"> · {{ collectedText }}</template>
      </p>
    </template>
  </section>
</template>

<style scoped>
.bid-changes__canceled {
  margin-bottom: 8px;
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  background: var(--warn-bg);
  font-size: var(--fs-small);
  font-weight: 700;
}

.bid-changes__row {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  padding: 12px 10px;
  font-size: var(--fs-small);
}

.bid-changes__text {
  min-width: 0;
  overflow-wrap: anywhere;
}

/* FR-AI-06.6 AI 해설 칸: 그 차수 바뀐 값 줄 아래, 옅은 청록 바탕. 위 줄의 구분선은 빼서 한 묶음으로 보이게 */
.bid-changes__row:has(+ .bid-changes__note-row) {
  border-bottom: 0;
}

.bid-changes__note-row {
  padding: 0 10px 12px;
}

.bid-changes__note {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 6px;
  padding: 12px 14px;
  border-radius: var(--radius-md);
  background: var(--accent-soft);
  /* FR-BID-01.32 5(D2): AI 해설 상자는 바깥 그림자 없이 안쪽 하이라이트 · 그늘만 */
  box-shadow: var(--ai-bevel-inset);
}

.bid-changes__note-chip {
  padding: 1px 8px;
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--accent-deep);
  font-size: var(--fs-chip);
  font-weight: 700;
  line-height: 1.5;
}

.bid-changes__note-text {
  margin: 0;
  color: var(--ink);
  font-size: var(--fs-small);
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.bid-changes__note-time {
  /* --mute는 옅은 청록 위에서 대비가 3:1 남짓이라 --sub (약 5:1) */
  color: var(--sub);
  font-size: var(--fs-meta);
}
</style>
