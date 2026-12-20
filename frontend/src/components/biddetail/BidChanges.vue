<script setup>
// FR-BID-05 공고 상세 「변경 내역」 (와이어프레임 B3). 최근 변경이 위.
// 다 불러오면 loaded({ latestChangedAt })를 올린다 (머리의 「변경됨」 배지가 쓴다).
// 비교 항목이 그대로인 차수(changes: [])는 넣지 않는다: 목록 배지와 같은 기준 (정한 것 1번).
// FR-AI-06.6: 차수마다 바뀐 값 줄 아래에 AI 해설 한 칸 (steps[].explanation, AI.md 06.6). 글자로만 넣는다 (v-html 없음).
//   explanation은 서버 FR-AI-06.5(#1185) 응답 { text, madeAt }(+09:00) 그대로다 (12/10 로컬 서버로 확인).
// FR-BID-03.20 3번(배포 검수 47): 차수 안에서 날짜 · 시간 변경을 앞에, 첨부 변경은 「3개 삭제 · 1개 추가」 한 줄로 묶고
//   「파일 보기」로 펼친다. 바뀐 뒤 값은 청록. 아래 「나라장터 차수 기준 · 시각」 줄은 없다(기준 시각은 정보 상자에 있다).
import { computed, nextTick, reactive, ref, shallowRef, watch } from 'vue'

import { getBidChanges } from '@/api/bidChanges'
import RetryNotice from '@/components/RetryNotice.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import { formatCollectedAt, formatExactTime } from '@/utils/dateText'
import { formatWon } from '@/utils/moneyText'
import { ChevronDown, ChevronUp } from '@lucide/vue'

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
const FILE_TYPES = ['ATTACHMENT_REMOVED', 'ATTACHMENT_ADDED']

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

// 날짜 · 시간 → 그 밖의 값 순서 (같은 무리 안에서는 받은 순서)
const rank = (type) => (TIME_TYPES.includes(type) ? 0 : 1)

// 첨부 변경 묶음: 「3개 삭제 · 1개 추가」와 펼칠 파일 줄들
function fileGroup(changes, ord, date) {
  const removed = changes.filter((change) => change.type === 'ATTACHMENT_REMOVED')
  const added = changes.filter((change) => change.type === 'ATTACHMENT_ADDED')
  const summary = [
    removed.length ? `${removed.length}개 삭제` : '',
    added.length ? `${added.length}개 추가` : '',
  ]
    .filter(Boolean)
    .join(' · ')
  return {
    key: `${ord}-files`,
    date,
    label: '첨부 변경',
    summary,
    weight: changes.length,
    files: [
      ...removed.map((change) => ({ kind: '삭제', name: valueText(change.type, change.oldValue) })),
      ...added.map((change) => ({ kind: '추가', name: valueText(change.type, change.newValue) })),
    ],
  }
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
      const values = step.changes
        .filter((change) => !FILE_TYPES.includes(change.type))
        .sort((a, b) => rank(a.type) - rank(b.type))
        .map((change, index) => ({
          key: `${step.bidNoticeOrd}-${index}`,
          date,
          label: LABELS[change.type] ?? change.type,
          before: valueText(change.type, change.oldValue),
          after: valueText(change.type, change.newValue),
        }))
      const fileChanges = step.changes.filter((change) => FILE_TYPES.includes(change.type))
      const changed = fileChanges.length
        ? [...values, fileGroup(fileChanges, step.bidNoticeOrd, date)]
        : values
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

// 머리 건수: 바뀐 값 줄만 센다 (해설 칸은 세지 않는다). 첨부 묶음은 묶인 변경 수만큼 센다
const changeCount = computed(() =>
  rows.value.filter((row) => !row.note).reduce((sum, row) => sum + (row.weight ?? 1), 0),
)

// 펼친 첨부 묶음 (key → true)
const openFiles = reactive({})

async function load() {
  const seq = ++latest
  body.value = null
  failed.value = false
  Object.keys(openFiles).forEach((key) => delete openFiles[key])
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
          <li v-else-if="row.files" class="bid-changes__row bid-changes__row--files">
            <span class="ui-mute">{{ row.date }}</span>
            <strong>{{ row.label }}</strong>
            <span class="bid-changes__text">{{ row.summary }}</span>
            <button
              type="button"
              class="bid-changes__toggle"
              data-testid="bid-change-files-toggle"
              :aria-expanded="openFiles[row.key] ? 'true' : 'false'"
              :aria-controls="`bid-change-files-${row.key}`"
              @click="openFiles[row.key] = !openFiles[row.key]"
            >
              {{ openFiles[row.key] ? '접기' : '파일 보기' }}
              <v-icon
                :icon="openFiles[row.key] ? ChevronUp : ChevronDown"
                size="20"
                aria-hidden="true"
              />
            </button>
            <ul
              v-if="openFiles[row.key]"
              :id="`bid-change-files-${row.key}`"
              class="bid-changes__files"
              data-testid="bid-change-files"
            >
              <li
                v-for="(file, index) in row.files"
                :key="index"
                :class="
                  file.kind === '추가' ? 'bid-changes__file--added' : 'bid-changes__file--removed'
                "
              >
                <span class="bid-changes__file-kind">{{ file.kind }}</span
                >{{ ' ' }}{{ file.name }}
              </li>
            </ul>
          </li>
          <li v-else class="bid-changes__row">
            <span class="ui-mute">{{ row.date }}</span>
            <strong>{{ row.label }}</strong>
            <span v-if="row.text" class="bid-changes__text">{{ row.text }}</span>
            <span v-else class="bid-changes__text"
              >{{ row.before }} → <span class="bid-changes__new">{{ row.after }}</span></span
            >
          </li>
        </template>
      </ul>
    </template>
  </section>
</template>

<style scoped>
/* FR-BID-03.22 Z1-1: 이 구역 12~16px 글자 +2px. 글자 크기를 따로 정하지 않은 글(불러오는 중 · 줄 안 글)도 16 → 18 */
.bid-changes {
  font-size: calc(var(--fs-body) + 2px);
}

.bid-changes__canceled {
  margin-bottom: 8px;
  padding: 10px 14px;
  border-radius: var(--radius-sm);
  background: var(--warn-bg);
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 700;
}

.bid-changes__row {
  display: flex;
  flex-wrap: wrap;
  gap: 4px 16px;
  padding: 12px 10px;
  font-size: calc(var(--fs-small) + 2px);
}

.bid-changes__text {
  min-width: 0;
  overflow-wrap: anywhere;
}

/* 바뀐 뒤 값은 청록 (흰 바탕 대비 4.5 이상인 --accent-deep) */
.bid-changes__new {
  color: var(--accent-deep);
  font-weight: 700;
}

.bid-changes__row strong {
  min-width: 5em;
}

.bid-changes__row--files {
  align-items: center;
}

.bid-changes__toggle {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  margin-left: auto;
  color: var(--accent-deep);
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 600;
}

.bid-changes__toggle:hover,
.bid-changes__toggle:focus-visible {
  text-decoration: underline;
}

/* 펼친 파일 줄: 줄 전체 폭 */
.bid-changes__files {
  flex-basis: 100%;
  margin: 4px 0 0;
  padding: 8px 12px;
  list-style: none;
  border-radius: var(--radius-sm);
  background: var(--bg);
}

.bid-changes__files > li {
  padding: 3px 0;
  overflow-wrap: anywhere;
}

.bid-changes__file-kind {
  display: inline-block;
  min-width: 2.5em;
  font-weight: 700;
}

.bid-changes__file--removed {
  color: var(--sub);
}

.bid-changes__file--added .bid-changes__file-kind {
  color: var(--accent-deep);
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
  background: var(--teal-50);
  /* FR-BID-01.38 P1: AI 상자는 연한 청록 바탕 · 테두리 없음 · 연한 청록 그림자 */
  box-shadow: var(--shadow-ai);
}

.bid-changes__note-chip {
  padding: 1px 8px;
  border-radius: var(--radius-sm);
  background: var(--white);
  color: var(--accent-deep);
  font-size: calc(var(--fs-chip) + 2px);
  font-weight: 700;
  line-height: 1.5;
}

.bid-changes__note-text {
  margin: 0;
  color: var(--ink);
  font-size: calc(var(--fs-small) + 2px);
  line-height: 1.6;
  overflow-wrap: anywhere;
}

.bid-changes__note-time {
  /* --mute는 옅은 청록 위에서 대비가 3:1 남짓이라 --sub (약 5:1) */
  color: var(--sub);
  font-size: calc(var(--fs-meta) + 2px);
}
</style>
