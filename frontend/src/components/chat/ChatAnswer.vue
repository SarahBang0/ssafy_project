<script setup>
// FR-AI-01.15 AI 답 한 개: 마크다운 일부(굵게 · 제목 · 목록 · 문단)를 Vue 요소로 그리고,
// [근거 n]은 작은 번호 표시, 답 아래에는 「근거 n 문서 쪽」 목록을 둔다. v-html은 쓰지 않는다.
import { computed } from 'vue'

import ChatInline from '@/components/chat/ChatInline.vue'
import { parseChatMarkdown } from '@/utils/chatMarkdown'

const props = defineProps({
  text: { type: String, default: '' },
  // [{ n?, title, location, url? }] (n이 없으면 순서대로 1부터)
  citations: { type: Array, default: () => [] },
})

const sources = computed(() =>
  props.citations.map((cite, index) => ({
    n: Number.isInteger(cite.n) ? cite.n : index + 1,
    label: [cite.title, cite.location].filter(Boolean).join(' '),
  })),
)
const blocks = computed(() =>
  parseChatMarkdown(
    props.text,
    sources.value.map((source) => source.n),
  ),
)
// 대화창 제목이 h2라 답의 제목은 h3 · h4로 둔다
const headingTag = (level) => (level <= 2 ? 'h3' : 'h4')
</script>

<template>
  <div class="chat-answer">
    <template v-for="(block, index) in blocks" :key="index">
      <component
        :is="headingTag(block.level)"
        v-if="block.type === 'heading'"
        class="chat-answer__heading"
      >
        <ChatInline :pieces="block.pieces" />
      </component>

      <dl v-else-if="block.type === 'pairs'" class="chat-answer__pairs">
        <div
          v-for="(pair, i) in block.items"
          :key="i"
          class="chat-answer__pair"
          :class="{ 'chat-answer__pair--stacked': pair.stacked }"
        >
          <dt class="chat-answer__name">{{ pair.name }}</dt>
          <dd class="chat-answer__value"><ChatInline :pieces="pair.value" /></dd>
        </div>
      </dl>

      <component
        :is="block.ordered ? 'ol' : 'ul'"
        v-else-if="block.type === 'list'"
        class="chat-answer__list"
      >
        <li v-for="(item, i) in block.items" :key="i"><ChatInline :pieces="item" /></li>
      </component>

      <p v-else class="chat-answer__para">
        <template v-for="(line, i) in block.lines" :key="i">
          <br v-if="i > 0" />
          <ChatInline :pieces="line" />
        </template>
      </p>
    </template>

    <ol v-if="sources.length" class="chat-answer__sources" aria-label="근거">
      <li v-for="source in sources" :key="source.n" class="chat-answer__source">
        <span class="chat-answer__source-n">근거 {{ source.n }}</span>
        {{ source.label }}
      </li>
    </ol>
  </div>
</template>

<style scoped>
.chat-answer {
  display: flex;
  flex-direction: column;
  gap: 10px;
  min-width: 0;
}

.chat-answer :is(p, li, dt, dd, h3, h4) {
  margin: 0;
  line-height: 1.65;
  letter-spacing: 0;
  word-break: keep-all;
  overflow-wrap: anywhere;
}

.chat-answer__heading {
  font-size: var(--fs-card-title);
  font-weight: 700;
}

.chat-answer__list {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 0;
  padding-left: 1.4em;
}

.chat-answer__pairs {
  display: flex;
  flex-direction: column;
  margin: 0;
  border-top: 1px solid var(--line);
}

.chat-answer__pair {
  display: grid;
  grid-template-columns: minmax(5em, 32%) minmax(0, 1fr);
  gap: 4px 12px;
  padding: 8px 0;
  border-bottom: 1px solid var(--line);
}

.chat-answer__pair--stacked {
  grid-template-columns: minmax(0, 1fr);
}

.chat-answer__name {
  color: var(--sub);
  font-weight: 700;
}

/* 창이 좁으면(360px 화면) 이름 아래에 값을 둔다 */
@container chat (max-width: 420px) {
  .chat-answer__pair {
    grid-template-columns: minmax(0, 1fr);
  }
}

.chat-answer__sources {
  display: flex;
  flex-direction: column;
  gap: 2px;
  margin: 2px 0 0;
  padding: 8px 0 0;
  border-top: 1px dashed var(--line);
  color: var(--sub);
  font-size: var(--fs-meta);
  list-style: none;
}

.chat-answer__source-n {
  margin-right: 4px;
  color: var(--accent-strong);
  font-weight: 700;
}
</style>
