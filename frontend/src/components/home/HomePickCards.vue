<script setup>
import { computed } from 'vue'

import UiDday from '@/components/ui/UiDday.vue'
import { useChatStore } from '@/stores/chat'
import { bidChatTarget } from '@/utils/chatTarget'
import { formatDeadline } from '@/utils/dateText'
import { formatPrice } from '@/utils/moneyText'
import chaltteok from '@/assets/home/step-find.jpg'

// FR-BID-01.15 로그인 메인 오른쪽 맞춤 공고 카드 묶음 (디자인 시안 v2 F2 377:10797 · 찰떡 누름 377:11095).
// 맞춤 공고 앞 3건을 겹친 카드로 보이고, 앞 카드 위 찰떡 · 말풍선을 누르면 그 공고가 연결된 챗봇 창이 열린다.
// 점수 글자 · 「오늘 새로 N」 배지는 서버 값이 없어 넣지 않는다 (수용 기준 2 · 3). 뒤 두 장은 꾸밈이라 읽기 프로그램에서 감춘다.
const props = defineProps({
  // 맞춤 공고 (07 BidSummary) 앞에서부터 최대 3건. 첫 건이 앞 카드다.
  bids: { type: Array, required: true },
  now: { type: Date, default: () => new Date() },
})

const BUBBLE = '이 공고, AI에게 물어보시겠습니까?'

const chat = useChatStore()
const front = computed(() => props.bids[0])
const backs = computed(() => props.bids.slice(1, 3).reverse())
const price = (bid) => formatPrice(bid.estimatedPrice, bid.budgetAmount)
const deadline = (bid) => formatDeadline(bid.closeAt, props.now)

function ask() {
  chat.showWith(bidChatTarget(front.value, props.now))
}
</script>

<template>
  <div class="pick" data-testid="home-pick">
    <div
      v-for="(bid, index) in backs"
      :key="bid.bidNoticeNo"
      class="pick__card pick__card--back"
      :class="`pick__card--back-${backs.length - index}`"
      aria-hidden="true"
    >
      <p class="pick__top">
        <UiDday :close-at="bid.closeAt" :now="now" />
        <span class="pick__agency">{{ bid.demandAgencyName }}</span>
      </p>
      <p class="pick__title">{{ bid.title }}</p>
    </div>

    <article class="pick__card pick__card--front">
      <p class="pick__top">
        <UiDday :close-at="front.closeAt" :now="now" />
        <span v-if="front.demandAgencyName" class="pick__agency">{{ front.demandAgencyName }}</span>
      </p>
      <h2 class="pick__title">
        <router-link :to="`/bids/${front.bidNoticeNo}`" class="pick__link">{{
          front.title
        }}</router-link>
      </h2>
      <p class="pick__meta ui-num">
        <span class="pick__price">{{ price(front) }}</span>
        <span class="pick__bar" aria-hidden="true" />
        <span>{{ deadline(front) }}</span>
      </p>
    </article>

    <!-- 찰떡과 말풍선은 한 버튼이다 -->
    <button type="button" class="pick__ask" data-testid="home-pick-ask" @click="ask">
      <span class="pick__bubble">{{ BUBBLE }} <b aria-hidden="true">→</b></span>
      <span class="pick__mochi" aria-hidden="true">
        <img :src="chaltteok" alt="" width="225" height="225" />
      </span>
    </button>
  </div>
</template>

<style scoped>
.pick {
  position: relative;
  min-width: 0;
  padding-top: 150px;
}

.pick__card {
  border: 1px solid var(--white);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-float);
}

.pick__card--back {
  position: absolute;
  right: 0;
  left: 12%;
  padding: 28px 30px 40px;
  overflow: hidden;
  pointer-events: none;
}

.pick__card--back-2 {
  top: 0;
  opacity: 0.45;
  filter: blur(1px);
  transform: rotate(-6deg);
}

.pick__card--back-1 {
  top: 70px;
  left: 6%;
  opacity: 0.7;
  transform: rotate(-3deg);
}

.pick__card--front {
  position: relative;
  padding: 30px;
}

.pick__top {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.pick__agency {
  min-width: 0;
  color: var(--sub);
  font-size: var(--fs-small);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pick__title {
  margin-top: 16px;
  color: var(--ink);
  font-size: var(--fs-row-title);
  font-weight: 700;
  line-height: 1.4;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.pick__card--back .pick__title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.pick__link {
  color: inherit;
  text-decoration: none;
}

.pick__link:hover {
  text-decoration: underline;
}

.pick__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 12px;
  margin-top: 16px;
  color: var(--sub);
  font-size: var(--fs-small);
}

.pick__price {
  color: var(--ink);
  font-weight: 500;
}

.pick__bar {
  width: 1px;
  height: 12px;
  background: var(--border);
}

/* 찰떡은 앞 카드 오른쪽 위에 앉고, 말풍선은 그 왼쪽 위에 뜬다 */
.pick__ask {
  position: absolute;
  z-index: 1;
  top: 44px;
  right: 8%;
  display: flex;
  align-items: flex-end;
  gap: 8px;
  max-width: 100%;
  text-align: left;
}

.pick__bubble {
  position: relative;
  flex: 0 1 auto;
  min-width: 0;
  margin-bottom: 70px;
  padding: 12px 16px 12px 18px;
  border: 1px solid var(--accent);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
  font-size: var(--fs-small);
  font-weight: 500;
  word-break: keep-all;
}

.pick__bubble b {
  color: var(--accent-strong);
}

.pick__mochi {
  position: relative;
  flex: none;
  width: 122px;
  height: 86px;
  overflow: hidden;
  border-radius: 61px 61px 26px 26px;
  animation: pick-bob 3.2s ease-in-out infinite;
}

.pick__mochi img {
  position: absolute;
  top: -73px;
  left: -50px;
  width: 225px;
  height: 225px;
  mix-blend-mode: multiply;
}

.pick__ask:hover .pick__bubble,
.pick__ask:focus-visible .pick__bubble {
  border-color: var(--accent-strong);
  text-decoration: underline;
}

.pick__ask:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 4px;
  border-radius: var(--radius-md);
}

@keyframes pick-bob {
  0%,
  100% {
    transform: translateY(0);
  }

  50% {
    transform: translateY(-6px);
  }
}

@media (prefers-reduced-motion: reduce) {
  .pick__mochi {
    animation: none;
  }
}

/* 좁은 화면: 뒤 카드는 빼고 말풍선 · 찰떡을 카드 위에 한 줄로 둔다 */
@media (max-width: 599.98px) {
  .pick {
    display: flex;
    flex-direction: column;
    padding-top: 0;
  }

  .pick__card--back {
    display: none;
  }

  .pick__ask {
    position: relative;
    inset: auto;
    order: -1;
    justify-content: flex-end;
    width: 100%;
    margin-bottom: -18px;
  }

  .pick__bubble {
    margin-bottom: 40px;
  }

  .pick__mochi {
    width: 92px;
    height: 66px;
  }

  .pick__mochi img {
    top: -58px;
    left: -40px;
    width: 172px;
    height: 172px;
  }

  .pick__card--front {
    padding: 22px 20px;
  }
}
</style>
