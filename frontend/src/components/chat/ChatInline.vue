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
  vertical-align: super;
}
</style>
