<template>
  <router-link to="/" class="xl:hidden">
    <img class="dark:hidden" src="/images/logo/logo.svg?v=abat" alt="Abat steklo" />
    <img class="hidden dark:block" src="/images/logo/logo-dark.svg?v=abat" alt="Abat steklo" />
  </router-link>
</template>

<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>
