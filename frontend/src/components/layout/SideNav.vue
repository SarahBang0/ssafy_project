<script setup>
import NavLink from '@/components/layout/NavLink.vue'

// 왼쪽 메뉴(LNB, 폭 --lnb-width: 1440 이상 240 · 미만 200). 디자인 시안 v2 LNB 377:4136 (FR-MYPAGE-01.9, 처음 모양 FR-MYPAGE-01.7): 머리칸(--lnb-head 바탕 + --white Bold, FR-MYPAGE-01.25), 항목 줄. 지금 항목 모양은 아래 FR-BID-01.40.
// 커뮤니티(D-86)와 공고 · 입찰 관리 · 우리 회사(SectionShell)가 같이 쓴다.
// groups: [{ key, title, to, selected, items: [{ key, label, to, active }], disabled, badge }]
// - selected: 지금 있는 항목. 하위 메뉴(items)가 없으면 aria-current="page", 있으면 그 아래 항목이 aria-current를 갖는다.
// - items가 있으면 그 묶음 아래에 늘 펼쳐 보인다. FR-BID-01.40 P3: 접기 화살표는 없다(하위 줄 40px · 14px).
// FR-BID-01.40 P3: 마우스 올림은 줄 전체 --teal-50(모서리 0), 지금 항목은 청록(--accent-deep) Bold + 왼쪽 막대 3px(회색 바탕 없음).
//   하위 항목이 지금 항목이면 그 항목만 이렇게 보이고 묶음 이름은 굵게 + 회색 바탕(--bg, FR-BOARD-02.10 5번).
// - disabled: 보이되 눌리지 않는다 (aria-disabled). badge는 옆에 붙는 작은 글자(「준비 중」)
// 슬롯 footer: 메뉴 아래 간격을 두고 놓는 것(글쓰기 버튼 · 안내 상자)
defineProps({
  title: { type: String, required: true },
  groups: { type: Array, required: true },
})
</script>

<template>
  <div class="side-nav">
    <nav :aria-label="title" class="side-nav__box">
      <div class="side-nav__head">{{ title }}</div>
      <div
        v-for="group in groups"
        :key="group.key"
        class="side-nav__group"
        :class="{ 'side-nav__group--selected': group.selected }"
      >
        <span
          v-if="group.disabled"
          class="side-nav__group-title side-nav__group-title--disabled d-flex justify-space-between"
          aria-disabled="true"
        >
          {{ group.title }}
          <span v-if="group.badge" class="text-caption">{{ group.badge }}</span>
        </span>
        <NavLink
          v-else
          :to="group.to"
          :current="group.selected && !group.items?.length ? 'page' : false"
          class="side-nav__group-title d-flex align-center"
          :class="{
            'side-nav__group-title--current': group.selected && !group.items?.length,
            'side-nav__group-title--open': group.items?.some((item) => item.active),
          }"
        >
          {{ group.title }}
        </NavLink>
        <ul v-if="group.items?.length" class="side-nav__items pb-2">
          <li v-for="item in group.items" :key="item.key">
            <NavLink
              :to="item.to"
              :current="item.active"
              class="side-nav__item d-flex align-center"
              :class="{ 'side-nav__item--active': item.active }"
            >
              {{ item.label }}
            </NavLink>
          </li>
        </ul>
      </div>
    </nav>
    <slot name="footer" />
  </div>
</template>

<style scoped>
.side-nav {
  width: var(--lnb-width);
}

.side-nav__box {
  background: var(--white);
  border: 1px solid var(--line);
}

.side-nav__head {
  /* FR-BID-01.66 2차-3: 상자 테두리(1px)를 덮어 지금 항목의 선과 왼쪽 끝을 맞춘다. 안쪽 여백을 1px 늘려 글자는 그대로 둔다 */
  margin: -1px -1px 0;
  padding: calc(1em + 1px) calc(1.15em + 1px) 1em;
  font-size: var(--fs-lnb-head);
  font-weight: 700;
  color: var(--white);
  background: var(--lnb-head);
}

.side-nav__group {
  border-top: 1px solid var(--line);
}

/* 첫 묶음은 윗선이 없다 (머리칸도 div라 :first-of-type은 맞지 않았다, FR-BID-01.66 2차-3) */
.side-nav__head + .side-nav__group {
  border-top: 0;
}

/* FR-BID-01.40 P3: 줄(묶음 이름 · 하위 항목)은 왼쪽 막대 3px 자리를 늘 비워 두어 지금 항목이 되어도 글자가 움직이지 않는다 */
.side-nav__group-title,
.side-nav__item {
  position: relative;
  border-left: 3px solid transparent;
  text-decoration: none;
}

.side-nav__group-title {
  padding: 0.9em 1.35em 0.9em calc(1.35em - 3px);
  font-size: var(--fs-lnb-item);
  font-weight: 500;
  color: var(--ink);
}

.side-nav__group--selected > .side-nav__group-title {
  font-weight: 700;
}

/* FR-BOARD-02.10 5번: 하위 항목이 골라진 묶음 이름 칸. 마우스 올림(--teal-50)은 아래 규칙이 덮는다 */
.side-nav__group-title--open {
  background: var(--bg);
}

.side-nav__group-title--disabled {
  color: var(--mute);
}

.side-nav__items {
  margin: 0;
  padding-left: 0;
  list-style: none;
}

/* 하위 항목: 높이 40 · 글자 14. 들여쓰기는 줄 안쪽 여백이라 마우스 올림 바탕은 메뉴 폭 끝까지 찬다 */
.side-nav__item {
  min-height: 40px;
  padding: 0 1.35em 0 calc(1.35em + 12px - 3px);
  font-size: var(--fs-small);
  color: var(--sub);
}

/* 마우스 올림: 줄 전체 민트, 모서리 0 */
a.side-nav__group-title:hover,
.side-nav__item:hover {
  background: var(--teal-50);
}

/* 지금 항목: 청록 Bold + 왼쪽 청록 막대 3px */
.side-nav__group-title--current,
.side-nav__item--active {
  /* FR-BID-01.66 3번: 상자 테두리(1px)를 덮게 1px 바깥에서 시작하고, 안쪽 여백을 1px 늘려 글자는 그대로 둔다 */
  margin-left: -1px;
  border-left-color: var(--accent-deep);
  color: var(--accent-deep);
  font-weight: 700;
}

.side-nav__group-title--current {
  padding-left: calc(1.35em - 2px);
}

/* FR-BID-01.66 2차-3: 선을 위아래 1px씩 늘려 묶음 구분선 · 상자 아래 테두리를 덮는다 (줄 위치는 그대로) */
.side-nav__group-title--current::before {
  content: '';
  position: absolute;
  top: -1px;
  bottom: -1px;
  left: -3px;
  width: 3px;
  background: var(--accent-deep);
}

.side-nav__item--active {
  padding-left: calc(1.35em + 12px - 2px);
}
</style>
