<script setup>
// FR-PRESPEC-01 사전규격 상세 `/pre-specs/:preSpecNo` (와이어프레임 B4). 로그인 없이 본다.
// FR-PRESPEC-01.8 (배포 검수 2차 D5 · P9): 위에서부터 칩 둘(D-day · 사전규격, 본공고 뒤엔 사전규격만) → 제목(+ 본공고 알약, FR-PRESPEC-01.10) + 찜 · AI 버튼
// → 기관 정보 카드(agencyCode가 있을 때, 없으면 기관 이름) → 정보 상자(공고 상세 BidDetailSummary와 같은 규칙으로 이 화면에서 그린다) → 첨부 줄 목록 → 준비할 것(FR-PRESPEC-02).
// 서버가 주지 않는 값(분류·협상 여부·원문 주소)은 그리지 않는다.
// FR-BID-01.66 12 · 13번: 응답 agencyCode(문자열 | null)가 있으면 공고 상세와 같은 BidAgencyCard. 서버 #1748 전에는 agencyCode가 없어 이름만 보인다.
import { computed, nextTick, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import { useDisplay } from 'vuetify'

import { getPreSpec } from '@/api/preSpecs'
import BidAgencyCard from '@/components/biddetail/BidAgencyCard.vue'
import PreSpecBidNoticePill from '@/components/prespec/PreSpecBidNoticePill.vue'
import PreSpecChecklist from '@/components/prespec/PreSpecChecklist.vue'
import UiHeart from '@/components/ui/UiHeart.vue'
import RetryNotice from '@/components/RetryNotice.vue'
import PageBody from '@/components/ui/PageBody.vue'
import UiBack from '@/components/ui/UiBack.vue'
import UiAiButton from '@/components/ui/UiAiButton.vue'
import UiChip from '@/components/ui/UiChip.vue'
import UiDday from '@/components/ui/UiDday.vue'
import UiEmpty from '@/components/ui/UiEmpty.vue'
import UiPaperBackdrop from '@/components/ui/UiPaperBackdrop.vue'
import WatchLoginDialog from '@/components/watch/WatchLoginDialog.vue'
import WatchMemoLine from '@/components/watch/WatchMemoLine.vue'
import { useChatPageTarget } from '@/composables/useChatPageTarget'
import { useWatchToggle } from '@/composables/useWatchToggle'
import { useAuthStore } from '@/stores/auth'
import { useChatStore } from '@/stores/chat'
import { preSpecChatTarget } from '@/utils/chatTarget'
import { formatCollectedShort, formatDateTime, formatExactTime } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'
import { isWebUrl } from '@/utils/urlText'
import { Download } from '@lucide/vue'

const NOT_FOUND_CODES = ['PRE_SPEC_NOT_FOUND', 'INVALID_INPUT']

const route = useRoute()
const auth = useAuthStore()
const { xs } = useDisplay()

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

// 정보 상자 (공고 상세 03 A안, 발주기관 칸 없음): 위 줄 배정예산 + 기준 시각, 아래 3칸은 날짜 · 시각(공고 상세와 같은 formatDateTime, D-day 글자는 칩 하나뿐, P9)
const budget = computed(() => {
  const text = formatPrice(null, preSpec.value.budgetAmount)
  return text.startsWith('배정예산 ') ? text.slice('배정예산 '.length) : '정보 없음'
})
const collectedText = computed(() => {
  const short = formatCollectedShort(preSpec.value.collectedAt)
  return short ? `${short} 수집 · 실시간 아님` : '-'
})
const dates = computed(() => {
  const value = preSpec.value
  return [
    { label: '공개일', value: formatDateTime(value.registeredAt, now.value) ?? '정보 없음' },
    {
      label: '의견 마감',
      value: formatDateTime(value.opinionCloseAt, now.value) ?? '마감일 미정',
    },
    { label: '납품 기한', value: delivery.value },
  ]
})

// FR-PRESPEC-01.10: 본공고 번호가 하나라도 있으면 제목 옆 알약을 보이고 D-day 칩은 숨긴다
const hasBidNotice = computed(() => Boolean(preSpec.value.bidNoticeNos?.length))

// 기관 카드를 못 그릴 때의 이름은 수요기관 하나만 (없으면 발주기관)
const agencyName = computed(
  () => preSpec.value.demandAgencyName || preSpec.value.orderAgencyName || null,
)

// 서버가 파일 이름을 주지 않으면 「사전규격서 1」처럼 순번을 붙인다 (디자이너 검수, FR-BID-03.14)
const attachments = computed(() =>
  (preSpec.value.attachments ?? [])
    .filter((file) => isWebUrl(file.url))
    .map((file, index) => ({ url: file.url, name: file.fileName || `사전규격서 ${index + 1}` })),
)
</script>

<template>
  <!-- FR-PRESPEC-01.9 2번 (FR-BID-03.22 9번 공통 부품): 사이트 배경 무늬가 내용 뒤로 비치지 않게 종이 배경을 깐다 -->
  <UiPaperBackdrop>
    <PageBody class="pre-spec-body">
      <UiBack
        class="pre-spec-back"
        fallback="/recommended/pre-specs"
        label="맞춤 공고 · 사전규격"
      />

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
        <!-- FR-BID-01.66 4차-1: 600 미만은 첫 줄 왼쪽 칩 · 오른쪽 끝 하트 · AI 분석, 다음 줄 제목, 그 아래 본공고 알약.
             알약은 초점 순서가 보이는 순서와 같게 폭에 따라 버튼 앞(제목 옆) · 뒤(제목 아래)에 그린다 -->
        <div class="pre-spec-head">
          <!-- FR-PRESPEC-01.10 3번: 본공고가 올라왔으면 D-day 칩을 숨기고 「사전규격」 칩만 -->
          <div class="pre-spec-head__chips">
            <UiDday v-if="!hasBidNotice" :close-at="preSpec.opinionCloseAt" :now="now" />
            <UiChip tone="mute">사전규격</UiChip>
          </div>
          <!-- FR-PRESPEC-01.10 2 · 4번: 600 이상은 제목과 알약이 같은 글 흐름이라 줄이 바뀌면 알약이 제목 끝에 붙어 내려간다 -->
          <div class="pre-spec-head__titleline">
            <h1 class="pre-spec-head__title">{{ preSpec.title }}</h1>
            {{ hasBidNotice && !xs ? ' ' : ''
            }}<PreSpecBidNoticePill
              v-if="hasBidNotice && !xs"
              :bid-notice-no="preSpec.bidNoticeNos[0]"
            />
          </div>
          <div class="pre-spec-head__actions">
            <UiHeart
              class="pre-spec-head__heart"
              :watched="watched"
              :busy="watchToggle.isPending(preSpec.preSpecNo)"
              :aria-label="watched ? '찜 해제' : '찜하기'"
              @click="toggleWatch"
            />
            <UiAiButton class="pre-spec-head__ai" @click="chat.showWith(chatTarget)" />
          </div>
          <PreSpecBidNoticePill
            v-if="hasBidNotice && xs"
            class="pre-spec-head__pill"
            :bid-notice-no="preSpec.bidNoticeNos[0]"
          />
        </div>
        <BidAgencyCard :agency-code="preSpec.agencyCode ?? null" class="mt-4">
          <template #fallback>
            <p v-if="agencyName" class="pre-spec-agency">{{ agencyName }}</p>
          </template>
        </BidAgencyCard>
        <p v-if="watchError" role="alert" class="pre-spec-head__error text-caption ui-danger">
          {{ watchError }}
        </p>
        <WatchMemoLine
          v-if="watched"
          kind="PRE_SPEC"
          :number="preSpec.preSpecNo"
          :memo="memo"
          class="mt-6"
          @saved="memo = $event"
          @unwatched="load(preSpec.preSpecNo)"
        />

        <div class="pre-spec-summary ui-card mt-6">
          <div class="pre-spec-summary__top">
            <div>
              <div class="pre-spec-summary__label">배정예산</div>
              <div class="pre-spec-summary__budget ui-num">{{ budget }}</div>
            </div>
            <div class="pre-spec-summary__collected ui-num">{{ collectedText }}</div>
          </div>
          <dl class="pre-spec-summary__dates">
            <div v-for="item in dates" :key="item.label" class="pre-spec-summary__date">
              <dt class="pre-spec-summary__label">{{ item.label }}</dt>
              <dd class="pre-spec-summary__value ui-num">{{ item.value }}</dd>
            </div>
          </dl>
        </div>

        <section class="mt-8" aria-label="첨부 문서">
          <h2 class="pre-spec-files__heading">첨부 문서</h2>
          <ul class="pre-spec-files">
            <li v-if="attachments.length === 0" class="pre-spec-files__empty">
              첨부 문서가 없습니다
            </li>
            <li v-for="file in attachments" :key="file.url" class="pre-spec-files__item">
              <span class="pre-spec-files__name" :title="file.name">{{ file.name }}</span>
              <a
                class="pre-spec-files__download"
                :href="file.url"
                target="_blank"
                rel="noopener noreferrer"
                :aria-label="`${file.name} 내려받기 (새 탭)`"
                :title="`${file.name} 내려받기`"
              >
                <v-icon :icon="Download" size="20" aria-hidden="true" />
              </a>
            </li>
          </ul>
        </section>

        <PreSpecChecklist
          :pre-spec-no="preSpec.preSpecNo"
          :watched="watched"
          @unwatched="load(preSpec.preSpecNo)"
        />
      </template>

      <WatchLoginDialog v-if="loginMounted" v-model="loginOpen" />
    </PageBody>
  </UiPaperBackdrop>
</template>

<style scoped>
/* FR-BID-01.66 5차-8: 머리는 공고 상세(v-container.bid-detail · BidDetailHeader)와 같은 자리 · 크기.
   PageBody · UiBack은 다른 화면도 쓰므로 여기서만 덮는다 */
.page-body.pre-spec-body {
  padding-top: 32px;
}

/* 「뒤로」 아래 여백은 공고 상세 머리와 같게 (48, 600 미만 32에 경로 줄의 줄 높이 차이 1.5를 더함) */
.ui-back.pre-spec-back {
  margin-bottom: 49.5px;
  font-size: var(--fs-meta);
}

/* 600 이상: 칩 줄 / 제목(+ 알약) · 오른쪽 하트 · AI 분석 */
.pre-spec-head {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  grid-template-areas:
    'chips chips'
    'title actions';
  column-gap: 12px;
  align-items: start;
}

.pre-spec-head__chips {
  display: flex;
  flex-wrap: wrap;
  grid-area: chips;
  gap: 8px;
  margin-bottom: 8px;
}

/* 5차-8: 공고 상세 배지와 같은 높이 */
.pre-spec-head__chips > * {
  height: 26px;
}

/* FR-PRESPEC-01.10 4번: 제목(인라인)과 알약(인라인 블록)을 한 글 흐름에 둔다 */
/* 제목과 알약 사이는 글자 공백 한 칸(넓힘)이다. 알약이 다음 줄로 가면 공백이 줄 끝에서 사라져 들여쓰기가 없다 */
.pre-spec-head__titleline {
  grid-area: title;
  min-width: 0;
  word-spacing: 8px;
}

.pre-spec-head__title {
  display: inline;
  min-width: 0;
  font-size: calc(var(--fs-page-title) + 2px);
  font-weight: 700;
  line-height: 1.4;
  color: var(--ink);
  word-break: keep-all;
  word-spacing: normal;
  overflow-wrap: anywhere;
}

.pre-spec-head__actions {
  display: flex;
  align-items: center;
  gap: 8px;
  grid-area: actions;
}

/* 하트 칸: AI 분석 버튼과 같은 높이의 정사각형 (색 · 모양은 UiHeart) */
.pre-spec-head__heart.v-btn {
  width: var(--ctl-h-sm);
  height: var(--ctl-h-sm);
}

.pre-spec-head__error {
  margin-top: 4px;
  text-align: right;
}

.pre-spec-agency {
  margin-top: 12px;
  font-size: var(--fs-small);
  font-weight: 700;
  color: var(--ink);
  word-break: keep-all;
  overflow-wrap: anywhere;
}

/* 정보 상자: 위 줄 배정예산 크게 + 오른쪽 기준 시각, 아래 3칸은 칸 사이 연한 선 */
.pre-spec-summary {
  padding: 16px 16px 0;
}

.pre-spec-summary__top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-end;
  justify-content: space-between;
  gap: 4px 16px;
  padding-bottom: 14px;
}

.pre-spec-summary__label {
  font-size: var(--fs-chip);
  color: var(--mute);
}

.pre-spec-summary__budget {
  margin-top: 4px;
  font-size: var(--fs-page-title);
  font-weight: 700;
  line-height: 1.3;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.pre-spec-summary__collected {
  font-size: var(--fs-meta);
  font-weight: 500;
  color: var(--sub);
}

.pre-spec-summary__dates {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  margin: 0;
}

.pre-spec-summary__date {
  min-width: 0;
  padding: 12px 0;
  border-top: 1px solid var(--line);
}

.pre-spec-summary__value {
  margin: 4px 0 0;
  font-size: var(--fs-body);
  font-weight: 700;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

/* 첨부: 구역 제목 18 Bold + 굵은 윗선 줄 목록 (공고 상세 첨부와 같은 규칙).
   FR-PRESPEC-01.9 1번: 줄 안 글자 14 → 16 (구역 제목 18 · 여백은 그대로) */
.pre-spec-files__heading {
  margin-bottom: 14px;
  font-size: var(--fs-detail-section);
  font-weight: 700;
  color: var(--ink);
}

.pre-spec-files {
  margin: 0;
  padding: 0;
  list-style: none;
  border-top: 1px solid var(--line);
}

.pre-spec-files__item {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 48px;
  padding: 8px 12px;
  border-bottom: 1px solid var(--line);
  font-size: calc(var(--fs-small) + 2px);
  font-weight: 500;
}

.pre-spec-files__name {
  flex: 1 1 auto;
  min-width: 0;
  overflow-wrap: anywhere;
}

.pre-spec-files__empty {
  padding: 11px 12px;
  border-bottom: 1px solid var(--line);
  font-size: calc(var(--fs-small) + 2px);
  color: var(--sub);
}

.pre-spec-files__download {
  display: inline-flex;
  flex: 0 0 auto;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  border-radius: var(--radius-sm);
  color: var(--ink);
}

.pre-spec-files__download:hover,
.pre-spec-files__download:focus-visible {
  background: var(--teal-50);
  color: var(--accent-deep);
}

@media (min-width: 600px) {
  .pre-spec-summary {
    padding: 20px 24px 0;
  }

  .pre-spec-summary__dates {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .pre-spec-summary__date {
    padding: 16px 20px 18px;
    border-left: 1px solid var(--line);
  }

  .pre-spec-summary__date:first-child {
    padding-left: 0;
    border-left: 0;
  }

  .pre-spec-files__item {
    padding: 8px 16px;
  }
}

@media (max-width: 599.98px) {
  .page-body.pre-spec-body {
    padding-inline: 20px;
  }

  .ui-back.pre-spec-back {
    margin-bottom: 33.5px;
  }

  /* FR-BID-01.66 4차-1: 칩 왼쪽 · 하트 · AI 분석 오른쪽 끝이 한 줄(세로 가운데), 그 아래 제목, 알약 */
  .pre-spec-head {
    grid-template-areas:
      'chips actions'
      'title title'
      'pill pill';
    row-gap: 8px;
  }

  .pre-spec-head__chips {
    align-self: center;
    margin-bottom: 0;
  }

  .pre-spec-head__pill {
    grid-area: pill;
    justify-self: start;
  }
}
</style>
