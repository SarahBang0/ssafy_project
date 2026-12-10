<script setup>
// 「… →」 링크 (FR-BID-01.35 G5). 진한 청록 글자 + 옅은 청록 밑줄, 마우스 · 키보드 초점이면 화살표가 살짝 나가고
// 밑줄 위로 그라데이션 빛이 왼→오 한 번 지나간다 (모양은 tokens.css .ui-more-link). to는 router-link에 그대로 넘어간다.
// 화살표는 읽기 프로그램에 읽히지 않는다 (링크 이름은 글자만)
defineProps({
  to: { type: [String, Object], required: true },
})
</script>

<template>
  <router-link :to="to" class="ui-more-link"
    ><span class="ui-more-link__text"><slot /></span
    ><span class="ui-more-link__arrow" aria-hidden="true"> →</span></router-link
  >
</template>
