<script setup lang="ts">
import { computed } from 'vue'
import { Globe, Monitor, Music2 } from '@lucide/vue'
import type { PresenceActivityResponse } from '@/services/api'
import idea from '@/assets/presence/intellij-idea.svg'
import webstorm from '@/assets/presence/webstorm.svg'
import pycharm from '@/assets/presence/pycharm.svg'
import vscode from '@/assets/presence/visual-studio-code.svg'
import cursor from '@/assets/presence/cursor-icon.svg'
import codex from '@/assets/presence/codex.svg'
import chatgpt from '@/assets/presence/openai-icon.svg'
import chrome from '@/assets/presence/chrome.svg'
import edge from '@/assets/presence/microsoft-edge.svg'
import terminal from '@/assets/presence/terminal.svg'
import windowsTerminal from '@/assets/presence/windows-terminal.svg'
import powershell from '@/assets/presence/powershell.svg'
import cmd from '@/assets/presence/cmd.svg'
import wechat from '@/assets/presence/wechat.svg'
import feishu from '@/assets/presence/feishu.svg'
import qqMusic from '@/assets/presence/qq-music.svg'

const props = defineProps<{ activity: PresenceActivityResponse }>()
const icons: Record<string, string> = {
  IDEA: idea, WEBSTORM: webstorm, PYCHARM: pycharm, VSCODE: vscode, CURSOR: cursor,
  CODEX: codex, CHATGPT: chatgpt, CHROME: chrome, EDGE: edge, TERMINAL: terminal,
  WINDOWS_TERMINAL: windowsTerminal, POWERSHELL: powershell, CMD: cmd,
  WECHAT: wechat, FEISHU: feishu, QQ_MUSIC: qqMusic,
}
const icon = computed(() => icons[props.activity.type])
</script>

<template>
  <img v-if="icon" class="activity-icon" :src="icon" alt="" :data-type="activity.type" />
  <component v-else :is="activity.music ? Music2 : activity.type === 'BROWSER' ? Globe : Monitor"
    class="activity-icon" aria-hidden="true" />
</template>

<style scoped>
.activity-icon {
  flex: none;
  width: 1em;
  height: 1em;
  object-fit: contain;
  color: var(--accent);
}
[data-type='CURSOR'], [data-type='CODEX'], [data-type='CHATGPT'] {
  filter: var(--mono-icon-filter, none);
}
</style>
