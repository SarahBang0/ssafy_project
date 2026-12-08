<script setup>
import NavLink from '@/components/layout/NavLink.vue'

// 왼쪽 메뉴(LNB, 폭 200). 확정 시안 C1 모양 (FR-MYPAGE-01.7): 검은 머리(묶음 이름), 항목 줄, 지금 항목은 왼쪽 강조선 + 연한 바탕 + 굵게.
// 커뮤니티(D-86)와 공고 · 입찰 관리 · 우리 회사(SectionShell)가 같이 쓴다.
// groups: [{ key, title, to, selected, items: [{ key, label, to, active }], disabled, badge }]
// - selected: 지금 있는 항목. 하위 메뉴(items)가 없으면 aria-current="page", 있으면 그 아래 항목이 aria-current를 갖는다.
// - items가 있으면 화살표를 붙이고 그 묶음 아래에 펼쳐 보인다 (화살표는 하위 메뉴가 있을 때만).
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
          class="side-nav__group-title d-flex align-center justify-space-between"
        >
          {{ group.title }}
          <v-icon
            v-if="group.items?.length"
            :icon="group.selected ? 'mdi-chevron-down' : 'mdi-chevron-right'"
            size="16"
            aria-hidden="true"
          />
        </NavLink>
        <ul v-if="group.items?.length" class="side-nav__items text-body-2 pb-2">
          <li v-for="item in group.items" :key="item.key">
            <NavLink
              :to="item.to"
              :current="item.active"
              class="side-nav__item d-block px-4 py-1"
              :class="{ 'side-nav__item--active font-weight-bold': item.active }"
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
  width: 200px;
}

.side-nav__box {
  border: 1px solid var(--line);
}

.side-nav__head {
  padding: 16px 18px;
  font-size: 1rem;
  font-weight: 700;
  color: var(--white);
  background: var(--ink);
}

.side-nav__group {
  border-top: 1px solid var(--line);
  border-left: 3px solid transparent;
}

.side-nav__group:first-of-type {
  border-top: 0;
}

.side-nav__group--selected {
  border-left-color: var(--accent);
  background: var(--bg2);
}

.side-nav__group-title {
  padding: 12px 16px;
  font-size: 0.875rem;
  color: var(--ink);
  text-decoration: none;
}

.side-nav__group--selected > .side-nav__group-title {
  font-weight: 700;
}

.side-nav__group-title--disabled {
  color: var(--mute);
}

.side-nav__item {
  color: var(--sub);
  text-decoration: none;
}

.side-nav__items {
  list-style: none;
  padding-left: 12px;
}

.side-nav__item--active {
  color: var(--ink);
}
</style>
