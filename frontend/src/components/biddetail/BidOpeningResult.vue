<script setup>
// FR-BID-07.6 공고 상세 「개찰 결과」 카드 (BID.md 「07.6 화면 체크리스트」). 자리: 변경 내역 아래, 관련 게시물 위.
// 불러오는 중 · 개찰 전(NOT_OPENED) · 취소(CANCELED)는 구역을 그리지 않는다 (개찰 전 공고에서 나타났다 사라지지 않게).
// OK: 한 줄 요약 + 「전체 보기」로 카드 안에서 순위표를 펼친다. 「낙찰자」라는 말은 쓰지 않는다 (D-107).
// 투찰률은 서버 숫자를 글자로 바꿔 「%」만 붙인다 (반올림·0 채우기 없음). 빈 값(null)은 「-」.
import { computed, ref, shallowRef, watch } from 'vue'

import { getBidOpeningResult } from '@/api/bidOpening'
import RetryNotice from '@/components/RetryNotice.vue'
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
let latest = 0

const amountText = (value) =>
  value === null || value === undefined ? EMPTY_TEXT : `${won.format(value)}원`
const rateText = (value) => (value === null || value === undefined ? EMPTY_TEXT : `${value}%`)
const plainText = (value) =>
  value === null || value === undefined || value === '' ? EMPTY_TEXT : String(value)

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
</script>

<template>
  <section v-if="shown" id="bid-opening" class="bid-opening" aria-label="개찰 결과">
    <UiSectionHead title="개찰 결과" />
    <div class="ui-card bid-opening__card">
      <RetryNotice
        v-if="failed"
        message="개찰 결과를 불러오지 못했습니다"
        :retrying="retrying"
        @retry="retry"
      />
      <p v-else-if="!ok" class="ui-sub bid-opening__empty">아직 개찰 결과가 없습니다</p>
      <template v-else>
        <div class="bid-opening__summary">
          <p class="bid-opening__line" data-testid="bid-opening-summary">
            <span>참가 {{ body.totalCount }}개사</span>
            <template v-if="first">
              <span> · 1순위 {{ plainText(first.companyName) }}</span>
              <span class="ui-num"> · {{ amountText(first.bidAmount) }}</span>
              <span class="ui-num"> · {{ rateText(first.bidRate) }}</span>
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
        <div v-if="expanded" id="bid-opening-table" class="ui-table-wrap mt-3">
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
      </template>
    </div>
    <p v-if="body" class="bid-opening__source ui-mute" data-testid="bid-opening-source">
      {{ sourceText }}
    </p>
  </section>
</template>

<style scoped>
.bid-opening__card {
  padding: 16px;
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
  font-size: var(--fs-body);
  font-weight: 700;
  overflow-wrap: anywhere;
}

.bid-opening__toggle {
  margin-left: auto;
}

/* 좁은 화면(360)에서 칸이 글자 단위로 끊기지 않게: 표는 최소 폭을 두고 .ui-table-wrap 안에서만 옆으로 넘긴다.
   머리 · 순위 · 금액 · 투찰률은 한 줄, 업체명 · 비고만 줄바꿈 */
.bid-opening__card .ui-table {
  min-width: 560px;
}

.bid-opening__card .ui-table th,
.bid-opening__card .ui-table td.ui-num {
  white-space: nowrap;
  overflow-wrap: normal;
}

.bid-opening__mine {
  margin-left: 6px;
  vertical-align: middle;
}

.bid-opening__empty {
  margin: 0;
  font-size: var(--fs-small);
}

.bid-opening__source {
  margin: 8px 0 0;
  font-size: var(--fs-meta);
}
</style>
