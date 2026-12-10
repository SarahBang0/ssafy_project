<script setup>
// 홈 서비스 소개 + 가입 띠 (FR-BID-01.14, 디자인 시안 v2 F1 377:10768). 비로그인 홈에만 둔다.
// FR-BID-01.18: 로그인 메인에도 같은 부품을 두고, 가입 띠(cta)만 비로그인에서 보인다.
// 세 칸은 이미 있는 화면으로 가는 링크만 있다. 가입 띠 문구는 「매일 확인해 보십시오」 (12/08 예진).
// FR-BID-01.28 (12/09 예진 지시 16): 소개 세 칸 + 얇은 가입 띠가 한 구역(멈춤)이고, 푸터와 함께 홈의 마지막 화면이다.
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
  <section class="home-intro home-snap home-intro--last">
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

    <!-- FR-BID-01.28 2: 로그인 전만 있는 얇은 가입 띠 (한 줄: 왼쪽 글 · 오른쪽 버튼, 960 미만은 두 줄) -->
    <div v-if="cta" class="home-intro__cta">
      <img :src="ctaGlass" alt="" class="home-intro__glass" aria-hidden="true" />
      <p class="home-intro__cta-title">우리 회사에 맞는 공고, 매일 확인해 보십시오</p>
      <router-link to="/signup" class="home-intro__cta-btn"
        >회원가입하고 맞춤 공고 받기 →</router-link
      >
    </div>
  </section>
</template>

<style scoped>
.home-intro {
  padding: 120px var(--page-pad);
  /* 바탕은 비워 둔다: 뒤에 사이트 배경 그래픽(SiteBackdrop, FR-MYPAGE-01.18)이 보인다 */
  background: transparent;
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

/* FR-BID-01.28 2: 얇은 가입 띠. 높이 100~120 · 한 줄 (왼쪽 글, 오른쪽 버튼) */
.home-intro__cta {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  min-height: 108px;
  margin-top: 56px;
  padding: 20px 40px;
  overflow: hidden;
  border-radius: var(--radius-md);
  background: var(--page-bg);
  box-shadow: var(--shadow-card);
}

/* 유리 종이 그림은 띠 오른쪽에 작게. 띠 끝에 닿는 위 · 아래 · 오른쪽 가장자리가 부드럽게 사라진다 (딱 잘린 선 없음) */
.home-intro__glass {
  position: absolute;
  top: 0;
  right: 0;
  width: min(36%, 420px);
  height: 100%;
  object-fit: cover;
  object-position: right 40%;
  opacity: 0.8;
  mix-blend-mode: multiply;
  pointer-events: none;
  mask-image:
    linear-gradient(to left, transparent, #000 28%, #000 70%, transparent),
    linear-gradient(to bottom, transparent, #000 30%, #000 70%, transparent);
  mask-composite: intersect;
}

.home-intro__cta-title {
  position: relative;
  min-width: 0;
  color: var(--ink);
  font-size: calc(var(--fs-display) * 0.6);
  font-weight: 700;
  line-height: 1.35;
  word-break: keep-all;
}

.home-intro__cta-btn {
  position: relative;
  flex: none;
  display: inline-block;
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
}

/* FR-BID-01.28 1 · 3: 구역마다 한 화면일 때(01.20 3번과 같은 조건) 이 구역은 마지막이라 「화면 − 헤더 − 푸터」 높이로 두어
   푸터와 함께 한 화면이 된다. 1920×1080 · 1440×900에서 다 들어오게 위아래 여백을 줄인다.
   높이 800처럼 내용이 더 길면 구역이 늘어나고, 구역 위에서 멈춘 뒤 그 안을 자유롭게 내려가 푸터까지 본다 (01.20 3번) */
@media (min-width: 960px) and (min-height: 700px) {
  .home-intro {
    /* 푸터(AppFooter) 높이: 위 선 1 + 위아래 여백 29 · 29 + 서비스 이름 한 줄(글자 × 1.5) */
    --home-footer-h: calc(59px + var(--fs-card-title) * 1.5);

    padding-block: 32px;
  }

  .home-intro__steps {
    margin-top: 32px;
  }

  .home-intro__step {
    gap: 10px;
    padding-top: 20px;
  }

  .home-intro__cta {
    margin-top: 40px;
  }

  .home-intro--last {
    min-height: calc(100svh - var(--header-h) - var(--home-footer-h));
  }
}

/* 960 미만: 띠는 두 줄 (글 위, 버튼 아래) */
@media (max-width: 959.98px) {
  .home-intro__steps {
    grid-template-columns: minmax(0, 1fr);
  }

  .home-intro__br {
    display: none;
  }

  .home-intro__cta {
    flex-direction: column;
    align-items: flex-start;
    gap: 16px;
    padding: 28px 32px;
  }

  .home-intro__glass {
    width: 60%;
    opacity: 0.35;
  }
}

@media (max-width: 599.98px) {
  .home-intro {
    padding-block: 56px;
  }

  .home-intro__cta {
    padding: 24px 20px;
  }
}
</style>
