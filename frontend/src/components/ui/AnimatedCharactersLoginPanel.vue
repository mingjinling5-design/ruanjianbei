<template>
  <div class="operator-stage" :class="{ 'is-typing': isTyping, 'is-password-active': isPasswordActive }">
    <div class="stage-grid" aria-hidden="true" />
    <div class="console-rail" aria-hidden="true">
      <span />
      <span />
      <span />
    </div>

    <div class="figure figure-a" :style="figureStyle('a')">
      <div class="eye-row" :style="faceStyle('a')">
        <span class="eye"><span :style="pupilStyle('a')" /></span>
        <span class="eye"><span :style="pupilStyle('a')" /></span>
      </div>
    </div>

    <div class="figure figure-b" :style="figureStyle('b')">
      <div class="eye-row compact" :style="faceStyle('b')">
        <span class="eye small" :class="{ blinking: blinkB }"><span :style="pupilStyle('b')" /></span>
        <span class="eye small" :class="{ blinking: blinkB }"><span :style="pupilStyle('b')" /></span>
      </div>
    </div>

    <div class="figure figure-c" :style="figureStyle('c')">
      <div class="dot-row" :style="faceStyle('c')">
        <span :style="pupilStyle('c')" />
        <span :style="pupilStyle('c')" />
      </div>
      <i class="mouth" />
    </div>

    <div class="figure figure-d" :style="figureStyle('d')">
      <div class="dot-row" :style="faceStyle('d')">
        <span :style="pupilStyle('d')" />
        <span :style="pupilStyle('d')" />
      </div>
    </div>

    <div class="status-strip" aria-hidden="true">
      <span>SHIFT</span>
      <strong>02</strong>
      <span>ONLINE</span>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'

const props = defineProps<{
  isTyping?: boolean
  isPasswordActive?: boolean
}>()

const mouse = ref({ x: 0.5, y: 0.45 })
const blinkB = ref(false)
let blinkTimer: number | undefined

const pull = computed(() => ({
  x: (mouse.value.x - 0.5) * 18,
  y: (mouse.value.y - 0.5) * 12
}))

function handleMouseMove(event: MouseEvent) {
  mouse.value = {
    x: event.clientX / window.innerWidth,
    y: event.clientY / window.innerHeight
  }
}

function scheduleBlink() {
  blinkTimer = window.setTimeout(() => {
    blinkB.value = true
    window.setTimeout(() => {
      blinkB.value = false
      scheduleBlink()
    }, 160)
  }, 2600 + Math.random() * 3200)
}

function figureStyle(key: 'a' | 'b' | 'c' | 'd') {
  const intensity = { a: 0.55, b: 0.85, c: -0.45, d: -0.65 }[key]
  const typeLean = props.isTyping ? (key === 'a' ? -8 : key === 'b' ? 6 : 2) : 0
  const passwordLift = props.isPasswordActive && key === 'a' ? -18 : 0
  const skew = pull.value.x * intensity + typeLean

  return {
    transform: `translateY(${passwordLift}px) skewX(${skew}deg)`,
    transformOrigin: 'bottom center'
  }
}

function faceStyle(key: 'a' | 'b' | 'c' | 'd') {
  const offsets = {
    a: { x: 0.55, y: 0.45 },
    b: { x: 0.72, y: 0.72 },
    c: { x: 0.62, y: 0.62 },
    d: { x: 0.38, y: 0.44 }
  }[key]

  const force = props.isPasswordActive
    ? { x: key === 'a' || key === 'b' ? -8 : -5, y: -4 }
    : props.isTyping
      ? { x: (offsets.x - 0.5) * 18, y: (offsets.y - 0.5) * 12 }
      : { x: pull.value.x, y: pull.value.y }

  return {
    transform: `translate(${force.x}px, ${force.y}px)`
  }
}

function pupilStyle(key: 'a' | 'b' | 'c' | 'd') {
  const distance = key === 'b' ? 3 : 4
  const x = props.isPasswordActive ? -distance : Math.max(-distance, Math.min(distance, pull.value.x / 2))
  const y = props.isPasswordActive ? -2 : Math.max(-distance, Math.min(distance, pull.value.y / 2))

  return {
    transform: `translate(${x}px, ${y}px)`
  }
}

onMounted(() => {
  window.addEventListener('mousemove', handleMouseMove)
  scheduleBlink()
})

onBeforeUnmount(() => {
  window.removeEventListener('mousemove', handleMouseMove)
  if (blinkTimer) window.clearTimeout(blinkTimer)
})
</script>

<style scoped>
.operator-stage {
  position: relative;
  width: min(100%, 620px);
  height: clamp(220px, 28vw, 320px);
  margin: 4px 0 8px;
  overflow: hidden;
  border: 1px solid rgba(158, 166, 159, 0.45);
  border-radius: 28px;
  background:
    radial-gradient(circle at 78% 20%, rgba(255, 155, 107, 0.28), transparent 30%),
    radial-gradient(circle at 15% 12%, rgba(232, 215, 84, 0.22), transparent 24%),
    linear-gradient(135deg, rgba(255, 255, 255, 0.16), rgba(255, 255, 255, 0.06));
  box-shadow:
    0 26px 70px rgba(31, 21, 84, 0.2),
    0 1px 0 rgba(255, 255, 255, 0.34) inset;
  isolation: isolate;
}

.stage-grid {
  position: absolute;
  inset: 0;
  background:
    linear-gradient(rgba(255, 255, 255, 0.09) 1px, transparent 1px),
    linear-gradient(90deg, rgba(255, 255, 255, 0.08) 1px, transparent 1px);
  background-size: 26px 26px;
  mask-image: linear-gradient(180deg, black, transparent 72%);
}

.console-rail {
  position: absolute;
  right: 26px;
  bottom: 28px;
  width: 152px;
  padding: 12px;
  display: grid;
  gap: 9px;
  border: 1px solid rgba(255, 255, 255, 0.22);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(12px);
}

.console-rail span {
  height: 8px;
  border-radius: 999px;
  background: linear-gradient(90deg, rgba(255, 255, 255, 0.74), rgba(255, 255, 255, 0.18));
}

.console-rail span:nth-child(2) {
  width: 74%;
}

.console-rail span:nth-child(3) {
  width: 48%;
}

.figure {
  position: absolute;
  bottom: 0;
  transition: transform 0.65s cubic-bezier(0.22, 1, 0.36, 1), height 0.65s ease;
  box-shadow: -14px 16px 42px rgba(28, 20, 78, 0.28);
}

.figure-a {
  left: 9%;
  z-index: 1;
  width: 27%;
  height: 88%;
  border-radius: 18px 18px 0 0;
  background: linear-gradient(180deg, #7d54ff, #5f35de);
}

.figure-b {
  left: 41%;
  z-index: 3;
  width: 18%;
  height: 68%;
  border-radius: 16px 16px 0 0;
  background: linear-gradient(180deg, #343239, #222127);
}

.figure-c {
  left: 56%;
  z-index: 4;
  width: 22%;
  height: 52%;
  border-radius: 80px 80px 0 0;
  background: linear-gradient(180deg, #f1db63, #d7bd3f);
}

.figure-d {
  left: 2%;
  z-index: 5;
  width: 33%;
  height: 43%;
  border-radius: 110px 110px 0 0;
  background: linear-gradient(180deg, #ffab80, #f17d5d);
}

.is-typing .figure-a {
  height: 94%;
}

.is-password-active .figure-a,
.is-password-active .figure-b {
  box-shadow: -20px 20px 52px rgba(31, 21, 84, 0.32);
}

.eye-row,
.dot-row {
  position: absolute;
  display: flex;
  align-items: center;
  transition: transform 0.18s ease-out;
}

.figure-a .eye-row {
  top: 13%;
  left: 26%;
  gap: 24px;
}

.figure-b .eye-row {
  top: 12%;
  left: 21%;
  gap: 15px;
}

.figure-c .dot-row {
  top: 24%;
  left: 30%;
  gap: 18px;
}

.figure-d .dot-row {
  top: 44%;
  left: 38%;
  gap: 22px;
}

.eye {
  width: 20px;
  height: 20px;
  display: grid;
  place-items: center;
  overflow: hidden;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.92);
  transition: height 0.12s ease;
}

.eye.small {
  width: 18px;
  height: 18px;
}

.eye.blinking {
  height: 2px;
}

.eye span,
.dot-row span {
  width: 8px;
  height: 8px;
  border-radius: 999px;
  background: #29272f;
  transition: transform 0.1s ease-out;
}

.dot-row span {
  width: 11px;
  height: 11px;
}

.mouth {
  position: absolute;
  top: 48%;
  left: 26%;
  width: 48%;
  height: 4px;
  border-radius: 999px;
  background: rgba(41, 39, 47, 0.86);
}

.status-strip {
  position: absolute;
  left: 24px;
  right: 24px;
  bottom: 18px;
  z-index: 8;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 14px;
  border: 1px solid rgba(255, 255, 255, 0.2);
  border-radius: 999px;
  background: rgba(45, 35, 96, 0.62);
  color: rgba(243, 244, 242, 0.72);
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.12em;
  backdrop-filter: blur(16px);
}

.status-strip strong {
  color: #f3f4f2;
  font-size: 14px;
}

@media (max-width: 980px) {
  .operator-stage {
    height: 240px;
    margin: 12px 0;
  }
}

@media (max-width: 640px) {
  .operator-stage {
    display: none;
  }
}
</style>
