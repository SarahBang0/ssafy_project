<script setup>
import { nextTick, ref } from 'vue'
import { BookOpen } from '@lucide/vue'

import UiDialog from '@/components/ui/UiDialog.vue'
import UiMoreLink from '@/components/ui/UiMoreLink.vue'

// FR-BID-01.76: 홈의 「가이드」 책갈피 + 공공입찰 안내 창. 글은 고정 문구라 서버 요청 · 저장이 없고, 누를 때만 열린다
const STEPS = [
  {
    title: '나라장터에 업체 등록',
    desc: '사업자용 인증서로 등록을 신청하면 조달청이 확인하고 승인합니다.',
  },
  {
    title: '우리 회사에 맞는 공고 찾기',
    desc: '분야와 키워드를 정해 두면 맞는 공고만 모입니다.',
    to: '/recommended',
  },
  {
    title: '자격과 서류 확인',
    desc: '공고 상세의 「자격 검사」로 지원할 수 있는지 먼저 확인하십시오.',
  },
  {
    title: '나라장터에서 입찰서 제출',
    desc: '마감 시각 전까지 내야 합니다. 입찰떡에서는 제출할 수 없습니다.',
  },
  { title: '개찰과 계약', desc: '결과를 확인하고, 낙찰되면 기관과 계약합니다.' },
]
const TERMS = [
  { name: '사전규격', desc: '공고가 나가기 전에 미리 공개하는 사업 내용입니다.' },
  { name: '추정가격', desc: '예정가격이 정해지기 전에 기관이 산정한 금액입니다.' },
  { name: '입찰보증금', desc: '입찰에 참가할 때 내는 보증금입니다. 면제되기도 합니다.' },
  { name: '적격심사', desc: '낮은 가격을 낸 업체부터 이행 능력을 심사하는 방식입니다.' },
  { name: '협상에 의한 계약', desc: '제안서와 가격을 평가해 협상할 업체를 정하는 방식입니다.' },
]

// 창은 처음 누를 때 그린다. v-dialog는 그려져 있기만 해도 document에 keydown을 건다 (홈은 키를 가로채지 않는다, FR-BID-01.59)
const dialogMounted = ref(false)
const open = ref(false)

async function openGuide(event) {
  // Safari는 버튼을 눌러도 초점을 주지 않아, 창이 닫힐 때 돌아올 곳이 되도록 먼저 준다
  event.currentTarget.focus()
  dialogMounted.value = true
  await nextTick() // 닫힌 채로 그려진 뒤 열어야 창이 열기 전 초점(책갈피)을 기억한다
  open.value = true
}
</script>

<template>
  <div class="home-guide">
    <button
      type="button"
      class="home-guide__mark"
      aria-label="공공입찰 가이드 열기"
      @click="openGuide"
    >
      <span class="home-guide__shadow" aria-hidden="true">
        <span class="home-guide__ribbon">
          <span class="home-guide__text">
            <span v-for="char in '가이드'" :key="char" class="home-guide__char">{{ char }}</span>
          </span>
          <span class="home-guide__icon"><v-icon :icon="BookOpen" size="16" /></span>
        </span>
      </span>
    </button>
  </div>

  <UiDialog
    v-if="dialogMounted"
    v-model="open"
    title="공공입찰, 처음이십니까?"
    :max-width="880"
    class="home-guide-dialog"
  >
    <div class="home-guide__body">
      <p class="home-guide__lead">
        공공입찰은 국가와 공공기관이 일을 맡길 업체를 공개로 고르는 절차입니다. 입찰떡은 그중 용역
        공고를 모아 보여 드립니다.
      </p>
      <div class="home-guide__columns">
        <section>
          <h3 class="home-guide__heading">입찰은 이렇게 진행됩니다</h3>
          <ol class="home-guide__steps" role="list">
            <li v-for="(step, index) in STEPS" :key="step.title" class="home-guide__step">
              <span class="home-guide__no" aria-hidden="true">{{ index + 1 }}</span>
              <div>
                <p class="home-guide__name">{{ step.title }}</p>
                <p class="home-guide__desc">{{ step.desc }}</p>
                <UiMoreLink v-if="step.to" :to="step.to" @click="open = false"
                  >맞춤 공고 보기</UiMoreLink
                >
              </div>
            </li>
          </ol>
        </section>
        <section>
          <h3 class="home-guide__heading">자주 나오는 말</h3>
          <dl class="home-guide__terms">
            <div v-for="term in TERMS" :key="term.name" class="home-guide__term">
              <dt class="home-guide__name">{{ term.name }}</dt>
              <dd class="home-guide__desc">{{ term.desc }}</dd>
            </div>
          </dl>
        </section>
      </div>
      <p class="home-guide__note">
        참가 조건과 제출 서류는 공고마다 다릅니다. 내기 전에 나라장터 원문을 꼭 확인하십시오.
      </p>
    </div>
  </UiDialog>
</template>

<style scoped>
/* FR-BID-01.76: 높이 0이라 본문 자리를 밀지 않고 페이지와 함께 스크롤된다. 버튼 위 10px은 고정 헤더 뒤에 숨어, 내려와도 틈이 없다 */
.home-guide {
  position: relative;
  z-index: 2;
  height: 0;
  padding-inline: var(--page-pad);
}

/* left를 두지 않아 안쪽 여백(로고 왼쪽 끝)에서 시작한다 */
.home-guide__mark {
  position: absolute;
  top: -10px;
  display: block;
  width: 34px;
  height: 70px;
  margin-left: 5px;
  padding: 0;
  border: 0;
  background: transparent;
  cursor: pointer;
  transition: transform 0.25s;
}

.home-guide__mark:hover,
.home-guide__mark:focus-visible {
  transform: translateY(8px);
}

/* 초점 테두리는 clip-path로 자르지 않는 버튼에 둔다 */
.home-guide__mark:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

/* 그림자는 clip-path에 잘리지 않게 바깥 칸에 둔다 */
.home-guide__shadow {
  display: block;
  height: 100%;
  filter: drop-shadow(0 3px 5px color-mix(in srgb, var(--accent-strong) 28%, transparent));
}

.home-guide__ribbon {
  display: flex;
  flex-direction: column;
  align-items: center;
  height: 100%;
  /* 획 기준으로 헤더 아래 끝~「가」, 「드」~파인 꼭짓점이 둘 다 8쯤 */
  padding-top: 17px;
  background: linear-gradient(var(--accent-deeper), var(--accent-deep), var(--accent-strong));
  clip-path: polygon(0 0, 100% 0, 100% 100%, 50% calc(100% - 9px), 0 100%);
  color: var(--white);
}

/* writing-mode를 쓰면 글자가 옆으로 치우쳐, 가로쓰기 세 줄로 쌓는다 */
.home-guide__text {
  display: block;
  text-align: center;
}

.home-guide__char {
  display: block;
  font-size: 12px;
  font-weight: 700;
  line-height: 13px;
}

.home-guide__icon {
  display: none;
}

.home-guide__body {
  word-break: keep-all;
}

.home-guide__body p {
  margin: 0;
}

.home-guide__lead,
.home-guide__desc,
.home-guide__note {
  font-size: 15px;
}

.home-guide__columns {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 32px;
  margin-top: 24px;
}

.home-guide__heading {
  margin-bottom: 14px;
  font-size: 17px;
  font-weight: 700;
}

.home-guide__steps {
  padding: 0;
  list-style: none;
}

.home-guide__step {
  position: relative;
  display: flex;
  gap: 12px;
  padding-bottom: 18px;
}

.home-guide__step:last-child {
  padding-bottom: 0;
}

/* 다음 번호로 이어지는 세로선 */
.home-guide__step:not(:last-child)::before {
  content: '';
  position: absolute;
  top: 26px;
  bottom: 0;
  left: 12px;
  width: 2px;
  background: var(--teal-100);
}

.home-guide__no {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: var(--accent-deep);
  color: var(--white);
  font-size: var(--fs-small);
  font-weight: 700;
}

.home-guide__name {
  font-size: 16px;
  font-weight: 700;
}

.home-guide__desc {
  color: var(--sub);
}

.home-guide__terms {
  border-top: 2px solid var(--ink);
}

.home-guide__term {
  padding: 12px 0;
}

.home-guide__term + .home-guide__term {
  border-top: 1px solid var(--line);
}

.home-guide__body .home-guide__note {
  margin-top: 24px;
  padding: 12px 16px;
  border-radius: var(--radius-md);
  background: var(--bg);
}

:global(.home-guide-dialog .ui-dialog .ui-dialog__title) {
  font-size: 24px;
  word-break: keep-all;
}

@media (max-width: 959.98px) {
  .home-guide__mark {
    width: 28px;
    height: 38px;
    margin-left: 0;
  }

  /* 보이는 크기는 두고 누르는 영역만 가로 44 */
  .home-guide__mark::after {
    content: '';
    position: absolute;
    inset: 0 -8px;
  }

  .home-guide__mark:hover,
  .home-guide__mark:focus-visible {
    transform: translateY(4px);
  }

  .home-guide__ribbon {
    padding-top: 13px;
    clip-path: polygon(0 0, 100% 0, 100% 100%, 50% calc(100% - 7px), 0 100%);
  }

  .home-guide__text {
    display: none;
  }

  .home-guide__icon {
    display: flex;
  }

  .home-guide__columns {
    grid-template-columns: minmax(0, 1fr);
    gap: 24px;
  }

  :global(.home-guide-dialog .ui-dialog .ui-dialog__title) {
    font-size: 20px;
  }
}

@media (prefers-reduced-motion: reduce) {
  .home-guide__mark {
    transition: none;
  }

  .home-guide__mark:hover,
  .home-guide__mark:focus-visible {
    transform: none;
  }
}
</style>
