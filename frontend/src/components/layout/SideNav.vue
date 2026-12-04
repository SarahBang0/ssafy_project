<script setup>
import NavLink from '@/components/layout/NavLink.vue'

// 왼쪽 메뉴(LNB). 머리 제목과 묶음 목록을 받아 그린다. 지금은 커뮤니티만 쓴다 (D-86, 나중에 입찰 관리·회사 설정도 같이 쓴다).
// groups: [{ key, title, to, selected, items: [{ key, label, to, active }], disabled, badge }]
// - selected: 지금 있는 묶음 (왼쪽 굵은 선). items가 있으면 그 묶음 아래에 펼쳐 보인다.
// - disabled: 보이되 눌리지 않는다 (aria-disabled). badge는 옆에 붙는 작은 글자(「준비 중」)
// 슬롯 footer: 메뉴 아래 간격을 두고 놓는 것(글쓰기 버튼·안내 상자)
defineProps({
  title: { type: String, required: true },
  groups: { type: Array, required: true },
})
</script>

<template>
  <div class="side-nav">
    <nav :aria-label="title" class="side-nav__box">
      <div class="side-nav__head bg-grey-darken-3 text-subtitle-1 font-weight-bold px-4 py-3">
        {{ title }}
      </div>
      <div
        v-for="group in groups"
        :key="group.key"
        class="side-nav__group"
        :class="{ 'side-nav__group--selected': group.selected }"
      >
        <span
          v-if="group.disabled"
          class="side-nav__group-title text-body-2 text-grey d-flex justify-space-between px-4 py-3"
          aria-disabled="true"
        >
          {{ group.title }}
          <span v-if="group.badge" class="text-caption">{{ group.badge }}</span>
        </span>
        <NavLink
          v-else
          :to="group.to"
          class="side-nav__group-title text-body-2 font-weight-medium d-block px-4 py-3"
        >
          {{ group.title }}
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
.side-nav__box {
  border: 1px solid #e0e0e0;
  border-radius: 4px;
  overflow: hidden;
}

.side-nav__head {
  color: #fff;
}

.side-nav__group {
  border-top: 1px solid #e0e0e0;
  border-left: 3px solid transparent;
}

.side-nav__group--selected {
  border-left-color: #212121;
}

.side-nav__group:first-of-type {
  border-top: 0;
}

.side-nav__group-title,
.side-nav__item {
  color: inherit;
  text-decoration: none;
}

.side-nav__items {
  list-style: none;
  padding-left: 12px;
}

.side-nav__item {
  color: #616161;
}

.side-nav__item--active {
  color: #212121;
}
</style>
