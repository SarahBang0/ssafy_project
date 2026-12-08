<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'
import SearchBox from '@/components/SearchBox.vue'
import { useAuthStore } from '@/stores/auth'
import { formatCollectedAt } from '@/utils/dateText'

// FR-BID-01.9 홈 첫 영역: 알약(기준 시각·오늘 건수) · 제목 · 검색창 · 맞춤 공고 링크.
// FR-BID-01.14 (디자인 시안 v2 F1 377:10570): 왼쪽 글 열 + 오른쪽 히어로 오브젝트. 설명 문단은 시안에서 숨겨 뺐다.
// 분야 키워드 칩은 정해 둔 검색어로 /bids?keyword= 이동만 한다 (검색창과 같은 이동).
const props = defineProps({
  // 기준 시각(ISO 8601). null이면 알약에서 기준 부분만 뺀다.
  collectedAt: { type: String, default: null },
  // 오늘 올라온 공고 건수. 없으면(불러오기 전·실패) 알약이 없다.
  todayCount: { type: Number, default: null },
})

const router = useRouter()
const auth = useAuthStore()

const pillText = computed(() => {
  if (props.todayCount === null || props.todayCount === undefined) return null
  const parts = [formatCollectedAt(props.collectedAt), `오늘 올라온 공고 ${props.todayCount}건`]
  return parts.filter(Boolean).join(' · ')
})

// 비면 /bids, 아니면 /bids?keyword=<검색어> (BID.md FR-BID-01 정한 것 25번)
const KEYWORDS = ['정보시스템 개발', '홈페이지 구축', '시설관리', '홍보 · 행사']
const keywordTo = (keyword) => ({ path: '/bids', query: { keyword } })

function onSearch(text) {
  router.push(text ? { path: '/bids', query: { keyword: text } } : { path: '/bids' })
}
</script>

<template>
  <section class="home-hero home-snap">
    <div class="home-hero__inner">
      <div class="home-hero__text">
        <v-chip v-if="pillText" class="home-hero__pill" variant="outlined" size="small">
          <span class="home-hero__dot" aria-hidden="true" />{{ pillText }}
        </v-chip>

        <!-- 시안: 줄마다 아래에서 올라온다 (움직임 줄이기면 끈다) -->
        <h1 class="home-hero__title">
          <span class="home-hero__line">우리 회사에 맞는</span>
          <span class="home-hero__line home-hero__line--accent">공공입찰 공고,</span>
          <span class="home-hero__line">찰떡같이 알려 드립니다</span>
        </h1>

        <SearchBox
          class="home-hero__search"
          placeholder="공고명으로 검색하십시오 (예: 시스템 구축)"
          @search="onSearch"
        />

        <ul class="home-hero__keywords" aria-label="분야 키워드로 찾기">
          <li v-for="keyword in KEYWORDS" :key="keyword">
            <router-link :to="keywordTo(keyword)" class="home-hero__keyword">{{
              keyword
            }}</router-link>
          </li>
        </ul>

        <router-link to="/recommended" class="home-hero__more">
          {{ auth.isLoggedIn ? '맞춤 공고 보기 →' : '로그인하고 맞춤 공고 보기 →' }}
        </router-link>
      </div>

      <HomeHeroVisual class="home-hero__visual" />
    </div>
    <p class="home-hero__scroll" aria-hidden="true"><span />SCROLL</p>
  </section>
</template>

<style scoped>
.home-hero {
  position: relative;
  overflow: hidden;
  padding: 120px var(--page-pad) 96px;
  background: var(--page-bg);
}

.home-hero__inner {
  display: grid;
  grid-template-columns: minmax(0, 672px) minmax(0, 1fr);
  align-items: center;
  gap: 24px;
}

.home-hero__text {
  position: relative;
  z-index: 1;
  min-width: 0;
}

.home-hero__pill.v-chip {
  height: auto;
  border-radius: var(--radius-sm);
  padding: 6px 14px;
  border-color: var(--line);
  background: var(--white);
  color: var(--ink);
  font-size: var(--fs-meta);
  white-space: normal;
}

.home-hero__dot {
  flex: none;
  width: 7px;
  height: 7px;
  margin-right: 8px;
  border-radius: 50%;
  background: var(--accent);
}

.home-hero__title {
  display: flex;
  flex-direction: column;
  margin: 34px 0 38px;
  color: var(--ink);
  font-size: var(--fs-hero);
  font-weight: 700;
  line-height: 1.24;
  letter-spacing: 0;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-hero__line {
  animation: home-hero-rise 0.7s cubic-bezier(0.2, 0.7, 0.2, 1) both;
}

.home-hero__line:nth-child(2) {
  animation-delay: 0.12s;
}

.home-hero__line:nth-child(3) {
  animation-delay: 0.24s;
}

.home-hero__line--accent {
  color: var(--accent-strong);
}

@keyframes home-hero-rise {
  from {
    opacity: 0;
    transform: translateY(24px);
  }

  to {
    opacity: 1;
    transform: none;
  }
}

.home-hero__search {
  max-width: 624px;
}

.home-hero__keywords {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 16px;
  list-style: none;
}

.home-hero__keyword {
  display: inline-block;
  padding: 7px 16px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  /* 옅은 청록 바탕 위 대비 4.5:1 이상 (#0B6B78 5.58:1) */
  color: var(--stage-result-bg);
  font-size: var(--fs-small);
  font-weight: 500;
  text-decoration: none;
}

.home-hero__keyword:hover {
  text-decoration: underline;
}

.home-hero__more {
  display: inline-block;
  margin-top: 28px;
  color: var(--accent-strong);
  font-size: var(--fs-small);
  font-weight: 700;
  text-decoration: none;
}

.home-hero__more:hover {
  text-decoration: underline;
}

.home-hero__visual {
  margin-right: -120px;
}

.home-hero__scroll {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 72px;
  color: var(--sub);
  font-size: var(--fs-chip);
  letter-spacing: 0.1em;
}

.home-hero__scroll span {
  width: 34px;
  height: 1px;
  background: var(--sub);
}

@media (prefers-reduced-motion: reduce) {
  .home-hero__line {
    animation: none;
  }
}

/* 960 미만: 그림은 글 아래 작게, SCROLL 표시는 뺀다 */
@media (max-width: 959.98px) {
  .home-hero {
    padding-top: 56px;
    padding-bottom: 48px;
  }

  .home-hero__inner {
    grid-template-columns: minmax(0, 1fr);
  }

  .home-hero__visual {
    max-width: 480px;
    margin: 0 auto;
  }

  .home-hero__scroll {
    display: none;
  }
}
</style>
