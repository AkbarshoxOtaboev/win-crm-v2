// import { ref } from 'vue'

// export function useSidebar() {
//   const isMobileOpen = ref(false)
//   const isDesktopOpen = ref(true)

//   const toggleSidebar = () => {
//     isDesktopOpen.value = !isDesktopOpen.value
//   }

//   const toggleMobileSidebar = () => {
//     isMobileOpen.value = !isMobileOpen.value
//   }

//   return {
//     isMobileOpen,
//     isDesktopOpen,
//     toggleSidebar,
//     toggleMobileSidebar,
//   }
// }

import { ref, computed, onMounted, onUnmounted, provide, inject } from 'vue'
import type { Ref } from 'vue' //

interface SidebarContextType {
  isExpanded: Ref<boolean>
  isMobileOpen: Ref<boolean>
  isHovered: Ref<boolean>
  isPinned: Ref<boolean>
  activeItem: Ref<string | null>
  openSubmenu: Ref<string | null>
  toggleSidebar: () => void
  toggleMobileSidebar: () => void
  togglePin: () => void
  revealSidebar: () => void
  scheduleSidebarClose: () => void
  setIsHovered: (isHovered: boolean) => void
  setActiveItem: (item: string | null) => void
  toggleSubmenu: (item: string) => void
}

const SidebarSymbol = Symbol()

export function useSidebarProvider() {
  const isExpanded = ref(false)
  const isMobileOpen = ref(false)
  const isMobile = ref(false)
  const isHovered = ref(false)
  const isPinned = ref(false)
  const activeItem = ref<string | null>(null)
  const openSubmenu = ref<string | null>(null)

  const handleResize = () => {
    const mobile = window.innerWidth < 768
    isMobile.value = mobile
    if (!mobile) {
      isMobileOpen.value = false
    }
  }

  onMounted(() => {
    handleResize()
    window.addEventListener('resize', handleResize)
  })

  onUnmounted(() => {
    window.removeEventListener('resize', handleResize)
  })

  const togglePin = () => {
    cancelSidebarClose()
    isPinned.value = !isPinned.value
    isExpanded.value = isPinned.value
    if (isPinned.value && window.innerWidth < 1280) isMobileOpen.value = true
  }

  const toggleSidebar = () => {
    togglePin()
  }

  const toggleMobileSidebar = () => {
    if (isPinned.value) {
      isPinned.value = false
      isExpanded.value = false
      isMobileOpen.value = false
      return
    }
    isMobileOpen.value = !isMobileOpen.value
  }

  let closeTimer: number | undefined

  const cancelSidebarClose = () => window.clearTimeout(closeTimer)

  const revealSidebar = () => {
    cancelSidebarClose()
    if (window.innerWidth >= 1280) {
      isHovered.value = true
    } else {
      isMobileOpen.value = true
    }
  }

  const scheduleSidebarClose = () => {
    cancelSidebarClose()
    if (isPinned.value) return
    closeTimer = window.setTimeout(() => {
      isHovered.value = false
      if (window.innerWidth < 1280) isMobileOpen.value = false
    }, 200)
  }

  const setIsHovered = (value: boolean) => {
    isHovered.value = value
  }

  const setActiveItem = (item: string | null) => {
    activeItem.value = item
  }

  const toggleSubmenu = (item: string) => {
    openSubmenu.value = openSubmenu.value === item ? null : item
  }

  const context: SidebarContextType = {
    isExpanded: computed(() => (isMobile.value ? false : isExpanded.value)),
    isMobileOpen,
    isHovered,
    isPinned,
    activeItem,
    openSubmenu,
    toggleSidebar,
    toggleMobileSidebar,
    togglePin,
    revealSidebar,
    scheduleSidebarClose,
    setIsHovered,
    setActiveItem,
    toggleSubmenu,
  }

  provide(SidebarSymbol, context)

  return context
}

export function useSidebar(): SidebarContextType {
  const context = inject<SidebarContextType>(SidebarSymbol)
  if (!context) {
    throw new Error(
      'useSidebar must be used within a component that has SidebarProvider as an ancestor',
    )
  }
  return context
}
