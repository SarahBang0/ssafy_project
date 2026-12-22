<script setup>
// FR-BOARD-03.4 글쓰기 · 고치기의 「관련 공고」 칸 (디자인 시안 v2 377:7243, 결과 목록 모양은 프론트 정한 것 2026-12-09).
// v-model: 고른 공고 하나(07 BidSummary 모양, 최소 bidNoticeNo · title · demandAgencyName · closeAt) 또는 null.
// 안 골랐으면 「공고명으로 찾기」 검색 칸 + 「선택 · 글 하나에 공고 1개」. Enter나 돋보기를 누르면
// GET /api/bids를 keyword · includeClosed=true · size=5로 부른다 (BOARD.md FR-BOARD-03 정한 것 11번, 새 API 없음).
//  - 검색 칸의 Enter는 늘 막는다(글이 등록되지 않게). 한글 조합 중 Enter(isComposing · keyCode 229)는 검색도 하지 않는다.
//  - 빈 검색어(공백뿐 포함)는 부르지 않는다. 새로 찾거나 글자를 고치거나 닫으면 그 앞 요청의 늦은 응답은 버린다.
//  - 결과는 검색 칸 바로 아래 흰 목록: 제목(한 줄로 줄임) + 「수요기관 · 금액 · 마감」, 마감이 지난 공고는 회색 「마감」.
//    전체가 5건보다 많으면 아래에 「공고명을 더 자세히 입력해 주십시오」, 없으면 「찾는 공고가 없습니다」, 실패하면 문구와 「다시 시도」.
//  - 키보드: 위아래 화살표로 옮기고 Enter로 고르고 Esc로 닫는다. 마우스로 눌러도 고른다. 칸 밖으로 초점이 나가면 닫는다.
// 고르면 검색 칸 대신 고른 공고(제목 · 수요기관 · 마감)와 「빼기」. 「빼기」를 누르면 null로 돌아가고 검색 칸에 초점이 간다.
// error: 부모가 404 BID_NOT_FOUND일 때 내려 주는 문구. 이 줄 아래에 보인다.
// labelledby: 부모의 「관련 공고」 이름표 id. 고른 뒤에는 검색 칸이 없으므로 고른 공고 묶음(role="group")이 이 이름표로 읽힌다 (FR-BOARD-03.6).
import { computed, nextTick, ref, useId } from 'vue'

import { searchBids } from '@/api/bids'
import UiChip from '@/components/ui/UiChip.vue'
import { bidLineParts, isClosedBid } from '@/utils/bidPickText'
import { Search } from '@lucide/vue'

const PAGE_SIZE = 5

const model = defineModel({ type: Object, default: null })
defineProps({
  error: { type: String, default: '' },
  labelledby: { type: String, default: undefined },
})

const uid = useId()
const ids = {
  input: 'post-bid',
  hint: `${uid}-hint`,
  error: `${uid}-error`,
  listbox: `${uid}-listbox`,
  option: (index) => `${uid}-option-${index}`,
}

const root = ref(null)
const input = ref(null)
const keyword = ref('')
const open = ref(false)
// 'loading' | 'ready' | 'error'
const phase = ref('loading')
const items = ref([])
const totalCount = ref(0)
const activeIndex = ref(-1)
const now = ref(new Date())

let latestRequest = 0
let lastKeyword = ''

const hasItems = computed(() => phase.value === 'ready' && items.value.length > 0)

function close() {
  latestRequest++ // 닫은 뒤에 온 응답은 버린다
  open.value = false
  activeIndex.value = -1
}

function search(text = keyword.value) {
  const query = text.trim()
  if (!query) return
  const requestId = ++latestRequest
  lastKeyword = query
  open.value = true
  phase.value = 'loading'
  activeIndex.value = -1
  searchBids({ keyword: query, includeClosed: true, size: PAGE_SIZE }).then(
    (data) => {
      if (requestId !== latestRequest) return
      now.value = new Date()
      items.value = (data?.items ?? []).slice(0, PAGE_SIZE)
      totalCount.value = data?.totalCount ?? items.value.length
      phase.value = 'ready'
    },
    () => {
      if (requestId !== latestRequest) return
      phase.value = 'error'
    },
  )
}

function retry() {
  search(lastKeyword)
  input.value?.focus()
}

function choose(bid) {
  close()
  keyword.value = ''
  model.value = bid
}

function remove() {
  model.value = null
  nextTick(() => input.value?.focus())
}

function onInput(event) {
  keyword.value = event.target.value
  if (open.value) close()
}

function move(step) {
  const count = items.value.length
  activeIndex.value = (activeIndex.value + step + count) % count
  document.getElementById(ids.option(activeIndex.value))?.scrollIntoView?.({ block: 'nearest' })
}

function onKeydown(event) {
  if (event.key === 'Enter') {
    event.preventDefault() // 이 Enter로 글이 등록되지 않게
    if (event.isComposing || event.keyCode === 229) return
    if (open.value && hasItems.value && activeIndex.value >= 0)
      choose(items.value[activeIndex.value])
    else search()
    return
  }
  if (event.key === 'Escape') {
    if (!open.value) return
    event.preventDefault()
    close()
    return
  }
  if ((event.key === 'ArrowDown' || event.key === 'ArrowUp') && open.value && hasItems.value) {
    event.preventDefault()
    move(event.key === 'ArrowDown' ? 1 : -1)
  }
}

function onFocusout(event) {
  if (open.value && !root.value?.contains(event.relatedTarget)) close()
}

// 부모가 404 BID_NOT_FOUND 때 부른다. 고른 공고가 있으면 「빼기」, 없으면 검색 칸에 초점을 둔다
function focus() {
  root.value?.querySelector('input, button')?.focus()
}

defineExpose({ focus })
</script>

<template>
  <div ref="root" class="post-bid-picker" @focusout="onFocusout">
    <div
      v-if="model"
      class="post-bid-picker__picked"
      role="group"
      :aria-labelledby="labelledby"
      :aria-describedby="error ? ids.error : undefined"
      data-testid="post-bid-picked"
    >
      <div class="post-bid-picker__picked-main">
        <p class="post-bid-picker__title">{{ model.title }}</p>
        <p v-if="bidLineParts(model, now, { price: false }).length" class="post-bid-picker__meta">
          <template v-for="(part, index) in bidLineParts(model, now, { price: false })" :key="index"
            ><span v-if="index > 0" class="post-bid-picker__dot" aria-hidden="true">·</span
            ><span>{{ part }}</span></template
          >
        </p>
      </div>
      <v-btn
        variant="outlined"
        color="grey-darken-1"
        size="small"
        class="post-bid-picker__remove"
        :aria-label="`관련 공고 빼기: ${model.title}`"
        @click="remove"
        >빼기</v-btn
      >
    </div>

    <div v-else class="post-bid-picker__row">
      <div class="post-bid-picker__box">
        <div class="post-bid-picker__search">
          <input
            :id="ids.input"
            ref="input"
            :value="keyword"
            type="search"
            class="post-bid-picker__input"
            placeholder="공고명으로 찾기"
            autocomplete="off"
            role="combobox"
            aria-autocomplete="list"
            :aria-expanded="open ? 'true' : 'false'"
            :aria-controls="hasItems ? ids.listbox : undefined"
            :aria-activedescendant="activeIndex >= 0 ? ids.option(activeIndex) : undefined"
            :aria-describedby="error ? `${ids.hint} ${ids.error}` : ids.hint"
            :aria-invalid="error ? 'true' : undefined"
            @input="onInput"
            @keydown="onKeydown"
          />
          <button
            type="button"
            class="post-bid-picker__go"
            aria-label="공고 찾기"
            data-testid="post-bid-search"
            @click="search()"
          >
            <v-icon :icon="Search" size="20" aria-hidden="true" />
          </button>
        </div>

        <div v-if="open" class="post-bid-picker__panel" data-testid="post-bid-panel">
          <p v-if="phase === 'loading'" role="status" class="post-bid-picker__state">
            공고를 찾는 중입니다
          </p>
          <div v-else-if="phase === 'error'" role="alert" class="post-bid-picker__state">
            <p>공고를 불러오지 못했습니다</p>
            <v-btn variant="outlined" color="grey-darken-1" size="small" class="mt-2" @click="retry"
              >다시 시도</v-btn
            >
          </div>
          <p v-else-if="!items.length" role="status" class="post-bid-picker__state">
            찾는 공고가 없습니다
          </p>
          <template v-else>
            <ul
              :id="ids.listbox"
              role="listbox"
              aria-label="찾은 공고"
              class="post-bid-picker__list"
            >
              <li
                v-for="(bid, index) in items"
                :id="ids.option(index)"
                :key="bid.bidNoticeNo"
                role="option"
                :aria-selected="index === activeIndex ? 'true' : 'false'"
                class="post-bid-picker__option"
                :class="{ 'post-bid-picker__option--active': index === activeIndex }"
                @mousedown.prevent
                @mousemove="activeIndex = index"
                @click="choose(bid)"
              >
                <p class="post-bid-picker__option-head">
                  <UiChip v-if="isClosedBid(bid.closeAt, now)" tone="mute">마감</UiChip>
                  <span class="post-bid-picker__title">{{ bid.title }}</span>
                </p>
                <p v-if="bidLineParts(bid, now).length" class="post-bid-picker__meta">
                  <template v-for="(part, partIndex) in bidLineParts(bid, now)" :key="partIndex"
                    ><span v-if="partIndex > 0" class="post-bid-picker__dot" aria-hidden="true"
                      >·</span
                    ><span>{{ part }}</span></template
                  >
                </p>
              </li>
            </ul>
            <p v-if="totalCount > PAGE_SIZE" class="post-bid-picker__more">
              공고명을 더 자세히 입력해 주십시오
            </p>
          </template>
        </div>
      </div>
      <p :id="ids.hint" class="post-bid-picker__hint">선택 · 글 하나에 공고 1개</p>
    </div>

    <p v-if="error" :id="ids.error" role="alert" class="text-caption text-error mt-1 mb-0">
      {{ error }}
    </p>
  </div>
</template>

<style scoped>
.post-bid-picker {
  min-width: 0;
}

.post-bid-picker__row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
}

.post-bid-picker__box {
  position: relative;
  flex: 0 1 408px;
  min-width: 0;
}

.post-bid-picker__search {
  display: flex;
  align-items: center;
  height: var(--ctl-h);
  padding: 0 6px 0 14px;
  /* FR-BID-02.31 2번: G2 입력 칸 모양. 바탕 --field-bg · 테두리 없음 · 모서리 6, 초점이면 청록 1px (검정이었다) */
  border: 1px solid transparent;
  border-radius: var(--radius-md);
  background: var(--field-bg);
}

.post-bid-picker__search:focus-within {
  border-color: var(--accent-strong);
}

.post-bid-picker__input {
  flex: 1 1 auto;
  min-width: 0;
  height: 100%;
  font-size: var(--fs-body);
  color: var(--ink);
  outline: none;
}

.post-bid-picker__input::placeholder {
  color: var(--placeholder);
}

/* 브라우저의 검색 칸 지우기 단추는 쓰지 않는다 (글자 고치기는 키보드로) */
.post-bid-picker__input::-webkit-search-cancel-button {
  display: none;
}

.post-bid-picker__go {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-sm);
  color: var(--ink);
}

.post-bid-picker__go:focus-visible {
  outline: 2px solid var(--accent);
}

.post-bid-picker__hint {
  font-size: var(--fs-small);
  color: var(--sub);
}

.post-bid-picker__panel {
  position: absolute;
  z-index: 5;
  top: calc(100% + 4px);
  left: 0;
  right: 0;
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
  overflow: hidden;
}

.post-bid-picker__state {
  padding: 16px;
  font-size: var(--fs-small);
  color: var(--sub);
  text-align: center;
}

.post-bid-picker__list {
  list-style: none;
}

.post-bid-picker__option {
  padding: 10px 14px;
  border-bottom: 1px solid var(--line);
  cursor: pointer;
}

.post-bid-picker__option:last-child {
  border-bottom: 0;
}

.post-bid-picker__option--active {
  background: var(--accent-soft);
}

.post-bid-picker__option-head {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.post-bid-picker__title {
  min-width: 0;
  overflow: hidden;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
  text-overflow: ellipsis;
  white-space: nowrap;
}

.post-bid-picker__meta {
  display: flex;
  flex-wrap: wrap;
  column-gap: 6px;
  margin-top: 2px;
  font-size: var(--fs-meta);
  color: var(--sub);
}

.post-bid-picker__dot {
  color: var(--placeholder);
}

.post-bid-picker__more {
  padding: 10px 14px;
  border-top: 1px solid var(--line);
  background: var(--bg2);
  font-size: var(--fs-meta);
  color: var(--sub);
}

.post-bid-picker__picked {
  display: flex;
  align-items: center;
  gap: 12px;
  max-width: 560px;
  padding: 10px 12px 10px 14px;
  border: 1px solid var(--card-border);
  border-radius: var(--radius-md);
  background: var(--white);
}

.post-bid-picker__picked-main {
  flex: 1 1 auto;
  min-width: 0;
}

.post-bid-picker__picked .post-bid-picker__title {
  display: block;
}

.post-bid-picker__remove {
  flex: 0 0 auto;
}

@media (max-width: 599.98px) {
  .post-bid-picker__box {
    flex-basis: 100%;
  }
}
</style>
