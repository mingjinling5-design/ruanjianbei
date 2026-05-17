<template>
  <div ref="containerRef" class="gooey-nav-container" :class="{ vertical }">
    <nav aria-label="主导航">
      <ul ref="navRef">
        <li
          v-for="(item, index) in items"
          :key="item.id"
          :class="{ active: activeId === item.id }"
          @click="handleClick($event, item, index)"
        >
          <button type="button" @keydown="handleKeyDown($event, item, index)">
            <el-icon v-if="item.icon">
              <component :is="item.icon" />
            </el-icon>
            {{ item.label }}
          </button>
        </li>
      </ul>
    </nav>
    <span ref="filterRef" class="effect filter" />
    <span ref="textRef" class="effect text" />
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

export type GooeyNavItem = {
  id: string
  label: string
  icon?: object
}

const props = withDefaults(defineProps<{
  items: GooeyNavItem[]
  activeId: string
  vertical?: boolean
  animationTime?: number
  particleCount?: number
  particleDistances?: [number, number]
  particleR?: number
  timeVariance?: number
  colors?: number[]
}>(), {
  vertical: true,
  animationTime: 520,
  particleCount: 10,
  particleDistances: () => [42, 8],
  particleR: 120,
  timeVariance: 240,
  colors: () => [1, 2, 3, 1, 2, 4]
})

const emit = defineEmits<{
  select: [item: GooeyNavItem]
}>()

const containerRef = ref<HTMLElement>()
const navRef = ref<HTMLUListElement>()
const filterRef = ref<HTMLElement>()
const textRef = ref<HTMLElement>()
let resizeObserver: ResizeObserver | undefined

function noise(value = 1) {
  return value / 2 - Math.random() * value
}

function getXY(distance: number, pointIndex: number, totalPoints: number) {
  const angle = ((360 + noise(8)) / totalPoints) * pointIndex * (Math.PI / 180)
  return [distance * Math.cos(angle), distance * Math.sin(angle)]
}

function createParticle(index: number, time: number, distances: [number, number], radius: number) {
  const rotate = noise(radius / 10)
  return {
    start: getXY(distances[0], props.particleCount - index, props.particleCount),
    end: getXY(distances[1] + noise(7), props.particleCount - index, props.particleCount),
    time,
    scale: 1 + noise(0.2),
    color: props.colors[Math.floor(Math.random() * props.colors.length)],
    rotate: rotate > 0 ? (rotate + radius / 20) * 10 : (rotate - radius / 20) * 10
  }
}

function makeParticles(element: HTMLElement) {
  const bubbleTime = props.animationTime * 2 + props.timeVariance
  element.style.setProperty('--time', `${bubbleTime}ms`)
  for (let i = 0; i < props.particleCount; i++) {
    const time = props.animationTime * 2 + noise(props.timeVariance * 2)
    const particleConfig = createParticle(i, time, props.particleDistances, props.particleR)
    element.classList.remove('active')
    window.setTimeout(() => {
      const particle = document.createElement('span')
      const point = document.createElement('span')
      particle.classList.add('particle')
      particle.style.setProperty('--start-x', `${particleConfig.start[0]}px`)
      particle.style.setProperty('--start-y', `${particleConfig.start[1]}px`)
      particle.style.setProperty('--end-x', `${particleConfig.end[0]}px`)
      particle.style.setProperty('--end-y', `${particleConfig.end[1]}px`)
      particle.style.setProperty('--time', `${particleConfig.time}ms`)
      particle.style.setProperty('--scale', `${particleConfig.scale}`)
      particle.style.setProperty('--color', `var(--gooey-color-${particleConfig.color}, var(--soe-accent))`)
      particle.style.setProperty('--rotate', `${particleConfig.rotate}deg`)
      point.classList.add('point')
      particle.appendChild(point)
      element.appendChild(particle)
      requestAnimationFrame(() => element.classList.add('active'))
      window.setTimeout(() => particle.remove(), time)
    }, 30)
  }
}

function updateEffectPosition(element?: HTMLElement | null) {
  if (!containerRef.value || !filterRef.value || !textRef.value || !element) return
  const containerRect = containerRef.value.getBoundingClientRect()
  const position = element.getBoundingClientRect()
  const styles = {
    left: `${position.x - containerRect.x}px`,
    top: `${position.y - containerRect.y}px`,
    width: `${position.width}px`,
    height: `${position.height}px`
  }
  Object.assign(filterRef.value.style, styles)
  Object.assign(textRef.value.style, styles)
  textRef.value.innerText = element.innerText
  textRef.value.classList.add('active')
}

function clearParticles() {
  filterRef.value?.querySelectorAll('.particle').forEach((particle) => particle.remove())
}

function selectElement(element: HTMLElement) {
  updateEffectPosition(element)
  clearParticles()
  if (textRef.value) {
    textRef.value.classList.remove('active')
    void textRef.value.offsetWidth
    textRef.value.classList.add('active')
  }
  if (filterRef.value) makeParticles(filterRef.value)
}

function handleClick(event: MouseEvent, item: GooeyNavItem, _index: number) {
  selectElement(event.currentTarget as HTMLElement)
  emit('select', item)
}

function handleKeyDown(event: KeyboardEvent, item: GooeyNavItem, index: number) {
  if (event.key !== 'Enter' && event.key !== ' ') return
  event.preventDefault()
  const element = navRef.value?.querySelectorAll('li')[index]
  if (element) {
    selectElement(element as HTMLElement)
    emit('select', item)
  }
}

function syncActivePosition() {
  nextTick(() => {
    const index = props.items.findIndex((item) => item.id === props.activeId)
    const element = navRef.value?.querySelectorAll('li')[index]
    updateEffectPosition(element as HTMLElement | undefined)
  })
}

onMounted(() => {
  syncActivePosition()
  if (containerRef.value) {
    resizeObserver = new ResizeObserver(syncActivePosition)
    resizeObserver.observe(containerRef.value)
  }
})

onBeforeUnmount(() => {
  resizeObserver?.disconnect()
})

watch(() => props.activeId, syncActivePosition)
watch(() => props.items, syncActivePosition, { deep: true })
</script>

<style scoped>
.gooey-nav-container {
  --gooey-color-1: var(--soe-accent);
  --gooey-color-2: var(--soe-primary);
  --gooey-color-3: var(--soe-success);
  --gooey-color-4: var(--soe-warning);
  position: relative;
}

.gooey-nav-container nav {
  display: flex;
  position: relative;
  transform: translate3d(0, 0, 0.01px);
}

.gooey-nav-container nav ul {
  position: relative;
  z-index: 3;
  display: flex;
  gap: 8px;
  width: 100%;
  padding: 0;
  margin: 0;
  list-style: none;
}

.gooey-nav-container.vertical nav ul {
  flex-direction: column;
}

.gooey-nav-container nav ul li {
  position: relative;
  border-radius: 999px;
  color: var(--soe-ink-muted);
  cursor: pointer;
  transition: color 0.22s ease, box-shadow 0.22s ease;
}

.gooey-nav-container nav ul li button {
  width: 100%;
  min-height: 42px;
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 12px;
  border: 0;
  border-radius: inherit;
  background: transparent;
  color: inherit;
  cursor: pointer;
  font: inherit;
  font-weight: 800;
  text-align: left;
}

.gooey-nav-container nav ul li:focus-within {
  box-shadow: 0 0 0 2px rgba(69, 220, 180, 0.28);
}

.gooey-nav-container nav ul li::after {
  content: "";
  position: absolute;
  inset: 0;
  border-radius: inherit;
  background: var(--soe-accent-soft);
  opacity: 0;
  transform: scale(0.94);
  transition: opacity 0.22s ease, transform 0.22s ease;
  z-index: -1;
}

.gooey-nav-container nav ul li.active {
  color: var(--soe-ink);
}

.gooey-nav-container nav ul li.active::after {
  opacity: 1;
  transform: scale(1);
}

.gooey-nav-container .effect {
  position: absolute;
  left: 0;
  top: 0;
  width: 0;
  height: 0;
  display: grid;
  place-items: center;
  pointer-events: none;
  z-index: 1;
}

.gooey-nav-container .effect.text {
  color: transparent;
}

.gooey-nav-container .effect.filter {
  filter: blur(7px) contrast(80) blur(0);
  mix-blend-mode: plus-lighter;
}

.gooey-nav-container .effect.filter::after {
  content: "";
  position: absolute;
  inset: 0;
  z-index: -1;
  border-radius: 999px;
  background: var(--soe-accent-soft);
  opacity: 0;
  transform: scale(0.92);
}

.gooey-nav-container .effect.active::after {
  animation: gooey-pill 0.28s ease both;
}

:deep(.particle),
:deep(.point) {
  display: block;
  width: 18px;
  height: 18px;
  border-radius: 999px;
  opacity: 0;
  transform-origin: center;
}

:deep(.particle) {
  position: absolute;
  top: calc(50% - 8px);
  left: calc(50% - 8px);
  animation: gooey-particle calc(var(--time)) ease 1 -350ms;
}

:deep(.point) {
  background: var(--color);
  opacity: 1;
  animation: gooey-point calc(var(--time)) ease 1 -350ms;
}

@keyframes gooey-pill {
  to {
    opacity: 1;
    transform: scale(1);
  }
}

@keyframes gooey-particle {
  0% {
    opacity: 1;
    transform: rotate(0deg) translate(calc(var(--start-x)), calc(var(--start-y)));
    animation-timing-function: cubic-bezier(0.55, 0, 1, 0.45);
  }

  70% {
    opacity: 1;
    transform: rotate(calc(var(--rotate) * 0.5)) translate(calc(var(--end-x) * 1.2), calc(var(--end-y) * 1.2));
  }

  100% {
    opacity: 1;
    transform: rotate(calc(var(--rotate) * 1.2)) translate(calc(var(--end-x) * 0.5), calc(var(--end-y) * 0.5));
  }
}

@keyframes gooey-point {
  0% {
    opacity: 0;
    transform: scale(0);
  }

  38%,
  85% {
    opacity: 1;
    transform: scale(var(--scale));
  }

  100% {
    opacity: 0;
    transform: scale(0);
  }
}
</style>
