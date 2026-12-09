<script setup>
// 홈 서비스 소개 + 가입 띠 (FR-BID-01.14, 디자인 시안 v2 F1 377:10768). 비로그인 홈에만 둔다.
// FR-BID-01.18: 로그인 메인에도 같은 부품을 두고, 가입 띠(cta)만 비로그인에서 보인다.
// 세 칸은 이미 있는 화면으로 가는 링크만 있다. 가입 띠 문구는 「매일 확인해 보십시오」 (12/08 예진).
// FR-BID-01.28: 소개(한 화면 · 멈춤)와 가입 상자(푸터와 함께 마지막 화면)를 두 구역으로 나눈다.
// 그림 바탕은 순백(255)이라 multiply로 칸 배경과 같은 색이 된다.
import stepAsk from '@/assets/home/step-ask.jpg'
import stepFind from '@/assets/home/step-find.jpg'
import stepPrepare from '@/assets/home/step-prepare.jpg'
import ctaGlass from '@/assets/home/cta-glass.jpg'

defineProps({
  cta: { type: Boolean, default: true },
})

const STEPS = [
  {
    no: '01',
    title: '찾기',
    lines: ['공고와 사전규격을', '우리 회사 조건으로 골라 드립니다'],
    link: { to: '/recommended', text: '맞춤 공고 바로 가기 →' },
    image: stepFind,
  },
  {
    no: '02',
    title: '준비',
    lines: ['자격 검사 · 체크리스트 · 입찰 진행 보드로', '마감까지 놓치지 않습니다'],
    link: { to: '/plans', text: '입찰 진행 보드 바로 가기 →' },
    image: stepPrepare,
  },
  {
    no: '03',
    title: '묻고 나누기',
    lines: ['AI에게 공고를 묻고,', '다른 회사의 경험과 기관 리뷰를 봅니다'],
    link: { to: '/posts', text: '커뮤니티 바로 가기 →' },
    image: stepAsk,
  },
]
</script>

<template>
  <section class="home-intro home-snap" :class="{ 'home-intro--last': !cta }">
    <p class="home-intro__eyebrow" aria-hidden="true">HOW IT WORKS</p>
    <h2 class="home-intro__title">
      중소기업의 공공입찰, 찾기부터 준비까지<br class="home-intro__br" />
      입찰떡이 돕습니다
    </h2>

    <ol class="home-intro__steps">
      <li v-for="step in STEPS" :key="step.no" class="home-intro__step">
        <img :src="step.image" alt="" width="112" height="112" class="home-intro__img" />
        <p class="home-intro__no">{{ step.no }}</p>
        <h3 class="home-intro__step-title">{{ step.title }}</h3>
        <p class="home-intro__desc">
          <template v-for="(line, i) in step.lines" :key="line"><br v-if="i" />{{ line }}</template>
        </p>
        <router-link :to="step.link.to" class="home-intro__link">{{ step.link.text }}</router-link>
      </li>
    </ol>
  </section>

  <!-- FR-BID-01.28 2: 가입 상자 구역은 따로 멈추지 않는다. 푸터(scroll-snap-align: end)와 함께 마지막 화면이 된다 -->
  <section v-if="cta" class="home-intro-cta">
    <div class="home-intro__cta">
      <img :src="ctaGlass" alt="" class="home-intro__glass" aria-hidden="true" />
      <p class="home-intro__cta-title">우리 회사에 맞는 공고,<br />매일 확인해 보십시오</p>
      <router-link to="/signup" class="home-intro__cta-btn"
        >회원가입하고 맞춤 공고 받기 →</router-link
      >
    </div>
  </section>
</template>

<style scoped>
.home-intro {
  padding: 120px var(--page-pad);
  background: var(--page-bg);
}

.home-intro__eyebrow {
  margin-bottom: 12px;
  color: var(--accent-strong);
  font-size: var(--fs-small);
  font-weight: 700;
  letter-spacing: 0.04em;
}

.home-intro__title {
  color: var(--ink);
  font-size: var(--fs-display);
  font-weight: 700;
  line-height: 1.24;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-intro__steps {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 30px;
  margin-top: 48px;
  list-style: none;
}

.home-intro__step {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 14px;
  min-width: 0;
  padding-top: 28px;
  border-top: 2px solid var(--ink);
}

.home-intro__img {
  width: 112px;
  height: 112px;
  mix-blend-mode: multiply;
}

.home-intro__no {
  color: var(--accent-strong);
  font-size: var(--fs-body);
  font-weight: 700;
}

.home-intro__step-title {
  color: var(--ink);
  font-size: calc(var(--fs-display) * 0.76);
  font-weight: 700;
}

.home-intro__desc {
  color: var(--sub);
  font-size: var(--fs-body);
  line-height: 1.65;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-intro__link {
  color: var(--ink);
  font-size: var(--fs-body);
  font-weight: 500;
  text-decoration: none;
}

.home-intro__link:hover {
  text-decoration: underline;
}

.home-intro-cta {
  padding: 0 var(--page-pad) 120px;
  background: var(--page-bg);
}

.home-intro__cta {
  position: relative;
  overflow: hidden;
  padding: 52px 56px;
  border-radius: var(--radius-md);
  background: var(--page-bg);
  box-shadow: var(--shadow-card);
}

.home-intro__glass {
  position: absolute;
  top: 0;
  right: 0;
  width: min(60%, 720px);
  height: 100%;
  object-fit: cover;
  object-position: right 40%;
  opacity: 0.8;
  mix-blend-mode: multiply;
  pointer-events: none;
  /* FR-BID-01.28 5: 상자 끝(오른쪽 · 위 · 아래)에 닿는 유리 가장자리는 부드럽게 사라진다 */
  mask-image:
    linear-gradient(to left, transparent, #000 24%),
    linear-gradient(to bottom, transparent, #000 18%, #000 82%, transparent);
  mask-composite: intersect;
}

.home-intro__cta-title {
  position: relative;
  color: var(--ink);
  font-size: calc(var(--fs-display) * 0.9);
  font-weight: 700;
  line-height: 1.35;
  word-break: keep-all;
}

.home-intro__cta-btn {
  position: relative;
  display: inline-block;
  margin-top: 24px;
  padding: 14px 24px;
  border-radius: var(--radius-sm);
  /* 흰 글자 대비 4.5:1 이상 (#0B6B78 6.2:1). 누를 때도 바탕은 그대로 두고 밑줄만 */
  background: var(--stage-result-bg);
  color: var(--white);
  font-size: var(--fs-body);
  font-weight: 700;
  text-decoration: none;
}

.home-intro__cta-btn:hover {
  text-decoration: underline;
}

@media (max-width: 1439.98px) {
  .home-intro {
    padding-block: 88px;
  }

  .home-intro-cta {
    padding-bottom: 88px;
  }
}

/* FR-BID-01.28 1 · 2: 구역마다 한 화면일 때(01.20 3번과 같은 조건) 소개는 높이 800 안에 들어오게 최소 여백을 줄이고,
   마지막 구역(가입 상자, 로그인 후는 소개)은 「화면 − 헤더 − 푸터」 높이로 두어 푸터와 함께 한 화면이 된다 */
@media (min-width: 960px) and (min-height: 700px) {
  .home-intro,
  .home-intro-cta {
    /* 푸터(AppFooter) 높이: 위 선 1 + 위아래 여백 29 · 29 + 서비스 이름 한 줄(글자 × 1.5) */
    --home-footer-h: calc(59px + var(--fs-card-title) * 1.5);
  }

  .home-intro {
    padding-block: 48px;
  }

  .home-intro--last {
    min-height: calc(100svh - var(--header-h) - var(--home-footer-h));
  }

  .home-intro-cta {
    display: flex;
    flex-direction: column;
    justify-content: center;
    min-height: calc(100svh - var(--header-h) - var(--home-footer-h));
    padding-block: 48px;
  }
}

@media (max-width: 959.98px) {
  .home-intro__steps {
    grid-template-columns: minmax(0, 1fr);
  }

  .home-intro__br {
    display: none;
  }

  .home-intro__glass {
    opacity: 0.35;
  }
}

@media (max-width: 599.98px) {
  .home-intro {
    padding-block: 56px;
  }

  .home-intro-cta {
    padding-bottom: 56px;
  }

  .home-intro__cta {
    padding: 32px 20px;
  }
}
</style>
