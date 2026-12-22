<script setup>
// FR-AI-01.15 한 줄 글 조각(chatMarkdown parseInline 결과)을 그린다. 글은 늘 글자로만 넣는다 (v-html 없음).
defineProps({
  pieces: { type: Array, default: () => [] },
})
</script>

<template>
  <template v-for="(piece, i) in pieces" :key="i">
    <sup v-if="piece.type === 'cite'" class="chat-cite" :aria-label="`근거 ${piece.n}`">{{
      piece.n
    }}</sup>
    <strong v-else-if="piece.bold">{{ piece.text }}</strong>
    <template v-else>{{ piece.text }}</template>
  </template>
</template>

<style scoped>
.chat-cite {
  /* FR-AI-01.21: Vuetify 기본 sup(top: -0.5em)를 덮고 칩 가운데를 옆 글자 가운데에 맞춘다.
     middle은 영문 소문자 가운데라 한글 가운데까지 조금 올린다. relative라 줄 높이는 그대로다 */
  position: relative;
  top: -0.1em;
  display: inline-block;
  min-width: 1.4em;
  margin-left: 2px;
  padding: 0 4px;
  border-radius: var(--radius-sm);
  background: var(--accent-soft);
  color: var(--accent-strong);
  font-size: var(--fs-chip);
  font-weight: 700;
  line-height: 1.5;
  text-align: center;
  vertical-align: middle;
}
</style>
