<script setup>
// FR-BID-07.6 공고 상세 「개찰 결과」 구역 (BID.md 「07.6 화면 체크리스트」). 자리: 변경 내역 아래, 관련 게시물 위.
// FR-BID-07.7: 「변경 내역」과 같은 목록형(.ui-list, 카드 없음). 요약 줄은 빈 칸을 빼고, 0건·실패는 왼쪽 정렬 한 줄.
// 불러오는 중 · 개찰 전(NOT_OPENED) · 취소(CANCELED)는 구역을 그리지 않는다 (개찰 전 공고에서 나타났다 사라지지 않게).
// OK: 한 줄 요약 + 「전체 보기」로 구역 안에서 순위표를 펼친다. 「낙찰자」라는 말은 쓰지 않는다 (D-107).
// 투찰률은 서버 숫자를 글자로 바꿔 「%」만 붙인다 (반올림·0 채우기 없음). 표의 빈 값(null)은 「-」.
// FR-BID-07.8: 펼친 표는 굵은 윗선 없이 목록 윗선 하나만. 표가 옆으로 넘칠 때만 오른쪽 끝에 흐림을 두고, 끝까지 넘기면 지운다.
import { computed, ref, shallowRef, watch } from 'vue'

import { getBidOpeningResult } from '@/api/bidOpening'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import { formatCollectedAt } from '@/utils/dateText'

const props = defineProps({
  bidNo: { type: String, required: true },
})

const EMPTY_TEXT = '-'
const won = new Intl.NumberFormat('ko-KR')

const body = shallowRef(null)
const failed = ref(false)
const retrying = ref(false)
const expanded = ref(false)
// 펼친 표를 감싼 가로 스크롤 칸과, 오른쪽에 더 볼 칸이 남았는지 (FR-BID-07.8)
const scroller = ref(null)
const moreRight = ref(false)
let latest = 0

const isBlank = (value) => value === null || value === undefined
const amountText = (value) => (isBlank(value) ? EMPTY_TEXT : `${won.format(value)}원`)
const rateText = (value) => (isBlank(value) ? EMPTY_TEXT : `${value}%`)
const plainText = (value) => (isBlank(value) || value === '' ? EMPTY_TEXT : String(value))

const shown = computed(() => failed.value || ['OK', 'EMPTY'].includes(body.value?.status))
const ok = computed(() => body.value?.status === 'OK')
const rows = computed(() => body.value?.rows ?? [])
const first = computed(() => body.value?.firstPlace ?? null)
const sourceText = computed(() => {
  const time = formatCollectedAt(body.value?.fetchedAt)
  return time ? `조달청 나라장터 개찰결과 · ${time}` : '조달청 나라장터 개찰결과'
})

async function load() {
  const seq = ++latest
  body.value = null
  failed.value = false
  expanded.value = false
  try {
    const result = await getBidOpeningResult(props.bidNo)
    if (seq === latest) body.value = result
  } catch {
    if (seq === latest) failed.value = true
  }
}

async function retry() {
  const seq = ++latest
  retrying.value = true
  try {
    const result = await getBidOpeningResult(props.bidNo)
    if (seq !== latest) return
    body.value = result
    failed.value = false
  } catch {
    // 실패 안내는 그대로 둔다
  } finally {
    if (seq === latest) retrying.value = false
  }
}

watch(() => props.bidNo, load, { immediate: true })

// 넘칠 때만 흐림. 소수 픽셀 반올림 때문에 1px 안쪽은 끝으로 본다
function measure() {
  const el = scroller.value
  moreRight.value = Boolean(el) && el.scrollLeft + el.clientWidth < el.scrollWidth - 1
}

// 표가 펼쳐지면 재고, 창 · 칸 크기가 바뀌면 다시 잰다. 접히면 관찰을 멈춘다
watch(
  scroller,
  (el, _old, onCleanup) => {
    measure()
    if (!el || typeof ResizeObserver === 'undefined') return
    const observer = new ResizeObserver(measure)
    observer.observe(el)
    onCleanup(() => observer.disconnect())
  },
  { flush: 'post' },
)
</script>

<template>
  <section v-if="shown" id="bid-opening" class="bid-opening" aria-label="개찰 결과">
    <UiSectionHead title="개찰 결과" />
    <ul class="ui-list">
      <li v-if="failed" class="bid-opening__row ui-sub">
        <span role="alert">개찰 결과를 불러오지 못했습니다</span>
        <UiButton
          small
          class="bid-opening__retry"
          data-testid="bid-opening-retry"
          :loading="retrying"
          :disabled="retrying"
          @click="retry"
        >
          다시 시도
        </UiButton>
      </li>
      <li v-else-if="!ok" class="bid-opening__row ui-sub">아직 개찰 결과가 없습니다</li>
      <li v-else class="bid-opening__item">
        <div class="bid-opening__summary">
          <p class="bid-opening__line" data-testid="bid-opening-summary">
            <span>참가 {{ body.totalCount }}개사</span>
            <!-- 요약 줄은 빈 칸을 뺀다 (예진 12/15, FR-BID-07.7). 표 안의 빈 값은 「-」 그대로 -->
            <template v-if="first">
              <span> · 1순위 {{ plainText(first.companyName) }}</span>
              <span v-if="!isBlank(first.bidAmount)" class="ui-num">
                · {{ amountText(first.bidAmount) }}</span
              >
              <span v-if="!isBlank(first.bidRate)" class="ui-num">
                · {{ rateText(first.bidRate) }}</span
              >
            </template>
          </p>
          <UiChip v-if="first?.mine" tone="ok" data-testid="bid-opening-first-mine">
            <v-icon icon="mdi-check" size="14" aria-hidden="true" />
            우리 회사
          </UiChip>
          <UiButton
            v-if="rows.length > 0"
            variant="text"
            small
            class="bid-opening__toggle"
            data-testid="bid-opening-toggle"
            :aria-expanded="expanded ? 'true' : 'false'"
            aria-controls="bid-opening-table"
            @click="expanded = !expanded"
          >
            {{ expanded ? '접기' : '전체 보기' }}
            <v-icon
              :icon="expanded ? 'mdi-chevron-up' : 'mdi-chevron-down'"
              size="18"
              aria-hidden="true"
            />
          </UiButton>
        </div>
        <div
          v-if="expanded"
          class="bid-opening__table mt-3"
          :class="{ 'bid-opening__table--more': moreRight }"
          data-testid="bid-opening-table-box"
        >
          <div id="bid-opening-table" ref="scroller" class="ui-table-wrap" @scroll="measure">
            <table class="ui-table">
              <thead>
                <tr>
                  <th scope="col">순위</th>
                  <th scope="col">업체명</th>
                  <th scope="col">투찰금액</th>
                  <th scope="col">투찰률</th>
                  <th scope="col">비고</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="(row, index) in rows" :key="index" data-testid="bid-opening-row">
                  <td class="ui-num">{{ plainText(row.rank) }}</td>
                  <td>
                    {{ plainText(row.companyName) }}
                    <UiChip v-if="row.mine" tone="ok" class="bid-opening__mine">
                      <v-icon icon="mdi-check" size="14" aria-hidden="true" />
                      우리 회사
                    </UiChip>
                  </td>
                  <td class="ui-num">{{ amountText(row.bidAmount) }}</td>
                  <td class="ui-num">{{ rateText(row.bidRate) }}</td>
                  <td>{{ plainText(row.remark) }}</td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </li>
    </ul>
    <p v-if="body" class="bid-opening__source ui-mute" data-testid="bid-opening-source">
      {{ sourceText }}
    </p>
  </section>
</template>

<style scoped>
/* FR-BID-03.22 Z1-1: 이 구역 12~16px 글자 +2px (표 · 칩 · 버튼 포함) */
.bid-opening {
  font-size: calc(var(--fs-body) + 2px);
}

.bid-opening :deep(.ui-table) {
  font-size: calc(var(--fs-small) + 2px);
}

.bid-opening :deep(.ui-table thead th) {
  font-size: calc(var(--fs-meta) + 2px);
}

.bid-opening :deep(.ui-chip) {
  font-size: calc(var(--fs-chip) + 2px);
}

.bid-opening :deep(.ui-btn) {
  font-size: calc(var(--fs-small) + 2px);
}

.bid-opening__item {
  padding: 12px 10px;
}

/* 0건·실패 한 줄: 「변경 내역」의 「변경된 내용이 없습니다」 줄(.bid-changes__row)과 같은 여백·글자 크기, 왼쪽 정렬 */
.bid-opening__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 16px;
  padding: 12px 10px;
  font-size: calc(var(--fs-small) + 2px);
}

.bid-opening__retry {
  margin-left: auto;
}

.bid-opening__summary {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
}

.bid-opening__line {
  min-width: 0;
  margin: 0;
  font-size: calc(var(--fs-body) + 2px);
  font-weight: 700;
  overflow-wrap: anywhere;
}

.bid-opening__toggle {
  margin-left: auto;
}

/* 펼친 표 + 넘침 흐림 (FR-BID-07.8). 흐림은 꾸밈이라 누를 수 없고 표 위에만 얹는다 */
.bid-opening__table {
  position: relative;
}

.bid-opening__table::after {
  content: '';
  position: absolute;
  top: 0;
  right: 0;
  bottom: 0;
  width: 40px;
  background: linear-gradient(to right, transparent, var(--page-bg));
  pointer-events: none;
  opacity: 0;
  transition: opacity 0.15s ease;
}

.bid-opening__table--more::after {
  opacity: 1;
}

/* 목록(.ui-list)의 굵은 윗선 아래에 표 윗선이 또 겹치지 않게 표 쪽은 뺀다 */
.bid-opening .ui-table {
  border-top: 0;
}

/* 좁은 화면(360)에서 칸이 글자 단위로 끊기지 않게: 표는 최소 폭을 두고 .ui-table-wrap 안에서만 옆으로 넘긴다.
   머리 · 순위 · 금액 · 투찰률은 한 줄, 업체명 · 비고만 줄바꿈 */
.bid-opening .ui-table {
  min-width: 560px;
}

.bid-opening .ui-table th,
.bid-opening .ui-table td.ui-num {
  white-space: nowrap;
  overflow-wrap: normal;
}

.bid-opening__mine {
  margin-left: 6px;
  vertical-align: middle;
}

.bid-opening__source {
  margin: 8px 0 0;
  font-size: calc(var(--fs-meta) + 2px);
}
</style>
