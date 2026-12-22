<script setup>
// 홈 서비스 소개 + 가입 띠 (FR-BID-01.14, 디자인 시안 v2 F1 377:10768). 비로그인 홈에만 둔다.
// FR-BID-01.18: 로그인 메인에도 같은 부품을 두고, 가입 띠(cta)만 비로그인에서 보인다.
// 세 칸은 이미 있는 화면으로 가는 링크만 있다. 가입 띠 문구는 「매일 확인해 보십시오」 (12/08 예진).
// FR-BID-01.28 (12/09 예진 지시 16): 소개 세 칸 + 얇은 가입 띠가 한 구역(멈춤)이고, 푸터와 함께 홈의 마지막 화면이다.
// FR-BID-01.69 10a: 세 칸 그림은 바탕이 투명한 webp라 multiply를 쓰지 않는다.
// FR-BID-01.34 (배포 검수 11 · 12 · 14~16 · 22~25): 제목 한 문장(「공공입찰」만 청록), 세 칸 문구 확정 · 그림 오른쪽 · ㄱ자 청록 윗선,
// 「바로 가기 →」 청록 글자 + 지나가는 밑줄, 가입 띠는 문구 대신 뒤집은 유리 그림 · 다른 청록 버튼과 같은 색.
import stepAsk from '@/assets/home/step-ask.webp'
import stepFind from '@/assets/home/step-find.webp'
import stepPrepare from '@/assets/home/step-prepare.webp'
import ctaGlass from '@/assets/home/cta-glass.jpg'

// FR-BID-01.41 5: 띠는 두 홈 모두 같은 모양이다. 로그인 회원이면 버튼만 「맞춤 공고 전체 보기 →」(/recommended)로 바뀐다.
defineProps({
  loggedIn: { type: Boolean, default: false },
})

const STEPS = [
  {
    no: '01',
    title: '맞춤 공고',
    desc: '회사 업종·지역·금액에 맞는 공고만 모아 보여 드립니다',
    link: { to: '/recommended', text: '맞춤 공고 바로 가기 →' },
    image: stepFind,
  },
  {
    no: '02',
    title: '입찰 준비',
    desc: '참가 자격을 미리 확인하고, 마감까지 할 일을 보드에서 챙깁니다',
    link: { to: '/plans', text: '입찰 진행 보드 바로 가기 →' },
    image: stepPrepare,
  },
  {
    no: '03',
    title: '질문과 리뷰',
    desc: '공고 내용은 AI에게 묻고, 발주 기관 이야기는 다른 회사 리뷰로 확인합니다',
    link: { to: '/posts', text: '커뮤니티 바로 가기 →' },
    image: stepAsk,
  },
]
</script>

<template>
  <section class="home-intro" data-home-section="서비스 소개">
    <p class="home-intro__eyebrow" aria-hidden="true">HOW IT WORKS</p>
    <h2 class="home-intro__title">
      중소기업의 <span class="home-intro__accent">공공입찰</span>,
      <span class="home-intro__keep">입찰떡이 돕습니다</span>
    </h2>

    <ol class="home-intro__steps">
      <li v-for="step in STEPS" :key="step.no" class="home-intro__step">
        <div class="home-intro__body">
          <p class="home-intro__no">{{ step.no }}</p>
          <h3 class="home-intro__step-title">{{ step.title }}</h3>
          <p class="home-intro__desc">{{ step.desc }}</p>
          <router-link :to="step.link.to" class="home-intro__link">{{
            step.link.text
          }}</router-link>
        </div>
        <img :src="step.image" alt="" width="125" height="125" class="home-intro__img" />
      </li>
    </ol>

    <!-- FR-BID-01.28 2: 얇은 띠. FR-BID-01.34 5번: 왼쪽은 문구 대신 좌우로 뒤집은 유리 그림, 오른쪽 버튼.
         FR-BID-01.41 5: 로그인 메인에도 둔다 (버튼만 맞춤 공고 전체 보기) -->
    <div class="home-intro__cta">
      <img :src="ctaGlass" alt="" class="home-intro__glass" aria-hidden="true" />
      <router-link :to="loggedIn ? '/recommended' : '/signup'" class="home-intro__cta-btn">{{
        loggedIn ? '맞춤 공고 전체 보기 →' : '회원가입하고 맞춤 공고 받기 →'
      }}</router-link>
    </div>
  </section>
</template>

<style scoped>
.home-intro {
  /* 세 칸 뒤 흰 판(.home-intro__steps::before, z-index −1)이 사이트 배경 위 · 내용 아래에 오게 */
  position: relative;
  isolation: isolate;
  /* FR-BID-01.53: 홈 아래 구역은 같은 위아래 여백(--home-section-pad, 폭마다 tokens.css가 바꾼다) */
  padding-inline: var(--page-pad);
  padding-block: var(--home-section-pad);
  /* 흰 판이 칸 양옆으로 160px 나가도 화면 폭(960~1280 여백 40~150)을 넘겨 가로 스크롤을 만들지 않게 */
  overflow-x: clip;
  /* 바탕은 비워 둔다: 뒤에 사이트 배경 그래픽(SiteBackdrop, FR-MYPAGE-01.18)이 보인다 */
  background: transparent;
}

.home-intro__eyebrow {
  margin-bottom: 12px;
  color: var(--accent-strong);
  /* FR-BID-01.34 1번(배포 검수 16): 2px 키움 */
  font-size: calc(var(--fs-small) + 2px);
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

.home-intro__accent {
  color: var(--accent-strong);
}

/* 「입찰떡이 돕습니다」는 줄이 바뀌어도 한 덩어리 (배포 검수 14) */
.home-intro__keep {
  white-space: nowrap;
}

.home-intro__steps {
  position: relative;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  /* FR-BID-01.36 H4: 세 칸 전체 폭은 그대로, 칸 사이를 넓혀(30 → 64) 칸 폭이 줄어든다 */
  gap: 64px;
  margin-top: 48px;
  list-style: none;
}

/* FR-BID-01.36 H4: 세 칸 뒤 흰 그라데이션 판. 칸 양옆으로 넓게(160px) 깔아 배경 곡선이 01칸 글자 뒤로 덜 비친다.
   가장자리 네 곳은 배경으로 녹인다 (가로는 바탕, 세로는 마스크) */
.home-intro__steps::before {
  content: '';
  position: absolute;
  inset: -48px -160px;
  z-index: -1;
  background: linear-gradient(
    to right,
    var(--board-white-0),
    var(--board-white) 200px,
    var(--board-white) calc(100% - 200px),
    var(--board-white-0)
  );
  mask-image: linear-gradient(
    to bottom,
    transparent,
    #000 48px,
    #000 calc(100% - 48px),
    transparent
  );
  pointer-events: none;
}

/* FR-BID-01.34 3 · 4번: 왼쪽 글(번호 · 제목 · 설명 · 링크) · 오른쪽 위 그림. 검은 윗선 대신 ㄱ자 청록 그라데이션 선
   (위: 연한 청록 → 청록, 오른쪽: 청록 → 투명) + 연한 청록 그늘. 박스 베벨이 아닌 선이다 (베벨은 AI에만, 01.32) */
.home-intro__step {
  position: relative;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  min-width: 0;
  padding: 28px 20px 8px 0;
}

.home-intro__step::before,
.home-intro__step::after {
  content: '';
  position: absolute;
  top: 0;
  pointer-events: none;
}

/* FR-BID-01.36 H4 · FR-BID-01.69 10c: ㄱ자 선을 한 상자의 위 · 오른쪽 테두리 자리로 그려 꺾이는 모서리를 바깥 6px · 안쪽 4px로 둥글게.
   바탕 두 겹(위: 연한 청록 → 청록, 오른쪽: 청록 → 투명)을 테두리 자리에만 보이게 마스크로 안쪽을 뺀다.
   바탕은 안쪽 곡선까지 덮게 6px로 칠하고 선 두께 2px은 마스크가 지킨다. 오른쪽은 곡선이 끝나는 6px까지 같은 색이라 이음새가 없다 */
.home-intro__step::before {
  right: 0;
  left: 0;
  height: 64px;
  border: 2px solid transparent;
  border-bottom: 0;
  border-left: 0;
  border-radius: 0 var(--radius-md) 0 0;
  background:
    linear-gradient(to right, var(--accent-soft), var(--accent-strong)) top / 100% 6px no-repeat
      border-box,
    linear-gradient(to bottom, var(--accent-strong) 6px, transparent) right / 6px 100% no-repeat
      border-box;
  mask-image: linear-gradient(#000, #000), linear-gradient(#000, #000);
  mask-clip: padding-box, border-box;
  mask-composite: exclude;
}

/* 위 선 아래 연한 청록 그늘 (마스크 밖이라 따로) */
.home-intro__step::after {
  right: var(--radius-md);
  left: 0;
  height: 2px;
  box-shadow: var(--shadow-teal-line);
}

.home-intro__body {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 10px;
  min-width: 0;
}

.home-intro__img {
  flex: none;
  /* FR-BID-01.36 H4: 찰떡 그림 약 1.3배 (96 → 125) */
  width: 125px;
  height: 125px;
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

/* FR-BID-01.34 3번: 청록 글자(대비 4.5:1 이상). 마우스 · 키보드 초점이면 청록 그라데이션 밑줄이 왼쪽에서 오른쪽으로 지나가며 그어진다 */
.home-intro__link {
  margin-top: 4px;
  padding-bottom: 3px;
  background: linear-gradient(to right, var(--accent-soft), var(--accent), var(--accent-deep)) left
    bottom / 0 2px no-repeat;
  color: var(--accent-deep);
  font-size: var(--fs-body);
  font-weight: 600;
  text-decoration: none;
  transition: background-size 0.45s ease-out;
}

.home-intro__link:hover,
.home-intro__link:focus-visible {
  background-size: 100% 2px;
}

@media (prefers-reduced-motion: reduce) {
  .home-intro__link {
    transition: none;
  }
}

/* FR-BID-01.69 10b: 마우스가 있는 넓은 화면에서 칸에 마우스를 올리거나 링크에 키보드 초점이 오면 칸 전체가 6px 떠오른다.
   바탕만 왼쪽 20 · 아래 16만큼 바깥으로 넓히고 (늘어난 만큼 padding) 글자 자리와 가만히 있을 때의 모습은 그대로다.
   home-reveal의 transform과 부딪히지 않게 translate를 쓴다 */
@media (min-width: 960px) and (hover: hover) {
  .home-intro__step {
    margin: 0 0 -16px -20px;
    padding: 28px 20px 24px;
    border-radius: var(--radius-sm) var(--radius-md) var(--radius-sm) var(--radius-sm);
    transition:
      translate 0.25s ease,
      background-color 0.25s ease,
      box-shadow 0.25s ease;
  }

  .home-intro__step::before,
  .home-intro__step::after {
    left: 20px;
    transition: left 0.25s ease;
  }

  .home-intro__step:hover,
  .home-intro__step:has(.home-intro__link:focus-visible) {
    translate: 0 -6px;
    background-color: var(--white);
    box-shadow: var(--shadow-card-lift);
  }

  /* 위 선은 카드 왼쪽 끝까지 이어진다 */
  .home-intro__step:hover::before,
  .home-intro__step:hover::after,
  .home-intro__step:has(.home-intro__link:focus-visible)::before,
  .home-intro__step:has(.home-intro__link:focus-visible)::after {
    left: 0;
  }

  /* 떠오른 뒤 아래 끝 6px에서 마우스가 벗어나 떨리지 않게, 올린 동안 카드 아래에 투명한 누름 자리를 둔다 */
  .home-intro__step:hover .home-intro__body::after {
    content: '';
    position: absolute;
    inset: 100% 0 auto 0;
    height: 6px;
  }

  /* 동작 줄이기: 자리는 그대로, 바탕 · 그림자만 바뀐다 */
  @media (prefers-reduced-motion: reduce) {
    .home-intro__step {
      transition:
        background-color 0.25s ease,
        box-shadow 0.25s ease;
    }

    .home-intro__step::before,
    .home-intro__step::after {
      transition: none;
    }

    .home-intro__step:hover,
    .home-intro__step:has(.home-intro__link:focus-visible) {
      translate: none;
    }
  }
}

/* FR-BID-01.28 2: 얇은 가입 띠. 높이 100~120 · 한 줄 (왼쪽 글, 오른쪽 버튼) */
.home-intro__cta {
  position: relative;
  display: flex;
  align-items: center;
  /* 문구가 없어 버튼만 오른쪽 */
  justify-content: flex-end;
  gap: 24px;
  min-height: 108px;
  margin-top: 56px;
  padding: 20px 40px;
  overflow: hidden;
  border-radius: var(--radius-md);
  background: var(--page-bg);
  box-shadow: var(--shadow-card);
}

/* FR-BID-01.34 5번(배포 검수 11): 문구 자리(왼쪽)에 유리 그림을 좌우로 뒤집어 둔다. 띠 끝에 닿는 위 · 아래 · 왼쪽 가장자리는 부드럽게 사라진다 */
.home-intro__glass {
  position: absolute;
  top: 0;
  left: 0;
  width: min(48%, 560px);
  height: 100%;
  object-fit: cover;
  object-position: right 40%;
  opacity: 0.85;
  mix-blend-mode: multiply;
  pointer-events: none;
  transform: scaleX(-1);
  mask-image:
    linear-gradient(to left, transparent, #000 22%, #000 72%, transparent),
    linear-gradient(to bottom, transparent, #000 30%, #000 70%, transparent);
  mask-composite: intersect;
}

.home-intro__cta-btn {
  position: relative;
  flex: none;
  display: inline-block;
  padding: 14px 24px;
  border-radius: var(--radius-sm);
  /* FR-BID-01.34 5번(배포 검수 12): 다른 청록 버튼과 같은 청록 계열. 흰 글자 대비 4.5:1을 지키려고 한 단계 진한 --accent-deep(5.9:1).
     --accent-strong(UiAiButton 바탕)은 4.1:1이라 16px 글자에 모자란다. 마우스 올리면 밑줄 */
  background: var(--accent-deep);
  color: var(--white);
  font-size: var(--fs-body);
  font-weight: 700;
  text-decoration: none;
}

.home-intro__cta-btn:hover {
  text-decoration: underline;
}

.home-intro__cta-btn:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

/* 960 미만: 띠는 두 줄 (글 위, 버튼 아래) */
@media (max-width: 959.98px) {
  .home-intro__steps {
    grid-template-columns: minmax(0, 1fr);
    gap: 40px;
  }

  .home-intro__cta {
    padding: 20px 32px;
  }
}

@media (max-width: 599.98px) {
  /* 600 미만: 그림이 위, 버튼이 아래 (버튼 글자를 그림이 덮지 않게) */
  .home-intro__cta {
    flex-direction: column;
    align-items: stretch;
    gap: 0;
    padding: 0 0 20px;
  }

  .home-intro__glass {
    position: static;
    width: 100%;
    height: 120px;
  }

  .home-intro__cta-btn {
    margin-inline: 20px;
    text-align: center;
  }

  /* FR-BID-01.69 10d: 세 칸 줄이기 */
  .home-intro__steps {
    gap: 20px;
    margin-top: 32px;
  }

  .home-intro__step {
    gap: 12px;
    padding: 18px 16px 4px 0;
  }

  .home-intro__body {
    gap: 4px;
  }

  .home-intro__img {
    width: 76px;
    height: 76px;
  }

  .home-intro__desc {
    font-size: 15px;
    line-height: 1.55;
  }

  .home-intro__link {
    font-size: 15px;
  }

  .home-intro__steps::before {
    inset: -24px calc(-1 * var(--page-pad));
  }
}
</style>
