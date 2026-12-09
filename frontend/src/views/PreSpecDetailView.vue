<script setup>
// FR-PRESPEC-01 사전규격 상세 `/pre-specs/:preSpecNo` (와이어프레임 B4). 로그인 없이 본다.
// 위에서부터: 배지·제목·하트 → 정보 요약 6칸 → 첨부 문서 → 준비할 것(FR-PRESPEC-02) → 본공고 연결 구역.
// 서버가 주지 않는 값(분류·협상 여부·원문 주소·수요기관 코드)은 그리지 않는다.
import { computed, nextTick, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'

import { getPreSpec } from '@/api/preSpecs'
import PreSpecChecklist from '@/components/prespec/PreSpecChecklist.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiBack from '@/components/ui/UiBack.vue'
import UiButton from '@/components/ui/UiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiDday from '@/components/ui/UiDday.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiSectionHead from '@/components/ui/UiSectionHead.vue'
import UiStatGrid from '@/components/ui/UiStatGrid.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { useChatPageTarget } from '@/composables/useChatPageTarget'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { preSpecChatTarget } from '@/utils/chatTarget'
import { formatCollectedAt, formatDday, formatExactTime } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'
import { isWebUrl } from '@/utils/urlText'

const NOT_FOUND_CODES = ['PRE_SPEC_NOT_FOUND', 'INVALID_INPUT']

const route = useRoute()
const auth = useAuthStore()

const phase = ref('loading') // 'loading' | 'ready' | 'not-found' | 'error'
const preSpec = shallowRef(null)
const now = ref(new Date())
const retrying = ref(false)
let latest = 0

const watchToggle = useWatchToggle('preSpec')
const watchError = ref('')
const memo = ref(null)
const loginMounted = ref(false)
const loginOpen = ref(false)
const watched = computed(() =>
  watchToggle.isWatched(preSpec.value?.preSpecNo, preSpec.value?.watched),
)

// FR-AI-01 챗봇에 지금 보는 사전규격을 알려 준다
const chat = useChatStore()
const chatTarget = computed(() =>
  preSpec.value ? preSpecChatTarget(preSpec.value, now.value) : null,
)
useChatPageTarget(() => chatTarget.value)

async function load(preSpecNo) {
  const seq = ++latest
  now.value = new Date()
  try {
    const result = await getPreSpec(preSpecNo)
    if (seq !== latest) return
    preSpec.value = result
    memo.value = result.memo ?? null
    watchToggle.reset()
    watchError.value = ''
    phase.value = 'ready'
  } catch (error) {
    if (seq !== latest) return
    preSpec.value = null
    phase.value = NOT_FOUND_CODES.includes(error?.code) ? 'not-found' : 'error'
  } finally {
    if (seq === latest) retrying.value = false
  }
}

watch(
  () => route.params.preSpecNo,
  (no) => {
    if (route.name !== 'pre-spec-detail') return
    phase.value = 'loading'
    preSpec.value = null
    load(no)
  },
  { immediate: true },
)
watch(
  () => auth.isLoggedIn,
  () => {
    if (route.name === 'pre-spec-detail') load(route.params.preSpecNo)
  },
)

function retry() {
  retrying.value = true
  load(route.params.preSpecNo)
}

async function toggleWatch() {
  watchError.value = ''
  const wasWatched = watched.value
  const result = await watchToggle.toggle(preSpec.value.preSpecNo, preSpec.value.watched)
  if (result === null && wasWatched && !watched.value) memo.value = null
  if (result === 'login-required') {
    loginMounted.value = true
    await nextTick()
    loginOpen.value = true
  } else if (result === 'not-found') watchError.value = '찾을 수 없는 사전규격입니다'
  else if (result === 'watch-failed') watchError.value = '찜하지 못했습니다'
  else if (result === 'unwatch-failed') watchError.value = '찜을 해제하지 못했습니다'
}

const delivery = computed(() => {
  const { deliveryDays, deliveryDeadline } = preSpec.value
  if (deliveryDeadline) return formatExactTime(deliveryDeadline)?.slice(0, 10) ?? deliveryDeadline
  if (deliveryDays) return `계약일부터 ${deliveryDays}일`
  return '정보 없음'
})

const stats = computed(() => {
  const value = preSpec.value
  const dday = formatDday(value.opinionCloseAt, now.value)
  return [
    { label: '배정예산', value: formatPrice(null, value.budgetAmount).replace(/^배정예산 /, '') },
    { label: '공개일', value: formatExactTime(value.registeredAt)?.slice(0, 10) ?? '정보 없음' },
    {
      label: '의견 등록 마감',
      value: value.opinionCloseAt
        ? [formatExactTime(value.opinionCloseAt), dday].filter(Boolean).join(' · ')
        : '마감일 미정',
    },
    { label: '발주기관', value: value.orderAgencyName || '정보 없음', small: true },
    { label: '납품 기한', value: delivery.value, small: true },
    {
      label: '기준 시각',
      value: value.collectedAt ? `${formatCollectedAt(value.collectedAt)} · 실시간 아님` : '-',
      small: true,
    },
  ]
})

// 서버가 파일 이름을 주지 않으면 순번을 붙인다
const attachments = computed(() =>
  (preSpec.value.attachments ?? [])
    .filter((file) => isWebUrl(file.url))
    .map((file, index) => ({ url: file.url, name: file.fileName || `첨부 파일 ${index + 1}` })),
)
</script>

<template>
  <PageBody>
    <UiBack fallback="/recommended/pre-specs" label="맞춤 공고 · 사전규격" />

    <div v-if="phase === 'loading'">
      <div role="status"><span class="d-sr-only">사전규격을 불러오는 중입니다</span></div>
      <v-skeleton-loader
        aria-hidden="true"
        boilerplate
        type="heading, paragraph, paragraph"
        color="transparent"
      />
    </div>

    <UiEmpty v-else-if="phase === 'not-found'" message="사전규격을 찾을 수 없습니다" />

    <RetryNotice
      v-else-if="phase === 'error'"
      message="사전규격을 불러오지 못했습니다"
      :retrying="retrying"
      @retry="retry"
    />

    <template v-else>
      <div class="d-flex flex-wrap ga-2 mb-2">
        <UiChip tone="ink">사전규격</UiChip>
        <UiDday :close-at="preSpec.opinionCloseAt" :now="now" prefix="의견 " />
      </div>
      <div class="pre-spec-head">
        <h1 class="pre-spec-head__title">{{ preSpec.title }}</h1>
        <UiButton variant="primary" @click="chat.showWith(chatTarget)">
          <v-icon icon="mdi-star-four-points" size="14" class="mr-1" aria-hidden="true" />
          AI와 분석하기
        </UiButton>
      </div>
      <div class="d-flex flex-wrap align-center justify-space-between ga-2 mt-2 mb-4">
        <p class="font-weight-bold">{{ preSpec.demandAgencyName }}</p>
        <div class="d-flex align-center ga-2">
          <span v-if="watchError" role="alert" class="text-caption ui-danger">{{
            watchError
          }}</span>
          <v-btn
            class="pre-spec-head__heart"
            :icon="watched ? 'mdi-heart' : 'mdi-heart-outline'"
            :aria-label="watched ? '찜 해제' : '찜하기'"
            :aria-busy="watchToggle.isPending(preSpec.preSpecNo) ? 'true' : undefined"
            variant="outlined"
            rounded="sm"
            @click="toggleWatch"
          />
        </div>
      </div>
      <WatchMemoLine
        v-if="watched"
        kind="PRE_SPEC"
        :number="preSpec.preSpecNo"
        :memo="memo"
        class="mb-4"
        @saved="memo = $event"
        @unwatched="load(preSpec.preSpecNo)"
      />

      <UiStatGrid :items="stats" :columns="3" />

      <section class="mt-8" aria-label="첨부 문서">
        <UiSectionHead title="첨부 문서" :count="attachments.length" />
        <ul class="pre-spec-files">
          <li v-if="attachments.length === 0" class="ui-sub">첨부 문서가 없습니다</li>
          <li v-for="file in attachments" :key="file.url">
            <a :href="file.url" target="_blank" rel="noopener noreferrer" class="ui-link">
              {{ file.name }}
              <v-icon icon="mdi-download" size="16" aria-label="내려받기" />
            </a>
          </li>
        </ul>
      </section>

      <PreSpecChecklist :pre-spec-no="preSpec.preSpecNo" />

      <section class="mt-8" aria-label="본공고">
        <UiSectionHead title="본공고" />
        <div class="pre-spec-linked">
          <template v-if="preSpec.bidNoticeNos?.length">
            <p class="font-weight-bold mb-1">본공고가 올라왔습니다</p>
            <ul class="pre-spec-linked__list">
              <li v-for="bidNo in preSpec.bidNoticeNos" :key="bidNo">
                <router-link :to="`/bids/${bidNo}`" class="ui-link">
                  공고 {{ bidNo }} 보기
                  <v-icon icon="mdi-chevron-right" size="16" aria-hidden="true" />
                </router-link>
              </li>
            </ul>
          </template>
          <p v-else>본공고가 올라오면 「본공고가 올라왔습니다」로 알려 드립니다</p>
        </div>
      </section>
    </template>

    <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
  </PageBody>
</template>

<style scoped>
.pre-spec-head {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.pre-spec-head__title {
  flex: 1 1 320px;
  min-width: 0;
  font-size: var(--fs-page-title);
  font-weight: 700;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.pre-spec-files {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 32px;
  padding: 14px 8px;
  border-top: 2px solid var(--ink);
  border-bottom: 1px solid var(--ink);
  list-style: none;
  font-size: var(--fs-small);
}

.pre-spec-files li {
  min-width: 0;
  overflow-wrap: anywhere;
}

.pre-spec-linked {
  padding: 14px 16px;
  border-radius: var(--radius-sm);
  background: var(--bg);
  font-size: var(--fs-small);
}

/* 하트 칸: 정사각형 테두리 + 청록 하트 (디자인 시안 v2 B4, FR-BID-03.13) */
.pre-spec-head__heart {
  width: var(--ctl-h-sm) !important;
  height: var(--ctl-h-sm) !important;
  border-color: var(--border);
  border-radius: var(--radius-sm) !important;
  color: var(--accent-strong);
}

.pre-spec-linked__list {
  list-style: none;
  padding: 0;
}
</style>
