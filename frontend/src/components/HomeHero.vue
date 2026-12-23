<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'

import HomeHeroVisual from '@/components/home/HomeHeroVisual.vue'
import SearchBox from '@/components/SearchBox.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'
import { useAuthStore } from '@/stores/auth'
import { formatCollectedAt } from '@/utils/dateText'

// FR-BID-01.9 홈 첫 영역: 알약(기준 시각·오늘 건수) · 제목 · 검색창 · 맞춤 공고 링크.
// FR-BID-01.14 (디자인 시안 v2 F1 377:10570): 왼쪽 글 열 + 오른쪽 히어로 오브젝트. 설명 문단은 시안에서 숨겨 뺐다.
// FR-BID-01.20: 「SCROLL」 표시는 없앴고(FR-BID-01.53부터 구역 표시도 없다) 검색은 hero 모양(A5), 글자는 한 단계 올렸다(A1).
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
  <section class="home-hero" data-home-section="첫 화면">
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
          hero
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

        <UiMoreLink to="/recommended" class="home-hero__more">{{
          auth.isLoggedIn ? '맞춤 공고 보기' : '로그인하고 맞춤 공고 보기'
        }}</UiMoreLink>
      </div>

      <HomeHeroVisual class="home-hero__visual" />
    </div>
  </section>
</template>

<style scoped>
.home-hero {
  position: relative;
  overflow: hidden;
  padding: 120px var(--page-pad) 96px;
  /* BUG-1305: 바탕은 비워 둔다. 3D가 뜨기 전에도 뒤의 사이트 배경 그래픽(SiteBackdrop: 궤도 선 · 빛 점 · 빛 덩어리)이 보인다 */
  background: transparent;
}

/* FR-BID-01.61 (7차 추가 지시 S27): 이 구역에서만 뒤 배경(SiteBackdrop) 선 · 점 · 빛 덩어리를 11% 연하게 (FR-BID-01.71, 01.61의 28%에서 줄임).
   바탕색을 11% 덮으면 배경 그림과 바탕의 차이가 89%로 준다. 다른 화면 · 다른 구역은 그대로.
   아래 끝 240px은 smoothstep 곡선(정지점 9개, 01.27과 같은 방식)으로 0까지 줄여 다음 구역과의 경계가 보이지 않는다 */
.home-hero::before {
  content: '';
  position: absolute;
  inset: 0;
  background: color-mix(in srgb, var(--page-bg) 11%, transparent);
  pointer-events: none;
  -webkit-mask-image: linear-gradient(
    to bottom,
    #000 calc(100% - 240px),
    rgb(0 0 0 / 0.957) calc(100% - 210px),
    rgb(0 0 0 / 0.844) calc(100% - 180px),
    rgb(0 0 0 / 0.684) calc(100% - 150px),
    rgb(0 0 0 / 0.5) calc(100% - 120px),
    rgb(0 0 0 / 0.316) calc(100% - 90px),
    rgb(0 0 0 / 0.156) calc(100% - 60px),
    rgb(0 0 0 / 0.043) calc(100% - 30px),
    transparent 100%
  );
  mask-image: linear-gradient(
    to bottom,
    #000 calc(100% - 240px),
    rgb(0 0 0 / 0.957) calc(100% - 210px),
    rgb(0 0 0 / 0.844) calc(100% - 180px),
    rgb(0 0 0 / 0.684) calc(100% - 150px),
    rgb(0 0 0 / 0.5) calc(100% - 120px),
    rgb(0 0 0 / 0.316) calc(100% - 90px),
    rgb(0 0 0 / 0.156) calc(100% - 60px),
    rgb(0 0 0 / 0.043) calc(100% - 30px),
    transparent 100%
  );
}

.home-hero__inner {
  /* FR-BID-01.61: 글자 · 그림(3D 찰떡)은 배경 막 위 */
  position: relative;
  z-index: 1;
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

/* FR-BID-01.61: 왼쪽 글자 덩어리 뒤 아주 옅은 흰 빛. 글자 상자 안에 꼭 맞는 타원(closest-side)이라 상자 끝에서 이미 0이다.
   가운데 흰색 55% → 바깥 0%를 smoothstep 곡선으로 줄여 빛의 둘레가 선으로 보이지 않는다. 오른쪽(그림 쪽)은 40px만 넘친다 */
.home-hero__text::before {
  content: '';
  position: absolute;
  inset: -96px -40px -96px -120px;
  z-index: -1;
  background: radial-gradient(
    ellipse closest-side,
    rgb(255 255 255 / 0.55) 0%,
    rgb(255 255 255 / 0.526) 12.5%,
    rgb(255 255 255 / 0.464) 25%,
    rgb(255 255 255 / 0.376) 37.5%,
    rgb(255 255 255 / 0.275) 50%,
    rgb(255 255 255 / 0.174) 62.5%,
    rgb(255 255 255 / 0.086) 75%,
    rgb(255 255 255 / 0.024) 87.5%,
    transparent 100%
  );
  pointer-events: none;
}

/* FR-BID-01.33 6번(배포 검수 20): 테두리 없이 모서리 12 · 연한 청록 그림자만 */
.home-hero__pill.v-chip {
  height: auto;
  border: 0;
  border-radius: var(--radius-lg);
  padding: 6px 14px;
  background: var(--white);
  box-shadow: var(--shadow-card);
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
  /* FR-BID-01.33 6번(배포 검수 19): 알약과 제목 사이 34 → 20 */
  margin: 20px 0 38px;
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
  /* FR-BID-01.62 (7차 추가 지시 S28): 옅은 청록 1px 테두리. 그만큼 안쪽 여백을 1px 줄여 칩 크기 · 줄바꿈은 그대로(7px 16px → 6px 15px).
     12/18 14:34 예진 정정: 평소 테두리 = 마우스 · 초점일 때 채우는 바탕색 --teal-100 */
  padding: 6px 15px;
  border: 1px solid var(--teal-100);
  border-radius: var(--radius-sm);
  /* FR-BID-01.36 H1: --teal-50 바탕, 마우스 · 키보드 초점이면 밑줄 없이 2px 떠오르며 --teal-100 · 큰 그림자 */
  background: var(--teal-50);
  /* FR-BID-01.33 6번(배포 검수 21): 칩 버튼마다 연한 청록 그림자 */
  box-shadow: var(--shadow-card);
  /* 옅은 청록 바탕 위 대비 4.5:1 이상 (#0B6B78 5.58:1) */
  color: var(--stage-result-bg);
  font-size: var(--fs-hero-sub);
  font-weight: 500;
  text-decoration: none;
  transition:
    transform 160ms ease,
    background-color 160ms ease,
    border-color 160ms ease,
    box-shadow 160ms ease;
}

.home-hero__keyword:hover,
.home-hero__keyword:focus-visible {
  transform: translateY(-2px);
  background: var(--teal-100);
  /* FR-BID-01.62: 마우스 · 초점이면 바탕을 --teal-100으로 채우고, 테두리는 평소와 같은 색이라 바탕에 묻힌다(1px는 그대로라 크기가 흔들리지 않는다).
     키보드 초점 링(사이트 공통 :focus-visible)은 건드리지 않는다 (12/18 14:34 예진 정정) */
  border-color: var(--teal-100);
  box-shadow: var(--shadow-card-lift);
}

.home-hero__more {
  display: inline-block;
  margin-top: 28px;
  font-size: var(--fs-hero-sub);
}

.home-hero__visual {
  margin-right: -120px;
}

@media (prefers-reduced-motion: reduce) {
  .home-hero__line {
    animation: none;
  }

  /* H1: 동작 줄이기면 떠오르지 않고 색만 바뀐다 */
  .home-hero__keyword {
    transition: none;
  }

  .home-hero__keyword:hover,
  .home-hero__keyword:focus-visible {
    transform: none;
  }
}

/* 960 미만: 그림은 글 아래 작게 */
@media (max-width: 959.98px) {
  .home-hero {
    padding-top: 56px;
    padding-bottom: 48px;
  }

  .home-hero__inner {
    grid-template-columns: minmax(0, 1fr);
  }

  /* FR-BID-01.61: 한 줄 배치에서는 글자 위아래 여백 안 · 화면 끝까지만, 아래 그림 쪽으로는 16px만 */
  .home-hero__text::before {
    inset: -40px calc(var(--page-pad) * -1) -16px;
  }

  .home-hero__visual {
    max-width: 480px;
    margin: 0 auto;
  }
}
</style>
