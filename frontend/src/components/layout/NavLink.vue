<script setup>
// 안쪽 이동 링크. router-link의 자동 aria-current(주소 쿼리를 비교하지 않아 여러 항목에 붙는다)를 쓰지 않고,
// 지금 화면인지(current)는 부른 쪽이 정한다. true면 aria-current="true", 글자('page')면 그 값이다 (LNB 항목, FR-MYPAGE-01.7).
defineOptions({ inheritAttrs: false })
const props = defineProps({
  to: { type: String, required: true },
  current: { type: [Boolean, String], default: false },
})
const ariaCurrent = () => (props.current === true ? 'true' : props.current || undefined)
</script>

<template>
  <router-link v-slot="{ href, navigate }" :to="to" custom>
    <a v-bind="$attrs" :href="href" :aria-current="ariaCurrent()" @click="navigate">
      <slot />
    </a>
  </router-link>
</template>
