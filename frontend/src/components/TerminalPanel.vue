<template>
  <div ref="terminalRef" class="terminal-panel"></div>
</template>

<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Terminal } from '@xterm/xterm'
import { FitAddon } from '@xterm/addon-fit'
import '@xterm/xterm/css/xterm.css'
import { getToken } from '@/api/request'

const props = defineProps<{ sessionId?: number | null; envCode?: string | null }>()

const terminalRef = ref<HTMLDivElement | null>(null)

let term: Terminal | null = null
let fitAddon: FitAddon | null = null
let ws: WebSocket | null = null
let inputBuffer = ''
let currentPrompt = ''
let history: string[] = []
let historyIndex = -1

function connect() {
  closeWs()
  if (!terminalRef.value || !term) return
  const token = getToken()
  if (!token) return
  const proto = location.protocol === 'https:' ? 'wss:' : 'ws:'
  let url = `${proto}//${location.host}/ws/terminal?token=${encodeURIComponent(token)}`
  if (props.sessionId) {
    url += `&sessionId=${props.sessionId}`
  } else if (props.envCode) {
    // 自由练习：告诉后端当前页面是哪个环境，终端才不会落到默认的 HIS
    url += `&env=${encodeURIComponent(props.envCode)}`
  }
  ws = new WebSocket(url)
  ws.onmessage = (ev) => {
    try {
      const msg = JSON.parse(ev.data as string)
      if (msg.type === 'output') {
        term?.write(msg.text)
      } else if (msg.type === 'prompt') {
        currentPrompt = msg.text
        term?.write(msg.text)
      } else if (msg.type === 'clear') {
        term?.clear()
      }
    } catch {
      term?.write(ev.data as string)
    }
  }
}

function closeWs() {
  if (ws) {
    ws.onmessage = null
    ws.close()
    ws = null
  }
}

function resetLine() {
  inputBuffer = ''
  historyIndex = -1
}

function replaceInput(text: string) {
  const toDelete = inputBuffer.length
  if (toDelete > 0) {
    term?.write('\b \b'.repeat(toDelete))
  }
  inputBuffer = text
  term?.write(text)
}

function submitLine() {
  const cmd = inputBuffer
  resetLine()
  term?.write('\r\n')
  if (cmd.trim() === 'clear') {
    term?.clear()
    term?.write(currentPrompt)
    return
  }
  if (cmd.trim() !== '') {
    history.push(cmd)
  }
  if (ws && ws.readyState === WebSocket.OPEN) {
    ws.send(JSON.stringify({ type: 'input', text: cmd }))
  } else {
    term?.write('（终端未连接）\r\n')
    term?.write(currentPrompt)
  }
}

function handleKey(key: string, domEvent: KeyboardEvent) {
  if (domEvent.isComposing) return
  if (domEvent.key === 'Enter') {
    submitLine()
    return
  }
  if (domEvent.key === 'Backspace') {
    if (inputBuffer.length > 0) {
      inputBuffer = inputBuffer.slice(0, -1)
      term?.write('\b \b')
    }
    return
  }
  if (domEvent.key === 'ArrowUp') {
    if (history.length === 0) return
    historyIndex = historyIndex < 0 ? history.length - 1 : Math.max(0, historyIndex - 1)
    replaceInput(history[historyIndex])
    return
  }
  if (domEvent.key === 'ArrowDown') {
    if (historyIndex < 0) return
    historyIndex += 1
    if (historyIndex >= history.length) {
      historyIndex = -1
      replaceInput('')
    } else {
      replaceInput(history[historyIndex])
    }
    return
  }
  if (domEvent.key === 'c' && domEvent.ctrlKey) {
    term?.write('^C\r\n')
    resetLine()
    term?.write(currentPrompt)
    return
  }
  if (domEvent.key === 'u' && domEvent.ctrlKey) {
    replaceInput('')
    return
  }
  if (key.length === 1 && !domEvent.ctrlKey && !domEvent.altKey && !domEvent.metaKey) {
    inputBuffer += key
    term?.write(key)
  }
}

function onWindowResize() {
  fitAddon?.fit()
}

onMounted(() => {
  term = new Terminal({
    cursorBlink: true,
    fontFamily: "'JetBrains Mono', 'SF Mono', Consolas, monospace",
    fontSize: 13,
    theme: {
      background: '#0a1211',
      foreground: '#d7e6e2',
      cursor: '#2dd4a8',
      cursorAccent: '#0a1211',
      selectionBackground: '#1f312d'
    },
    scrollback: 2000
  })
  fitAddon = new FitAddon()
  term.loadAddon(fitAddon)
  term.open(terminalRef.value!)
  fitAddon.fit()

  term.onKey(({ key, domEvent }) => handleKey(key, domEvent))

  connect()

  const observer = new ResizeObserver(() => fitAddon?.fit())
  observer.observe(terminalRef.value!)
  window.addEventListener('resize', onWindowResize)
})

watch(() => [props.sessionId, props.envCode], () => {
  term?.reset()
  resetLine()
  currentPrompt = ''
  history = []
  connect()
})

onBeforeUnmount(() => {
  closeWs()
  window.removeEventListener('resize', onWindowResize)
  term?.dispose()
  term = null
})
</script>

<style scoped>
.terminal-panel {
  position: absolute;
  inset: 0;
  background: #0a1211;
}

.terminal-panel :deep(.xterm) {
  height: 100%;
}
</style>
