<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'

import { getNotifications } from '@/api/notifications'
import { useNotificationStore } from '@/stores/notifications'
import { formatDday } from '@/utils/dateText'
import { notificationTarget } from '@/utils/notificationText'
import { ArrowRight, Clock, FileText, MessageSquare, SquareCheck } from '@lucide/vue'

// FR-BID-01.13 로그인 메인 할 일 카드.
// FR-BID-01.18 (디자이너 검수 2차, 시안 377:11012): 검색창 폭 한 줄에 4칸. 숫자 + 오른쪽 위 청록 아이콘.
// FR-BID-01.21 (C1): 4칸 기본 모양이 같다(첫 칸만 청록이던 규칙을 뺐다). 마우스 올림 · 초점은 테두리 없이 연한 청록 바탕.
//   커뮤니티는 숫자 자리에 둥근 말풍선 아이콘, 오른쪽 위에 작은 화살표다.
// 숫자는 정확히 셀 수 있는 것만 보드(GET /api/plans, 포기한 카드는 서버가 뺌)로 센다:
//   마감 임박 = 마감 전 · 취소 아님이고 D-3 이내(D-day 포함), 준비 중 = 「준비」 칸, 체크리스트 = 완료/전체 합.
// 보드를 부르는 중 · 실패면 숫자 대신 화살표다. 보드는 HomeMain이 한 번 불러 넘긴다 (2구역 「찜 진행 중」과 같은 응답).
// FR-BID-01.24: 넷째 칸은 「새 댓글 n」(안 읽은 COMMENT_NEW 수, 종 배지와 같은 응답)이고 알림함으로 간다. 0도 숫자로 보인다.
//   (FR-BID-01.41부터 수를 몰라도 칸은 그대로이고 숫자 자리만 화살표다. 예전 커뮤니티 바로가기는 없앴다.)
// FR-BID-01.41 1(L1 · L8): 「마감 임박」은 찜 진행 중(/me/watches?status=ACTIVE, 기본 정렬이 마감순), 「준비 중」은 보드 「준비」 단계(/plans?stage=PREP), 「체크리스트」는 보드(/plans)로 간다.
//   넷째 칸은 늘 「새 댓글」이다(수를 모르면 숫자 자리에 화살표). 누르면 안 읽은 COMMENT_NEW의 글로 가고 그 알림을 읽음으로 바꾼다.
//   그런 알림이 없거나 목록을 못 받으면 알림함 「커뮤니티」 탭(/me/notifications?tab=community)으로 간다 (링크 주소 = 새 탭 열기도 같다). BUG-1732
// FR-BID-01.37 L3: 테두리 없이 연한 청록 그림자(--shadow-card). 윗줄에 청록 아이콘 + 이름, 아래에 숫자(또는 화살표 · 말풍선)를 크게.
const props = defineProps({
  // 보드 카드 목록. null이면 부르는 중이거나 실패
  board: { type: Array, default: null },
  // 안 읽은 「새 댓글」 수 (FR-BID-01.22). null이면 모름
  commentCount: { type: Number, default: null },
  now: { type: Date, default: () => new Date() },
})

const CLOSING_DAYS = 3

function isClosingSoon(card) {
  if (card.closed || card.canceled) return false
  const dday = formatDday(card.closeAt, props.now)
  if (!dday || dday === '마감') return false
  return dday === 'D-day' || Number(dday.slice(2)) <= CLOSING_DAYS
}

const counts = computed(() => {
  if (!props.board) return null
  const done = props.board.reduce((sum, card) => sum + (card.checklistDone ?? 0), 0)
  const total = props.board.reduce((sum, card) => sum + (card.checklistTotal ?? 0), 0)
  return {
    closing: String(props.board.filter(isClosingSoon).length),
    prep: String(props.board.filter((card) => card.stage === 'PREP').length),
    checklist: `${done}/${total}`,
  }
})

const cards = computed(() => [
  {
    key: 'closing',
    title: '마감 임박',
    to: '/me/watches?status=ACTIVE',
    icon: Clock,
    value: counts.value?.closing,
  },
  {
    key: 'prep',
    title: '준비 중',
    to: '/plans?stage=PREP',
    icon: FileText,
    value: counts.value?.prep,
  },
  {
    key: 'checklist',
    title: '체크리스트',
    to: '/plans',
    icon: SquareCheck,
    value: counts.value?.checklist,
  },
  {
    key: 'comments',
    title: '새 댓글',
    to: '/me/notifications?tab=community',
    icon: MessageSquare,
    value: Number.isFinite(props.commentCount) ? String(props.commentCount) : null,
  },
])

// 「새 댓글」 누르기. 새 탭 열기(Ctrl · Cmd · Shift · 가운데 버튼)는 기본 동작(알림함 주소)을 그대로 둔다.
const router = useRouter()
const notifications = useNotificationStore()
const opening = ref(false)

async function openComments(event) {
  if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || event.button > 0) return
  event.preventDefault()
  if (opening.value) return
  opening.value = true
  let target = '/me/notifications?tab=community'
  try {
    const page = await getNotifications({ page: 1, size: 20, group: 'COMMUNITY' })
    const hit = (page?.items ?? []).find(
      (item) => item.type === 'COMMENT_NEW' && !item.read && item.linkId,
    )
    if (hit) {
      target = notificationTarget(hit) ?? target
      // 읽음 처리는 기다리지 않는다 (실패해도 이동)
      notifications.markRead(hit.id, hit.type)
    }
  } catch {
    // 목록을 못 받으면 알림함으로
  }
  opening.value = false
  router.push(target)
}

function onCardClick(card, event, navigate) {
  if (card.key === 'comments') openComments(event)
  else navigate(event)
}
</script>

<template>
  <section class="home-tasks" aria-labelledby="home-tasks-title">
    <!-- FR-BID-01.15 (디자인 시안 v2 F2): 시안에 제목 글자가 없어 읽기 프로그램에만 둔다 -->
    <h2 id="home-tasks-title" class="home-tasks__title d-sr-only">무엇을 하시겠습니까?</h2>
    <ul class="home-tasks__list">
      <li v-for="card in cards" :key="card.key">
        <router-link v-slot="{ href, navigate }" :to="card.to" custom>
          <a
            :href="href"
            class="home-tasks__card"
            :data-testid="`home-task-${card.key}`"
            @click="onCardClick(card, $event, navigate)"
          >
            <span class="home-tasks__head">
              <v-icon :icon="card.icon" size="16" class="home-tasks__icon" aria-hidden="true" />
              <span class="home-tasks__name">{{ card.title }}</span>
            </span>
            <span v-if="card.value != null" class="home-tasks__num ui-num">{{ card.value }}</span>
            <v-icon v-else :icon="ArrowRight" size="24" class="home-tasks__go" aria-hidden="true" />
          </a>
        </router-link>
      </li>
    </ul>
  </section>
</template>

<style scoped>
.home-tasks__list {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 12px;
  max-width: 624px;
  margin: 0;
  padding: 0;
  list-style: none;
  container-type: inline-size;
}

/* FR-BID-01.37 L3: 흰 카드 · 테두리 없이 연한 청록 그림자. 윗줄 아이콘 + 이름, 아래 큰 숫자
   (FR-BID-01.65 2: 로그인 전 히어로 키워드 칩과 같은 1px --teal-100 테두리(12/22 예진 결정). 크기가 그대로이도록 padding을 1px씩 줄임) */
.home-tasks__card {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 12px;
  height: 100%;
  min-height: 118px;
  padding: 17px 13px 17px 15px;
  border: 1px solid var(--teal-100);
  border-radius: var(--radius-md);
  background: var(--white);
  box-shadow: var(--shadow-card);
  color: var(--ink);
  text-decoration: none;
  transition: background-color 150ms ease;
}

/* 마우스 올림 · 초점: 연한 청록 바탕 */
.home-tasks__card:hover,
.home-tasks__card:focus-visible {
  background: var(--teal-50);
}

/* 키보드 초점은 바탕에 더해 청록 외곽선으로 보이게 한다 (마우스 올림은 바탕만) */
.home-tasks__card:focus-visible {
  outline: 2px solid var(--accent-strong);
  outline-offset: 2px;
}

.home-tasks__head {
  display: flex;
  align-items: center;
  gap: 4px;
  min-width: 0;
}

.home-tasks__num {
  font-size: var(--fs-band-title);
  font-weight: 700;
  line-height: 1.2;
  font-variant-numeric: tabular-nums;
}

.home-tasks__go {
  color: var(--ink);
}

.home-tasks__name {
  color: var(--ink-soft);
  font-size: 15px;
  font-weight: 600;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.home-tasks__icon {
  flex: none;
  /* FR-MYPAGE-01.28: 16px 아이콘의 잉크 높이가 이름 글자(14~15px) 키와 같다. 위아래 여백 없이 윗줄 가운데에 둔다 */
  margin: 0;
  color: var(--ink);
}

/* 4열인데 목록이 좁으면(960~1440px, 칸 폭 93~126px) 숫자가 아이콘과 겹치고 「체크리스트」가 끊긴다 (BUG-1223).
   목록 폭으로 재서 글자 · 여백을 줄인다 (아이콘 크기는 size 속성이 인라인이라 그대로). 1920(목록 556px)과 600 미만(아래 따로)은 그대로 둔다.
   L3부터 아이콘은 이름 앞에 있어 모서리 자리는 없다 */
@media (min-width: 600px) {
  @container (max-width: 549.98px) {
    /* 아이콘(16) + 4 + 「체크리스트」 14px(약 61px)가 칸 폭 101px(1024)에서도 한 줄에 들도록 좌우 여백을 줄인다 (L3) */
    .home-tasks__card {
      padding: 13px 7px 13px 9px;
    }

    .home-tasks__num {
      font-size: 24px;
    }

    .home-tasks__name {
      font-size: 14px;
    }
  }

  /* 960~1000px(칸 93px)은 그래도 「체크리스트」가 끊기므로 그 폭에서만 아이콘을 이름 위로 쌓는다 */
  @container (max-width: 419.98px) {
    .home-tasks__head {
      flex-direction: column;
      align-items: flex-start;
    }
  }
}

@media (min-width: 600px) {
  /* FR-BID-01.69 14: 화살표는 오른쪽 아래. 그림 안쪽 여백(4px)을 빼고 보이는 끝이 왼쪽 여백과 같게 1px 내민다 */
  .home-tasks__go {
    align-self: flex-end;
    margin-right: -1px;
  }
}

/* FR-BID-01.69 9c: 600 미만도 한 줄에 4칸. 작은 칸이라 아이콘은 숨기고 이름 · 숫자를 가운데에 둔다 */
@media (max-width: 599.98px) {
  .home-tasks__list {
    gap: 6px;
  }

  .home-tasks__card {
    align-items: center;
    justify-content: center;
    gap: 2px;
    min-height: 60px;
    padding: 8px 2px;
    text-align: center;
  }

  .home-tasks__icon {
    display: none;
  }

  .home-tasks__name {
    font-size: 13px;
    letter-spacing: -0.01em;
    white-space: nowrap;
  }

  /* 고정폭 숫자를 끄고 자간을 조금 줄여 「120/124」도 양옆 여백을 두고 든다 */
  .home-tasks__num {
    font-size: 18px;
    font-variant-numeric: normal;
    letter-spacing: -0.02em;
    white-space: nowrap;
  }
}

/* FR-BID-01.69 16: 360 미만은 칸이 68px 안팎이라 숫자를 더 줄인다 */
@media (max-width: 359.98px) {
  .home-tasks__num {
    font-size: 16px;
  }
}
</style>
