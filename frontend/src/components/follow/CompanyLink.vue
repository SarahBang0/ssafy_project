<script setup>
// 회사명 → 회사 화면 `/companies/:companyId` (D-84 2번). 탈퇴한 글쓴이는 글자만 보인다.
import { computed } from 'vue'

const props = defineProps({
  // { companyId, companyName, withdrawn }
  author: { type: Object, required: true },
})

const linkable = computed(() => !props.author.withdrawn && Boolean(props.author.companyId))
const name = computed(() => (props.author.withdrawn ? '탈퇴한 회원' : props.author.companyName))
</script>

<template>
  <router-link
    v-if="linkable"
    :to="{ path: `/companies/${author.companyId}`, state: { companyName: author.companyName } }"
    class="ui-link"
  >
    {{ name }}
  </router-link>
  <span v-else>{{ name }}</span>
</template>
