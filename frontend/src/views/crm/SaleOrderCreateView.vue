<template>
  <AdminLayout>
    <PageBreadcrumb :pageTitle="isEdit ? t('saleOrderCreate.editPageTitle') : t('saleOrderCreate.pageTitle')">
      <router-link :to="backTo" class="ghost">{{ t('common.back') }}</router-link>
    </PageBreadcrumb>

    <div class="card">

      <div v-if="error" class="err mx-5 mt-5 mb-4">{{ error }}</div>
      <div v-if="orderFinal" class="warn mx-5 mt-5 mb-4">{{ t('saleOrderCreate.finalOrderHint') }}</div>

      <div class="header-block px-5">
        <div class="type-row type-row-main">
          <div
            class="type-toggle"
            role="radiogroup"
            :aria-label="t('saleOrderCreate.saleTypeTitle')"
            :title="isEdit ? t('saleOrderCreate.saleTypeLocked') : undefined"
          >
            <button
              type="button"
              role="radio"
              class="type-btn"
              :class="{ active: form.saleType === 'RETAIL' }"
              :aria-checked="form.saleType === 'RETAIL'"
              :disabled="isEdit"
              @click="form.saleType = 'RETAIL'"
            >
              <ShoppingBag class="h-4 w-4 flex-shrink-0" />
              {{ t('saleOrderCreate.retail') }}
            </button>
            <button
              type="button"
              role="radio"
              class="type-btn wholesale"
              :class="{ active: form.saleType === 'WHOLESALE' }"
              :aria-checked="form.saleType === 'WHOLESALE'"
              :disabled="isEdit"
              @click="form.saleType = 'WHOLESALE'"
            >
              <Boxes class="h-4 w-4 flex-shrink-0" />
              {{ t('saleOrderCreate.wholesale') }}
            </button>
          </div>
          <div class="client-inline">
            <SearchableSelect
              v-model="form.clientId"
              :options="clientOptions"
              :placeholder="t('saleOrderCreate.selectClient')"
              :search-placeholder="t('saleOrderCreate.clientSearch')"
            >
              <template #action>
                <span
                  class="product-add"
                  role="button"
                  tabindex="0"
                  :title="t('saleOrderCreate.newClient')"
                  :aria-label="t('saleOrderCreate.newClient')"
                  @click="openClientModal"
                  @keydown.enter.prevent="openClientModal"
                  @keydown.space.prevent="openClientModal"
                >
                  <Plus class="product-add-icon" />
                </span>
              </template>
            </SearchableSelect>
          </div>
          <div
            class="type-toggle cur-toggle cur-icons"
            role="radiogroup"
            :aria-label="t('saleOrderCreate.currency')"
            :title="draftItems.length > 0 ? t('saleOrderCreate.currencyLocked') : undefined"
          >
            <button
              v-for="c in CURRENCIES"
              :key="c"
              type="button"
              role="radio"
              class="type-btn cur-icon-btn"
              :class="{ active: form.currency === c }"
              :aria-checked="form.currency === c"
              :aria-label="t(`exchangeRates.currencies.${c}`)"
              :title="t(`exchangeRates.currencies.${c}`)"
              :disabled="draftItems.length > 0"
              @click="form.currency = c"
            >
              <Banknote v-if="c === 'UZS'" class="h-4 w-4" />
              <DollarSign v-else class="h-4 w-4" />
            </button>
          </div>
          <label class="warehouse-compact">
            <select
              v-model.number="form.warehouseId"
              required
              class="field"
              :style="{ width: warehouseSelectWidth }"
              :aria-label="t('common.warehouse')"
              :disabled="!form.saleType || draftItems.length > 0"
              :title="draftItems.length > 0 ? t('saleOrderCreate.warehouseLocked') : undefined"
            >
              <option :value="0" disabled>{{ t('saleOrderCreate.selectWarehouse') }}</option>
              <option v-for="w in activeWarehouses" :key="w.id" :value="w.id">{{ w.name }}</option>
            </select>
          </label>
          <label class="date-compact" :title="t('saleOrderCreate.todayDate')">
            <DateField
              v-model="form.orderDate"
              required
              class="field"
              :aria-label="t('saleOrderCreate.todayDate')"
            />
          </label>
          <label class="date-compact due-inline" :title="t('saleOrderCreate.dueDate')">
            <DateField
              v-model="form.plannedReadyDate"
              required
              class="field"
              :min="form.orderDate || undefined"
              :aria-label="t('saleOrderCreate.dueDate')"
            />
          </label>
          <label class="seller-inline seller-compact">
            <select
              v-model.number="form.userId"
              required
              class="field"
              :aria-label="t('saleOrderCreate.seller')"
              :disabled="!auth.isElevated && sellerOptions.length === 1"
            >
              <option :value="0" disabled>{{ t('saleOrderCreate.selectSeller') }}</option>
              <option v-for="u in sellerOptions" :key="u.id" :value="u.id">{{ u.fullName || u.username }}</option>
            </select>
          </label>
        </div>

        <div v-if="form.clientId > 0" class="client-debt-line">
          <p v-if="balanceError" class="client-debt">{{ balanceError }}</p>
          <p v-else class="client-debt">
            {{ t('saleOrderCreate.debt') }}: {{ clientDebtLine }}
          </p>
        </div>

        <div v-if="!form.saleType && !isEdit" class="type-empty">
          <span class="type-empty-icon"><UserRound class="h-5 w-5" /></span>
          {{ t('saleOrderCreate.chooseSaleTypeFirst') }}
        </div>
      </div>

      <template v-if="form.saleType">
      <p v-if="orderFinal" class="items-locked">{{ t('saleOrderCreate.itemsLocked') }}</p>
      <div v-else class="item-form-block border-b border-gray-100">
        <div class="form-row" @keydown.enter="onItemFormEnter">
          <div
            class="kind-toggle"
            role="group"
            :aria-label="t('saleOrderCreate.itemType')"
          >
              <button
                type="button"
                class="kind-btn"
                :class="{ active: itemKind === 'PRODUCT' }"
                :aria-pressed="itemKind === 'PRODUCT'"
                @click="itemKind = 'PRODUCT'"
              >
                <Package class="h-4 w-4" />
                {{ t('saleOrderCreate.kindProduct') }}
              </button>
              <button
                type="button"
                class="kind-btn"
                :class="{ active: itemKind === 'CUT' }"
                :aria-pressed="itemKind === 'CUT'"
                @click="itemKind = 'CUT'"
              >
                <Scissors class="h-4 w-4" />
                {{ t('saleOrderCreate.kindCut') }}
              </button>
          </div>
          <template v-if="itemKind === 'CUT'">
            <label class="lbl cut-category">
              {{ t('goods.category') }}
              <SearchableSelect
                key="cut-category"
                v-model="itemCategoryId"
                floating
                :options="productCategoryOptions"
                :placeholder="t('saleOrderCreate.selectCategory')"
                :search-placeholder="t('saleOrderCreate.categorySearch')"
              />
            </label>
            <template v-if="itemCategoryId">
              <label class="lbl field-sm">
                {{ t('saleOrderCreate.width') }}
                <input v-model.number="itemForm.width" type="number" min="1" step="1" class="field" :disabled="measuresLocked" />
              </label>
              <label class="lbl field-sm">
                {{ t('saleOrderCreate.height') }}
                <input v-model.number="itemForm.height" type="number" min="1" step="1" class="field" :disabled="measuresLocked" />
              </label>
              <label class="lbl field-xs">
                {{ t('common.count') }}
                <input v-model.number="itemForm.count" type="number" min="1" step="1" class="field" />
              </label>
              <label class="lbl field-md">
                {{ (isGlassPackage(glassLayers) ? t('saleOrderCreate.pricePerKvm') : t('saleOrderCreate.sellingPrice')) }} ({{ curLabel }})
                <input
                  class="field"
                  inputmode="decimal"
                  :value="priceSellingText"
                  @input="onPriceSellingInput"
                />
              </label>
              <label class="lbl field-md">
                {{ t('saleOrderCreate.totalSum') }} ({{ curLabel }})
                <input :value="amt(computedSum)" class="field" readonly />
              </label>
              <label v-if="isGlassPackage(glassLayers)" class="lbl field-xs">
                {{ t('saleOrderCreate.spacer') }}
                <input v-model.number="spacerWidthMm" type="number" min="1" max="80" step="1" class="field" />
              </label>
              <label v-if="isGlassPackage(glassLayers)" class="lbl field-xs">
                {{ t('saleOrderCreate.sealantDepth') }}
                <input v-model.number="sealantDepthMm" type="number" min="1" max="30" step="1" class="field" />
              </label>
              <label v-if="isGlassPackage(glassLayers)" class="lbl field-sm">
                {{ t('saleOrderCreate.meters') }}
                <input :value="formatFixed(computedMeters, 2)" class="field" readonly />
              </label>
              <label class="lbl field-sm">
                {{ t('saleOrderCreate.kvm') }}
                <input :value="isGlassPackage(glassLayers) ? formatFixed(computedKvm, 3) : formatNum(computedKvm)" class="field" readonly />
              </label>
            </template>
            <div class="form-add">
              <button
                type="button"
                class="btn-outline-success"
                :disabled="saving || !canAddItem"
                :title="t('saleOrderCreate.addItem')"
                :aria-label="t('saleOrderCreate.addItem')"
                @click="onAddItem"
              >
                <span class="add-cart-icon" aria-hidden="true">
                  <ShoppingCart class="add-cart" />
                  <span class="add-cart-badge"><Plus class="add-cart-plus" /></span>
                </span>
              </button>
            </div>
          </template>
          <template v-else-if="itemKind === 'PACKAGE'">
            <label class="lbl cut-category">
              {{ t('steklopaket.formula') }}
              <select v-model.number="packageFormulaId" class="field">
                <option :value="0">{{ t('common.select') }}</option>
                <option v-for="f in sellableFormulas" :key="f.id" :value="f.id">{{ f.name }}</option>
              </select>
            </label>
            <div class="lbl" style="flex: 1 1 18rem">
              {{ t('steklopaket.sizes') }}
              <div v-for="(size, index) in packageSizes" :key="index" class="package-size">
                <div class="package-category">
                  <SearchableSelect
                    v-model="size.categoryId"
                    floating
                    :options="productCategoryOptions"
                    :placeholder="t('saleOrderCreate.selectCategory')"
                    :search-placeholder="t('saleOrderCreate.categorySearch')"
                  />
                </div>
                <input v-model.number="size.width" type="number" min="1" class="field" placeholder="Eni" />
                <input v-model.number="size.height" type="number" min="1" class="field" placeholder="Bo‘yi" />
                <input v-model.number="size.count" type="number" min="1" class="field" placeholder="Soni" />
                <button type="button" class="ghost" @click="packageSizes.splice(index, 1)">×</button>
              </div>
              <div class="package-size-actions">
                <button type="button" class="ghost" @click="packageSizes.push(blankPackageSize(packageSizes[packageSizes.length - 1]?.categoryId))">{{ t('steklopaket.addSize') }}</button>
                <button type="button" class="btn" :disabled="saving || !headerReady || packageFormulaId <= 0" @click="addPackageItems">{{ t('saleOrderCreate.addItem') }}</button>
              </div>
              <textarea v-model="packagePaste" class="field package-paste" :placeholder="t('steklopaket.pasteHint')" @paste="onPackagePaste" />
            </div>
          </template>
          <template v-else-if="itemKind === 'PRODUCT'">
            <label class="lbl product-pick">
              {{ t('common.product') }}
              <SearchableSelect
                key="plain-product"
                v-model="itemForm.goodsId"
                floating
                :options="plainProductOptions"
                :placeholder="t('saleOrderCreate.selectProduct')"
                :search-placeholder="t('saleOrderCreate.productSearch')"
              />
            </label>
            <template v-if="isWindow(selectedGoods)">
              <label class="lbl field-sm">
                {{ t('saleOrderCreate.width') }}
                <input :value="itemForm.width || ''" class="field" readonly />
              </label>
              <label class="lbl field-sm">
                {{ t('saleOrderCreate.height') }}
                <input :value="itemForm.height || ''" class="field" readonly />
              </label>
            </template>
            <label class="lbl field-xs">
              {{ t('common.count') }}
              <input v-model.number="itemForm.count" type="number" min="1" step="1" class="field" />
            </label>
            <label class="lbl field-md">
              {{ t('saleOrderCreate.selling') }} ({{ curLabel }})
              <input
                class="field"
                inputmode="decimal"
                :value="priceSellingText"
                @input="onPriceSellingInput"
              />
            </label>
            <label class="lbl field-md">
              {{ t('saleOrderCreate.totalSum') }} ({{ curLabel }})
              <input :value="amt(computedSum)" class="field" readonly />
            </label>
            <div class="form-add">
              <button
                type="button"
                class="btn-outline-success"
                :disabled="saving || !canAddItem"
                :title="t('saleOrderCreate.addItem')"
                :aria-label="t('saleOrderCreate.addItem')"
                @click="onAddItem"
              >
                <span class="add-cart-icon" aria-hidden="true">
                  <ShoppingCart class="add-cart" />
                  <span class="add-cart-badge"><Plus class="add-cart-plus" /></span>
                </span>
              </button>
            </div>
          </template>
          <template v-else>
            <label class="lbl product-pick">
              {{ t('saleOrderCreate.service') }}
              <SearchableSelect
                key="service"
                v-model="itemForm.goodsId"
                :options="goodsOptions"
                :placeholder="t('saleOrderCreate.selectService')"
                :search-placeholder="t('saleOrderCreate.serviceSearch')"
              />
            </label>
            <label class="lbl field-md">
              {{ t('saleOrderCreate.totalSum') }} ({{ curLabel }})
              <input :value="amt(computedSum)" class="field" readonly />
            </label>
            <div class="form-add">
              <button
                type="button"
                class="btn-outline-success"
                :disabled="saving || !canAddItem"
                :title="t('saleOrderCreate.addItem')"
                :aria-label="t('saleOrderCreate.addItem')"
                @click="onAddItem"
              >
                <span class="add-cart-icon" aria-hidden="true">
                  <ShoppingCart class="add-cart" />
                  <span class="add-cart-badge"><Plus class="add-cart-plus" /></span>
                </span>
              </button>
            </div>
          </template>
        </div>
        <p v-if="itemKind === 'CUT'" class="cut-block-hint">{{ t('saleOrderCreate.cutBlockHint') }}</p>
        <p v-if="itemKind === 'CUT' && packageFormula" class="cut-block-hint">
          {{ t('saleOrderCreate.packageSpec', {
            formula: packageFormula,
            thickness: formatNum(packageThickness),
            frame: formatFixed(packageFrameMeters, 2),
          }) }}
        </p>
        <p v-if="itemKind === 'CUT' && glassLayers === 2 && !isForeign && computedMeters > 0" class="cut-block-hint">
          {{ t('saleOrderCreate.workerPay', {
            meters: formatFixed(computedMeters, 2),
            rate: formatNum(GLASS_WORKER_METER_RATE),
            sum: amt(computedMeters * GLASS_WORKER_METER_RATE),
          }) }}
        </p>
        <p v-if="!headerReady" class="mt-2 text-xs text-amber-600">
          {{ t('saleOrderCreate.headerRequired') }}
        </p>
        <p
          v-else-if="itemKind !== 'CUT' && selectedGoods && !isServiceGoods"
          class="stock-chip"
          :class="{ empty: remainingStock(selectedGoods.id) <= 1e-9 }"
        >
          <WarehouseIcon class="h-4 w-4 shrink-0" />
          {{ t('saleOrderCreate.stockLeft', { qty: stockLeftText(selectedGoods) }) }}
        </p>
        <p v-if="selectedGoods && form.currency && goodsCurrency(selectedGoods) !== form.currency" class="stock-hint">
          {{ t('saleOrderCreate.priceConverted', {
            from: moneyIn(selectedGoods.priceSelling, goodsCurrency(selectedGoods), t('common.currency')),
            rate: formatRate(form.exchangeRate),
          }) }}
        </p>
        <p v-if="itemError" class="mt-2 text-xs text-red-600">{{ itemError }}</p>
      </div>

      <div class="overflow-x-auto">
        <div class="items-board">
          <div v-if="displayItems.length" class="items-head">
            <span />
            <span>{{ t('goods.category') }}</span>
            <span>{{ t('common.product') }}</span>
            <span>{{ t('saleOrderCreate.colSize') }}</span>
            <span>{{ t('common.count') }}</span>
            <span>{{ t('saleOrderCreate.colAreaMeter') }}</span>
            <span>{{ t('common.sum') }}</span>
            <span>{{ t('saleOrderCreate.weight') }}</span>
            <span />
          </div>
          <p v-if="displayItems.length === 0" class="empty">{{ t('saleOrderCreate.noItems') }}</p>
          <article
            v-for="(row, idx) in displayItems"
            :key="row.key"
            class="item-card"
            :class="{ 'row-picked': selectedItemKeys.includes(row.key) }"
          >
            <div class="item-main">
              <span class="c-idx">
                <input
                  type="checkbox"
                  class="row-check"
                  :checked="selectedItemKeys.includes(row.key)"
                  :disabled="orderFinal"
                  :aria-label="row.goodsName || rowTitle(row)"
                  @change="toggleItemSelect(row.key)"
                />
                {{ idx + 1 }}
              </span>
              <div class="c-kind">
                <span class="cell-label">{{ t('goods.category') }}</span>
                <span class="kind-badge" :class="rowKind(row).cls">{{ rowKind(row).label }}</span>
              </div>
              <div class="c-product">
                <button
                  v-if="row.formulaId"
                  type="button"
                  class="expand-btn"
                  :aria-expanded="expandedKeys.includes(row.key)"
                  :aria-label="rowTitle(row)"
                  @click="toggleExpand(row.key)"
                >
                  <ChevronRight class="h-4 w-4" :class="{ open: expandedKeys.includes(row.key) }" />
                </button>
                <div class="product-name" :class="{ short: stockIsShort(row) }">
                  <span v-if="row.formulaId" class="font-medium text-gray-800 dark:text-white/90">{{ rowTitle(row) }}</span>
                  <SearchableSelect
                    v-else-if="usesCategory(row)"
                    floating
                    :model-value="Number(row.cutCategoryId)"
                    :options="categoryOptionsFor(row)"
                    :disabled="saving || orderFinal"
                    :placeholder="categoryLabel(row.cutCategoryId)"
                    :search-placeholder="t('saleOrderCreate.categorySearch')"
                    @update:model-value="(v) => onRowCategory(row.key, v)"
                  />
                  <SearchableSelect
                    v-else
                    floating
                    :model-value="row.goodsId"
                    :options="rowGoodsOptions(row)"
                    :disabled="saving || orderFinal"
                    :placeholder="row.goodsName"
                    :search-placeholder="t('saleOrderCreate.productSearch')"
                    @update:model-value="(v) => changeRowGoods(row.key, v)"
                  />
                  <span v-if="isEdit && !row.itemId" class="new-badge">{{ t('saleOrderCreate.newBadge') }}</span>
                </div>
              </div>
              <div class="c-size">
                <span class="cell-label">{{ t('saleOrderCreate.colSize') }}</span>
                <div v-if="row.isWindow" class="size-pair">
                  <input
                    class="cell-input cell-input-size"
                    type="number"
                    min="1"
                    step="1"
                    :value="row.width ?? ''"
                    :disabled="saving || orderFinal || measuresLocked"
                    :aria-label="t('saleOrderCreate.width')"
                    @change="onRowMeasure(row.key, 'width', $event)"
                  />
                  <span>×</span>
                  <input
                    class="cell-input cell-input-size"
                    type="number"
                    min="1"
                    step="1"
                    :value="row.height ?? ''"
                    :disabled="saving || orderFinal || measuresLocked"
                    :aria-label="t('saleOrderCreate.height')"
                    @change="onRowMeasure(row.key, 'height', $event)"
                  />
                </div>
                <span v-else>—</span>
              </div>
              <div class="c-qty">
                <span class="cell-label">{{ t('common.count') }}</span>
                <div v-if="row.formulaId" class="qty-pair">
                  <input
                    class="cell-input cell-input-size"
                    type="number"
                    min="1"
                    step="1"
                    :value="packagePieceCount(row)"
                    :disabled="saving || orderFinal"
                    :aria-label="t('steklopaket.packageCount')"
                    @change="onRowCount(row.key, $event)"
                  />
                  <span>{{ t('saleOrderCreate.packageShort') }}</span>
                </div>
                <div v-else-if="!row.isService" class="qty-pair">
                  <input
                    class="cell-input cell-input-size"
                    type="number"
                    min="1"
                    step="1"
                    :value="rowCountInput(row)"
                    :disabled="saving || orderFinal"
                    :aria-label="t('common.count')"
                    @change="onRowCount(row.key, $event)"
                  />
                  <span>{{ t('saleOrderCreate.pieceUnit') }}</span>
                </div>
                <span v-else>{{ formatNum(row.count) }}</span>
              </div>
              <div class="c-area">
                <span class="cell-label">{{ t('saleOrderCreate.colAreaMeter') }}</span>
                <span v-if="row.formulaId">{{ formatFixed(rowArea(row), 2) }} {{ t('saleOrderCreate.kvUnit') }} · {{ formatFixed(Number(row.packageMeters || 0), 2) }} {{ t('saleOrderCreate.meterUnit') }}</span>
                <span v-else-if="row.isWindow">{{ formatFixed(Number(row.count) || 0, 2) }} {{ t('saleOrderCreate.kvUnit') }}</span>
                <span v-else>—</span>
              </div>
              <div class="c-sum">
                <span class="cell-label">{{ t('common.sum') }}</span>
                <span class="font-medium text-gray-800 dark:text-white/90">{{ amt(row.sum) }}</span>
              </div>
              <div class="c-weight">
                <span class="cell-label">{{ t('saleOrderCreate.weight') }}</span>
                <span>{{ formatRowWeight(row) }}</span>
              </div>
              <div class="c-menu">
                <button
                  type="button"
                  class="icon-btn"
                  :aria-label="t('common.actions')"
                  :aria-expanded="openMenuKey === row.key"
                  @click.stop="toggleRowMenu($event, row.key)"
                >
                  <MoreHorizontal class="h-4 w-4" />
                </button>
                <div
                  v-if="openMenuKey === row.key && menuAnchor"
                  class="row-menu-pop"
                  :style="{ top: `${menuAnchor.top}px`, left: `${menuAnchor.left}px` }"
                >
                  <button type="button" :disabled="orderFinal" @click="toggleItemSelect(row.key); openMenuKey = null">
                    {{ selectedItemKeys.includes(row.key) ? t('saleOrderCreate.selectedRow') : t('saleOrderCreate.selectRow') }}
                  </button>
                  <button type="button" class="danger" :disabled="saving || orderFinal" @click="onRemoveItem(row.key); openMenuKey = null">
                    {{ t('common.delete') }}
                  </button>
                </div>
              </div>
            </div>
            <div v-if="row.formulaId && expandedKeys.includes(row.key)" class="item-detail">
              <div v-for="(line, lineIdx) in formulaBreakdown(row)" :key="lineIdx" class="layer-row">
                <span class="layer-name">{{ line.name }}</span>
                <template v-if="line.kind === 'GLASS'">
                  <span>{{ formatInt(line.pieces) }} {{ t('saleOrderCreate.pieceUnit') }}</span>
                  <span>{{ formatFixed(line.area, 3) }} {{ t('saleOrderCreate.kvUnit') }}</span>
                  <input
                    class="cell-input cell-input-sum"
                    inputmode="decimal"
                    :value="amountToText(line.price)"
                    :disabled="saving || orderFinal"
                    :aria-label="t('saleOrderCreate.sellingPrice')"
                    @change="onRowGlassPrice(row.key, line.glassIndex, $event)"
                  />
                  <span>{{ amt(line.sum) }}</span>
                </template>
                <template v-else>
                  <span>{{ formatFixed(line.meters, 2) }} {{ t('saleOrderCreate.meterUnit') }} ×</span>
                  <label class="meter-rate">
                    <span>{{ t('steklopaket.meterRate') }}</span>
                    <input
                      class="cell-input cell-input-sum"
                      inputmode="decimal"
                      :value="amountToText(line.price)"
                      :disabled="saving || orderFinal || !auth.canOverridePackagePrice"
                      :aria-label="t('steklopaket.meterRate')"
                      @change="onRowPrice(row.key, $event)"
                    />
                  </label>
                  <span>= {{ amt(line.sum) }}</span>
                </template>
              </div>
            </div>
          </article>
          <div v-if="displayItems.length" class="items-foot">
            <span class="c-idx" />
            <span class="c-kind" />
            <span class="c-product">{{ t('saleOrderCreate.itemsTotal') }}</span>
            <span class="c-size" />
            <span class="c-qty">
              <template v-if="itemsTotalPackageCount > 0">{{ formatInt(itemsTotalPackageCount) }} {{ t('saleOrderCreate.packageShort') }} · </template>
              {{ formatInt(itemsTotalPieces) }} {{ t('saleOrderCreate.pieceUnit') }}
            </span>
            <span class="c-area">
              <template v-if="itemsFooterKvm > 0">{{ formatFixed(itemsFooterKvm, 2) }} {{ t('saleOrderCreate.kvUnit') }}</template>
              <template v-if="itemsFooterKvm > 0 && itemsTotalPackageMeters > 0"> · </template>
              <template v-if="itemsTotalPackageMeters > 0">{{ formatFixed(itemsTotalPackageMeters, 2) }} {{ t('saleOrderCreate.meterUnit') }}</template>
              <template v-if="!(itemsFooterKvm > 0) && !(itemsTotalPackageMeters > 0)">—</template>
            </span>
            <span class="c-sum">{{ amt(itemsTotalSum) }}</span>
            <span class="c-weight">{{ itemsTotalWeight > 0 ? `${formatNum(itemsTotalWeight)} ${t('saleOrderCreate.kg')}` : '—' }}</span>
            <span class="c-menu" />
          </div>
          <button v-if="openMenuKey != null" type="button" class="menu-backdrop" :aria-label="t('common.close')" @click="openMenuKey = null" />
        </div>
      </div>

      <div v-if="!orderFinal && displayItems.length" class="copy-bar">
        <button
          type="button"
          class="ghost"
          :disabled="saving || selectedItemKeys.length === 0"
          :title="t('saleOrderCreate.copyItemHint')"
          @click="copySelectedItems"
        >
          {{ t('saleOrderCreate.copyItem') }}
        </button>
        <button
          type="button"
          class="ghost"
          :disabled="saving || selectedItemKeys.length < 2"
          @click="makePackageFromSelected"
        >
          {{ t('steklopaket.makePackage') }}
        </button>
        <p v-if="itemError" class="copy-note">{{ itemError }}</p>
      </div>

      <div class="border-t border-gray-100 p-5">
        <div class="details-grid">
          <label v-if="needsRate" class="lbl">
            {{ t('saleOrderCreate.rate') }}
            <input
              :value="rateText"
              inputmode="decimal"
              autocomplete="off"
              :placeholder="rateLoading ? t('exchangeRates.rateLoading') : '0'"
              class="field"
              :class="{ 'rate-manual': rateIsManual, 'cursor-default bg-gray-50 dark:bg-white/[0.03]': !rateEditable }"
              :readonly="!rateEditable"
              :tabindex="rateEditable ? undefined : -1"
              :title="
                !isForeign
                  ? t('exchangeRates.rateAuto')
                  : draftItems.length > 0
                    ? t('saleOrderCreate.rateLocked')
                    : t('saleOrderCreate.rateEditHint')
              "
              @input="onRateInput"
            />
          </label>

          <div class="lbl span-2">
            <span>{{ t('saleOrderCreate.deliveryTitle') }}</span>
            <div
              class="type-toggle delivery-toggle"
              role="radiogroup"
              :aria-label="t('saleOrderCreate.deliveryTitle')"
            >
              <button
                type="button"
                role="radio"
                class="type-btn"
                :class="{ active: form.deliveryType === 'PICKUP' }"
                :aria-checked="form.deliveryType === 'PICKUP'"
                :disabled="deliveryTypeLocked"
                @click="setDeliveryType('PICKUP')"
              >
                {{ t('saleOrderCreate.pickup') }}
              </button>
              <button
                type="button"
                role="radio"
                class="type-btn"
                :class="{ active: form.deliveryType === 'DELIVERY' }"
                :aria-checked="form.deliveryType === 'DELIVERY'"
                :disabled="deliveryTypeLocked"
                @click="setDeliveryType('DELIVERY')"
              >
                {{ t('saleOrderCreate.delivery') }}
              </button>
            </div>
          </div>

          <label v-if="form.deliveryType === 'DELIVERY'" class="lbl">
            {{ t('saleOrderCreate.deliveryFee') }} ({{ curLabel }})
            <input
              :value="deliveryFeeText"
              inputmode="decimal"
              class="field total-field"
              placeholder="0"
              @input="onDeliveryFeeInput"
            />
          </label>

          <div class="lbl" :class="{ 'span-2': !needsRate }">
            <label for="order-total-sum">{{ t('saleOrderCreate.orderSumRequired') }} ({{ curLabel }})</label>
            <div class="total-row">
              <input
                id="order-total-sum"
                :value="totalSumText"
                inputmode="decimal"
                class="field total-field"
                placeholder="0"
                @input="onTotalSumInput"
              />
              <button
                type="button"
                class="pull-total-btn"
                :disabled="!(itemsTotalSum > 0)"
                :title="t('saleOrderCreate.pullItemsTotal')"
                :aria-label="t('saleOrderCreate.pullItemsTotal')"
                @click="pullItemsTotal"
              >
                <Magnet class="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>

        <div class="details-notes">
          <p class="total-hint">{{ t('saleOrderCreate.orderSumHint') }}</p>
          <p v-if="needsRate" class="cur-hint">
            <span v-if="!rateLoading && !(form.exchangeRate > 0)" class="text-amber-600">{{ t('saleOrderCreate.rateMissing') }}</span>
            <template v-else>
              <span v-if="rateIsManual" class="text-amber-600">
                {{ t('saleOrderCreate.rateManual', { rate: formatRate(cbuRate) }) }}
                <button v-if="rateEditable" type="button" class="link-btn" @click="resetRate">{{ t('saleOrderCreate.rateReset') }}</button>.
              </span>
              <span v-else-if="cbuRateDate">{{ t('exchangeRates.cbuRate') }} · {{ cbuRateDate.split('-').reverse().join('.') }}. </span>
              <span v-if="isForeign">{{ t('saleOrderCreate.currencyHint') }}</span>
              <span v-else>{{ t('saleOrderCreate.rateForGoodsHint') }}</span>
            </template>
          </p>
        </div>
      </div>

      <div class="save-bar border-t border-gray-100 p-5">
        <div class="save-info">
          <span v-if="saveBlockReason" class="save-warn">{{ saveBlockReason }}</span>
          <template v-else>
            <template v-if="deliveryFeeValue > 0">
              <span class="save-label">{{ t('saleOrderCreate.orderSum') }}</span>
              <span class="save-part">{{ amt(form.totalSum) }}</span>
              <span class="save-label">+ {{ t('saleOrderCreate.deliveryFeeShort') }}</span>
              <span class="save-part">{{ amt(deliveryFeeValue) }}</span>
              <span class="save-label">=</span>
            </template>
            <span v-else class="save-label">{{ t('saleOrderCreate.orderSum') }}</span>
            <span class="save-total">{{ amt(grandTotal) }}</span>
            <template v-if="isForeign && form.exchangeRate > 0">
              <span class="save-label" :title="t('saleOrderCreate.rate')">× {{ formatRate(form.exchangeRate) }}</span>
              <span class="save-label">=</span>
              <span class="save-part">{{ moneyIn(grandTotal * form.exchangeRate, 'UZS', t('common.currency')) }}</span>
            </template>
            <span v-if="discountText" class="save-label">· {{ t('saleOrderCreate.discountKept', { value: discountText }) }}</span>
          </template>
        </div>
        <div class="flex gap-2">
          <router-link :to="backTo" class="ghost">{{ t('common.cancel') }}</router-link>
          <button
            type="button"
            class="btn"
            :class="{ 'wholesale-btn': !isEdit && form.saleType === 'WHOLESALE' }"
            :disabled="saving || !!saveBlockReason"
            @click="onSave"
          >
            <CheckCheck v-if="!isEdit && form.saleType === 'WHOLESALE'" class="me-1.5 h-4 w-4" />
            {{
              saving
                ? '...'
                : !isEdit && form.saleType === 'WHOLESALE'
                  ? t('saleOrderCreate.saveWholesale')
                  : t('common.save')
            }}
          </button>
        </div>
      </div>
      </template>
    </div>

    <div v-if="clientModal" class="overlay">
      <div class="modal">
        <h3 class="title mb-4">{{ t('saleOrderCreate.newClient') }}</h3>
        <div v-if="clientError" class="err mb-3">{{ clientError }}</div>
        <form class="space-y-3" @submit.prevent="onCreateClient">
          <label class="lbl">
            {{ t('common.fullName') }} *
            <input v-model="clientForm.fullName" required class="field" />
          </label>
          <label class="lbl">
            {{ t('common.phone') }} *
            <input
              :value="clientForm.phone"
              required
              inputmode="tel"
              placeholder="+998-(97)-221-88-96"
              maxlength="19"
              class="field"
              @input="onClientPhoneInput"
            />
          </label>
          <label class="lbl">
            {{ t('common.address') }} *
            <input v-model="clientForm.address" required class="field" />
          </label>
          <label class="lbl">
            {{ t('saleOrderCreate.additionalPhone') }}
            <input
              :value="clientForm.additionalPhone"
              inputmode="tel"
              placeholder="+998-(97)-221-88-96"
              maxlength="19"
              class="field"
              @input="onClientAdditionalPhoneInput"
            />
          </label>
          <div class="flex justify-end gap-2 pt-1">
            <button type="button" class="ghost" @click="clientModal = false">{{ t('common.cancel') }}</button>
            <button type="submit" class="btn" :disabled="clientSaving">
              {{ clientSaving ? '...' : t('common.save') }}
            </button>
          </div>
        </form>
      </div>
    </div>
  </AdminLayout>
</template>

<script setup lang="ts">
import DateField from '@/components/crm/DateField.vue'
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import AdminLayout from '@/components/layout/AdminLayout.vue'
import PageBreadcrumb from '@/components/common/PageBreadcrumb.vue'
import SearchableSelect from '@/components/crm/SearchableSelect.vue'
import {
  Banknote,
  Boxes,
  CheckCheck,
  DollarSign,
  Magnet,
  Package,
  Scissors,
  ShoppingBag,
  ShoppingCart,
  Plus,
  UserRound,
  ChevronRight,
  MoreHorizontal,
  Warehouse as WarehouseIcon,
  Wrench,
} from 'lucide-vue-next'
import Swal from 'sweetalert2'
import {
  createSaleOrder,
  fetchSaleOrder,
  updateSaleOrder,
  type DeliveryType,
  type SaleOrder,
  type SaleOrderInitialItem,
  type SaleType,
} from '@/api/sales'
import { fetchSaleOrderItems, type SaleOrderItem } from '@/api/saleOrderItems'
import {
  ensureStekloFormula,
  fetchStekloCatalog,
  quoteSteklopaket,
  type StekloFormula,
  type StekloGoods,
  type StekloQuote,
} from '@/api/steklopaket'
// import CuttingPreview from '@/components/crm/CuttingPreview.vue'
import { fetchWarehouses, type Warehouse } from '@/api/warehouses'
import { createClient, fetchClients, type Client } from '@/api/clients'
import { balanceIn, fetchClientBalance, type ClientBalance } from '@/api/clientBalances'
import { useCbuRate } from '@/composables/useCbuRate'
import { fetchUserOptions, type UserItem } from '@/api/users'
import { fetchGoods, fetchGoodsCategories, type Goods, type GoodsCategory } from '@/api/goods'
import { fetchStocksByWarehouse, type Stock } from '@/api/stocks'
import { useAuthStore } from '@/stores/auth'
import { formatApiError } from '@/api/http'
import { amountToText, formatAmountInput, money } from '@/utils/format'
import { BASE_CURRENCY, CURRENCIES, currencySymbol, formatRate, moneyIn, type CurrencyCode } from '@/utils/currency'
import {
  DEFAULT_SEALANT_MM,
  DEFAULT_SPACER_MM,
  GLASS_WORKER_METER_RATE,
  frameLengthMeters,
  glassFormula,
  glassLineAmount,
  glassPackageMeters,
  glassPackageWeight,
  isGlassPackage,
  packageThicknessMm,
} from '@/utils/glassPackage'
import { formatUzPhone, isCompleteUzPhone } from '@/utils/phone'

const { t } = useI18n()
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()
const warehouses = ref<Warehouse[]>([])
const clients = ref<Client[]>([])
const users = ref<UserItem[]>([])
const goods = ref<Goods[]>([])
const goodsCategories = ref<GoodsCategory[]>([])
const stocks = ref<Stock[]>([])

const editId = route.name === 'SaleOrderEdit' ? Number(route.params.id) || 0 : 0
const isEdit = editId > 0
const backTo = isEdit ? `/sales/${editId}` : '/sales'
const editOrder = ref<SaleOrder | null>(null)
const orderFinal = computed(() => ['COMPLETED', 'CANCELLED'].includes(editOrder.value?.orderStatus || ''))
const deliveryTypeLocked = computed(() =>
  ['IN_DELIVERY', 'DELIVERED', 'WORK_DONE', 'COMPLETED', 'CANCELLED'].includes(editOrder.value?.orderStatus || ''),
)

interface DraftItem {
  key: number
  /** Saqlangan pozitsiya ID'si; yangi qo'shilganda yo'q. */
  itemId?: number
  goodsId: number
  goodsName: string
  isWindow: boolean
  isService: boolean
  width: number | null
  height: number | null
  pieces: number | null
  count: number
  priceCost: number
  priceSelling: number
  cutKerfMm: number | null
  cutAllowRotate: boolean | null
  cutCandidateGoodsIds?: string | null
  cutCategoryId?: number | null
  glassLayers?: number | null
  spacerWidthMm?: number | null
  sealantDepthMm?: number | null
  formulaId?: number | null
  formulaName?: string | null
  packageMeters?: number | null
  meterPrice?: number | null
  glassAmount?: number | null
  /** Qo'lda yoki qatorlardan yig'ilgan oyna kv.m narxi. Qayta hisobda saqlanadi. */
  glassKvmOverride?: number | null
  /** Har bir oyna qatlamining o‘z sotish narxi. Bitta qatlam o‘zgasa, qolgani turadi. */
  glassLayerPrices?: number[] | null
  assemblyAmount?: number | null
  /** Serverda hisoblanadi; qator summasiga kiradi. */
  shatlankaAmount?: number | null
  weightKg?: number | null
  priceNote?: string | null
}

const draftItems = ref<DraftItem[]>([])
/** Tahrirlashda olib tashlangan saqlangan pozitsiyalar: saqlanganda o'chiriladi, qoldig'i omborga qaytadi. */
const removedItems = ref<DraftItem[]>([])
const selectedItemKeys = ref<number[]>([])
const expandedKeys = ref<number[]>([])
const openMenuKey = ref<number | null>(null)
const menuAnchor = ref<{ top: number; left: number } | null>(null)

function toggleRowMenu(event: MouseEvent, key: number) {
  if (openMenuKey.value === key) {
    openMenuKey.value = null
    menuAnchor.value = null
    return
  }
  const rect = (event.currentTarget as HTMLElement).getBoundingClientRect()
  menuAnchor.value = { top: rect.bottom + 4, left: rect.right }
  openMenuKey.value = key
}
let draftSeq = 0
const saving = ref(false)
const saved = ref(false)
const error = ref<string | null>(null)
const itemError = ref<string | null>(null)
const clientModal = ref(false)
const clientSaving = ref(false)
const clientError = ref<string | null>(null)
const clientBalances = ref<ClientBalance[]>([])
const balanceLoading = ref(false)
const balanceError = ref<string | null>(null)
let balanceRequest = 0

const form = reactive({
  clientId: 0,
  warehouseId: 0,
  userId: 0,
  orderDate: todayLocal(),
  plannedReadyDate: '',
  comment: '',
  totalSum: 0,
  deliveryType: 'PICKUP' as DeliveryType,
  saleType: '' as SaleType | '',
  deliveryFee: 0,
  currency: null as CurrencyCode | null,
  /** Xorijiy buyurtmada buyurtma kursi; so'mdagi buyurtmada faqat xorijiy narxli mahsulotni o'girish uchun. */
  exchangeRate: 0,
})

const isForeign = computed(() => !!form.currency && form.currency !== BASE_CURRENCY)
const hasForeignGoods = computed(() => goods.value.some((g) => goodsCurrency(g) !== BASE_CURRENCY))
const needsRate = computed(() => isForeign.value || hasForeignGoods.value)
const curLabel = computed(() => currencySymbol(form.currency, t('common.currency')))
const { rate: cbuRate, rateDate: cbuRateDate, loading: rateLoading } = useCbuRate(
  () => (isForeign.value ? form.currency : needsRate.value ? 'USD' : null),
  () => form.orderDate,
)
/** Xodim qo'lda kiritgan kurs; null - Markaziy bank kursi. Server uni faqat valyutali buyurtmada qabul qiladi. */
const manualRate = ref<number | null>(null)
const rateText = ref('')
const rateEditable = computed(() => isForeign.value && draftItems.value.length === 0)

watch(isForeign, (foreign) => {
  if (!foreign) manualRate.value = null
})
const rateIsManual = computed(
  () => manualRate.value != null && cbuRate.value > 0 && Math.abs(manualRate.value - cbuRate.value) >= 0.0001,
)

watch(
  [cbuRate, manualRate],
  () => {
    form.exchangeRate = manualRate.value ?? cbuRate.value
  },
  { immediate: true },
)

watch(
  () => form.exchangeRate,
  (v) => {
    if (formatAmountInput(rateText.value).value !== v) rateText.value = v > 0 ? amountToText(v) : ''
  },
  { immediate: true },
)

function onRateInput(e: Event) {
  if (!rateEditable.value) return
  const el = e.target as HTMLInputElement
  const { text, value } = formatAmountInput(el.value)
  rateText.value = text
  el.value = text
  manualRate.value = value > 0 ? value : null
}

function resetRate() {
  manualRate.value = null
}

function amt(v?: number | null) {
  return isForeign.value ? moneyIn(v, form.currency) : money(v)
}

function goodsCurrency(g: Goods): CurrencyCode {
  return g.priceCurrency || BASE_CURRENCY
}

/** Katalog narxini buyurtma valyutasiga o'giradi; kurs bo'lmasa 0 (qo'lda kiritiladi). */
function goodsPriceIn(g: Goods) {
  const price = Number(g.priceSelling || 0)
  const from = goodsCurrency(g)
  if (from === form.currency) return price
  if (!(form.exchangeRate > 0)) return 0
  const converted = from === BASE_CURRENCY ? price / form.exchangeRate : price * form.exchangeRate
  return Math.round(converted * 100) / 100
}

const totalSumText = ref('')
const deliveryFeeText = ref('')
const priceSellingText = ref('')
const deliveryFeeValue = computed(() => (form.deliveryType === 'DELIVERY' ? form.deliveryFee : 0))
const grandTotal = computed(() => form.totalSum + deliveryFeeValue.value)

function setDeliveryType(type: DeliveryType) {
  form.deliveryType = type
}

function onDeliveryFeeInput(e: Event) {
  const el = e.target as HTMLInputElement
  const { text, value } = formatAmountInput(el.value)
  deliveryFeeText.value = text
  el.value = text
  form.deliveryFee = value
}

function onTotalSumInput(e: Event) {
  const el = e.target as HTMLInputElement
  const cleaned = el.value.replace(/\s/g, '').replace(',', '.').replace(/[^\d.]/g, '')
  const [intPart = '', ...rest] = cleaned.split('.')
  const fraction = rest.join('').slice(0, 2)
  const hasDot = cleaned.includes('.')
  const grouped = intPart.replace(/^0+(?=\d)/, '').replace(/\B(?=(\d{3})+(?!\d))/g, ' ')
  totalSumText.value = hasDot ? `${grouped}.${fraction}` : grouped
  el.value = totalSumText.value
  form.totalSum = Number(`${intPart || '0'}.${fraction || '0'}`)
}

const clientForm = reactive({
  fullName: '',
  phone: '+998-',
  address: '',
  additionalPhone: '',
})

const itemForm = reactive({
  goodsId: 0,
  count: 1,
  width: 0,
  height: 0,
  priceCost: 0,
  priceSelling: 0,
  cutKerfMm: '' as number | '',
  cutAllowRotate: true,
})

function onPriceSellingInput(e: Event) {
  const el = e.target as HTMLInputElement
  const { text, value } = formatAmountInput(el.value)
  priceSellingText.value = text
  el.value = text
  itemForm.priceSelling = value
}

watch(
  () => itemForm.priceSelling,
  (v) => {
    if (formatAmountInput(priceSellingText.value).value !== v) {
      priceSellingText.value = v > 0 ? amountToText(v) : ''
    }
  },
)

function todayLocal() {
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
}

function dateToApi(date: string) {
  if (date.length !== 10) return date
  const now = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date}T${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
}

function formatNum(v?: number | null) {
  if (v == null || Number.isNaN(Number(v))) return '—'
  return new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 4 }).format(Number(v))
}

function formatFixed(v: number, digits: number) {
  return new Intl.NumberFormat('uz-UZ', {
    minimumFractionDigits: digits,
    maximumFractionDigits: digits,
  }).format(Number(v) || 0)
}

function qtyWithUnit(v: number, windowMode: boolean) {
  return windowMode ? `${formatNum(v)} ${t('saleOrderCreate.kvmUnit')}` : formatNum(v)
}

function isWindow(g?: Goods | null) {
  return (g?.type || '').toUpperCase() === 'WINDOW'
}

function isService(g?: Goods | null) {
  return (g?.type || '').toUpperCase() === 'SERVICE'
}

function isFinishedProduct(g?: Goods | null) {
  return (g?.type || '').toUpperCase() === 'FINISHED_PRODUCT'
}

const selectedGoods = computed(() => goods.value.find((g) => g.id === itemForm.goodsId) || null)
const categoryHasWindow = computed(() => {
  if (!itemCategoryId.value) return false
  return goods.value.some(
    (g) =>
      g.categoryId === itemCategoryId.value &&
      isWindow(g) &&
      (!g.status || g.status === 'ACTIVE'),
  )
})
/** Butun list ham, kesish (kategoriya langar varag‘i) ham WINDOW hisobida. */
const isWindowGoods = computed(() => isWindow(selectedGoods.value))
const measuresLocked = computed(() => form.saleType === 'WHOLESALE')
const isServiceGoods = computed(() => isService(selectedGoods.value))
/* Kesish rejasi yangi sotuv formasida yopiq — optimizatsiya alohida sahifada.
const showCuttingPreview = computed(
  () =>
    isWindowGoods.value &&
    Number(itemForm.width) > 0 &&
    Number(itemForm.height) > 0 &&
    Number(itemForm.count) > 0,
)
*/

const computedKvm = computed(() => {
  if (!isWindowGoods.value) return 0
  return (Number(itemForm.width || 0) * Number(itemForm.height || 0) * Number(itemForm.count || 0)) / 10000
})

const glassLayers = ref(0)
const spacerWidthMm = ref(DEFAULT_SPACER_MM)
const sealantDepthMm = ref(DEFAULT_SEALANT_MM)

const packageFormula = computed(() =>
  glassFormula(Number(selectedGoods.value?.thickness || 0), glassLayers.value, Number(spacerWidthMm.value || 0)),
)
const packageThickness = computed(() =>
  packageThicknessMm(Number(selectedGoods.value?.thickness || 0), glassLayers.value, Number(spacerWidthMm.value || 0)),
)
const packageFrameMeters = computed(() =>
  frameLengthMeters(
    Number(itemForm.width || 0),
    Number(itemForm.height || 0),
    Number(itemForm.count || 0),
    glassLayers.value,
    Number(sealantDepthMm.value || 0),
  ),
)

const computedMeters = computed(() =>
  glassPackageMeters(Number(itemForm.width || 0), Number(itemForm.height || 0), Number(itemForm.count || 0), glassLayers.value),
)

const computedWeight = computed(() => {
  if (!isWindowGoods.value || !(computedKvm.value > 0)) return null
  if (isGlassPackage(glassLayers.value)) {
    return glassPackageWeight(
      computedKvm.value,
      glassLayers.value,
      selectedGoods.value?.thickness,
      selectedGoods.value?.weightPerSqm,
    )
  }
  const per = Number(selectedGoods.value?.weightPerSqm || 0)
  if (!(per > 0)) return null
  return Math.round(computedKvm.value * per * 100) / 100
})

const computedSum = computed(() => {
  if (isWindowGoods.value) {
    return computedKvm.value * Number(itemForm.priceSelling || 0)
  }
  if (isServiceGoods.value) return Number(itemForm.priceSelling || 0)
  return Number(itemForm.count || 0) * Number(itemForm.priceSelling || 0)
})

const activeWarehouses = computed(() => {
  const active = warehouses.value.filter((w) => !w.status || w.status === 'ACTIVE')
  if (auth.warehouseIds == null) return active
  const allowed = new Set(auth.warehouseIds)
  return active.filter((w) => allowed.has(w.id))
})

/** Select kengligi tanlangan ombor nomi uzunligiga mos. */
const warehouseSelectWidth = computed(() => {
  const selected = activeWarehouses.value.find((w) => w.id === form.warehouseId)?.name
  const label = selected || t('saleOrderCreate.selectWarehouse')
  const chars = Array.from(label).length
  return `${Math.min(42, Math.max(14, chars + 3))}ch`
})

const clientOptions = computed(() =>
  clients.value
    .filter((c) => !c.status || c.status === 'ACTIVE')
    .map((c) => ({ value: c.id, label: c.fullName })),
)

const stockByGoodsId = computed(() => {
  const map = new Map<number, number>()
  for (const s of stocks.value) {
    if (!s.goodsId) continue
    const qty = Number(s.pieceCount != null ? s.pieceCount : s.count || 0)
    map.set(s.goodsId, (map.get(s.goodsId) || 0) + qty)
  }
  return map
})

function hasWarehouseStock(g: Goods) {
  if (isService(g)) return true
  return (stockByGoodsId.value.get(g.id) || 0) > 0 || releasedStock(g.id) > 0
}

function releasedStock(goodsId: number) {
  if (!editOrder.value || form.warehouseId !== editOrder.value.warehouseId) return 0
  return removedItems.value.filter((d) => d.goodsId === goodsId).reduce((acc, d) => acc + d.count, 0)
}

const availableByGoodsId = computed(() => {
  const map = new Map<number, number>()
  for (const s of stocks.value) {
    if (!s.goodsId) continue
    map.set(s.goodsId, (map.get(s.goodsId) || 0) + Number(s.count || 0))
  }
  return map
})

function remainingStock(goodsId: number) {
  const reserved = draftItems.value
    .filter((d) => d.goodsId === goodsId && !d.itemId && !d.formulaId)
    .reduce((acc, d) => acc + d.count, 0)
  return (availableByGoodsId.value.get(goodsId) || 0) - reserved + releasedStock(goodsId)
}

/** Oyna qoldig'i donada: backend StockPieces bilan bir xil - mahsulot o'lchamidan, bo'lmasa ombordagi nisbatdan. */
function remainingWindowPieces(g: Goods, kvm: number) {
  const w = Number(g.width || 0)
  const h = Number(g.height || 0)
  if (w > 0 && h > 0) return (kvm * 10000) / (w * h)
  const stockKvm = availableByGoodsId.value.get(g.id) || 0
  return stockKvm > 0 ? ((stockByGoodsId.value.get(g.id) || 0) * kvm) / stockKvm : 0
}

const pieceFormat = new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 2 })

function stockLeftText(g: Goods) {
  const left = Math.max(remainingStock(g.id), 0)
  if (!isWindow(g)) return `${formatNum(left)} ${g.unitTypeName || t('saleOrderCreate.pieceUnit')}`
  const pieces = pieceFormat.format(remainingWindowPieces(g, left))
  return `${pieces} ${t('saleOrderCreate.pieceUnit')} · ${qtyWithUnit(left, true)}`
}

const sellerOptions = computed(() =>
  auth.isElevated
    ? users.value
    : users.value.filter((u) => u.username === auth.username || u.id === editOrder.value?.userId),
)

const itemKind = ref<'PRODUCT' | 'SERVICE' | 'CUT' | 'PACKAGE'>('PRODUCT')
const packageFormulaId = ref(0)
const packageFormulas = ref<StekloFormula[]>([])
const stekloChitas = ref<StekloGoods[]>([])
interface PackageSize {
  categoryId: number
  width: number
  height: number
  count: number
}

function blankPackageSize(categoryId = 0): PackageSize {
  return { categoryId, width: 0, height: 0, count: 1 }
}

const packageSizes = ref<PackageSize[]>([blankPackageSize()])
const packagePaste = ref('')
const sellableFormulas = computed(() => packageFormulas.value.filter((f) => f.active && f.sellable))
const itemCategoryId = ref(0)
const plainProduct = ref(true)
const cutSelected = ref<number[]>([])

interface CutPart {
  id: number
  categoryId: number
  width: number
  height: number
  count: number
  priceSelling: number
}

let cutPartSeq = 0
const cutParts = ref<CutPart[]>([])

function categorySheets(categoryId: number) {
  return goods.value.filter(
    (g) =>
      isWindow(g) &&
      g.categoryId === categoryId &&
      (!g.status || g.status === 'ACTIVE') &&
      Number(g.width) > 0 &&
      Number(g.height) > 0,
  )
}

const cutCategories = computed(() => {
  const map = new Map<number, string>()
  for (const g of goods.value) {
    if (!isWindow(g) || !g.categoryId) continue
    if (g.status && g.status !== 'ACTIVE') continue
    if (!map.has(g.categoryId)) map.set(g.categoryId, g.categoryName || `#${g.categoryId}`)
  }
  return [...map.entries()]
    .map(([id, label]) => ({ id, label }))
    .sort((a, b) => a.label.localeCompare(b.label, 'uz'))
})

const selectedCutCategories = computed(() => cutCategories.value.filter((c) => cutSelected.value.includes(c.id)))

function toggleCutCategory(id: number) {
  cutSelected.value = cutSelected.value.includes(id)
    ? cutSelected.value.filter((x) => x !== id)
    : [...cutSelected.value, id]
}

function categoryStockText(categoryId: number) {
  const list = categorySheets(categoryId)
  const kvm = list.reduce((acc, g) => acc + Math.max(remainingStock(g.id), 0), 0)
  return `${list.length} list · ${qtyWithUnit(kvm, true)}`
}

/** Chakana oynani kesish: avval listlar, keyin o‘lcham. Oddiy tovar uchun alohida tugma bor. */
const cuttingMode = computed(() => form.saleType === 'RETAIL')

const showCutComposer = computed(() => false)

function sheetsOf(categoryId: number) {
  return categorySheets(categoryId)
}

function partKvm(part: CutPart) {
  return (Number(part.width || 0) * Number(part.height || 0) * Number(part.count || 0)) / 10000
}

function onCutCategory(part: CutPart) {
  const list = sheetsOf(part.categoryId)
  const primary = list.slice().sort((a, b) => remainingStock(b.id) - remainingStock(a.id))[0]
  if (primary) part.priceSelling = goodsPriceIn(primary)
}

function blankCutPart(categoryId: number): CutPart {
  const part: CutPart = { id: ++cutPartSeq, categoryId, width: 0, height: 0, count: 1, priceSelling: 0 }
  if (categoryId) onCutCategory(part)
  return part
}

function partsOf(categoryId: number) {
  return cutParts.value.filter((part) => part.categoryId === categoryId)
}

function removeCutPart(id: number) {
  cutParts.value = cutParts.value.filter((part) => part.id !== id)
}

/** Belgilangan oyna turlari o‘lcham qatorini o‘zi ochadi — alohida tanlov yo‘q. */
watch(
  () => selectedCutCategories.value.map((c) => c.id).join(','),
  (signature) => {
    const ids = signature ? signature.split(',').map(Number) : []
    const keep = new Set(ids)
    cutParts.value = cutParts.value.filter((part) => keep.has(part.categoryId))
    for (const id of ids) {
      if (!cutParts.value.some((part) => part.categoryId === id)) cutParts.value.push(blankCutPart(id))
    }
  },
)

function addCutPart() {
  const categoryId = selectedCutCategories.value[selectedCutCategories.value.length - 1]?.id
  if (!categoryId) return
  cutParts.value.push(blankCutPart(categoryId))
}

const canAddCut = computed(() => {
  if (!headerReady.value || cutParts.value.length === 0) return false
  return cutParts.value.every((part) => {
    const list = sheetsOf(part.categoryId)
    return (
      list.length > 0 &&
      Number(part.width) > 0 &&
      Number(part.height) > 0 &&
      Number(part.count) > 0 &&
      Number(part.priceSelling) > 0
    )
  })
})

function onAddCutParts() {
  if (!canAddCut.value) return
  itemError.value = null
  const pending: DraftItem[] = []
  for (const part of cutParts.value) {
    const list = sheetsOf(part.categoryId)
    const kvm = partKvm(part)
    const enough = list.filter((g) => remainingStock(g.id) + 1e-9 >= kvm)
    const pool = enough.length ? enough : list
    const primary = pool.slice().sort((a, b) => remainingStock(b.id) - remainingStock(a.id))[0]
    if (!primary) {
      itemError.value = t('saleOrderCreate.cutPickFirst')
      return
    }
    const left = remainingStock(primary.id)
    if (kvm > left + 1e-9) {
      itemError.value = t('saleOrderCreate.notEnoughStock', {
        left: qtyWithUnit(Math.max(left, 0), true),
        requested: qtyWithUnit(kvm, true),
      })
      return
    }
    pending.push({
      key: 0,
      goodsId: primary.id,
      goodsName: primary.name,
      isWindow: true,
      isService: false,
      width: Number(part.width),
      height: Number(part.height),
      pieces: Number(part.count),
      count: kvm,
      priceCost: Number(primary.priceCost || 0),
      priceSelling: Number(part.priceSelling),
      cutKerfMm: null,
      cutAllowRotate: true,
      cutCandidateGoodsIds: list.map((g) => g.id).join(','),
      cutCategoryId: part.categoryId,
    })
  }
  for (const row of pending) {
    row.key = ++draftSeq
    draftItems.value.push(row)
  }
  cutParts.value = selectedCutCategories.value.map((c) => blankCutPart(c.id))
}

const productCategoryOptions = computed(() =>
  goodsCategories.value
    .filter((c) => !c.status || c.status === 'ACTIVE')
    .slice()
    .sort((a, b) => a.name.localeCompare(b.name, 'uz'))
    .map((c) => ({
      value: c.id,
      label: c.name,
      searchText: c.name,
    })),
)

const selectedCategoryLabel = computed(
  () =>
    productCategoryOptions.value.find((c) => c.value === itemCategoryId.value)?.label
    || goodsCategories.value.find((c) => c.id === itemCategoryId.value)?.name
    || '',
)

const productPickerOptions = computed(() =>
  goods.value
    .filter(
      (g) =>
        (!g.status || g.status === 'ACTIVE') &&
        isWindow(g) &&
        g.categoryId === itemCategoryId.value,
    )
    .map((g) => ({
      value: g.id,
      label: g.name,
      searchText: [g.name, g.width, g.height].filter((part) => part != null && part !== '').join(' '),
    })),
)

const plainProductOptions = computed(() =>
  goods.value
    .filter(
      (g) =>
        (!g.status || g.status === 'ACTIVE') &&
        !isService(g),
    )
    .map((g) => ({
      value: g.id,
      label: isFinishedProduct(g)
        ? `${g.name} · ${t('goods.types.FINISHED_PRODUCT')}`
        : g.name,
      searchText: g.name,
    })),
)

const goodsOptions = computed(() =>
  goods.value
    .filter((g) => (!g.status || g.status === 'ACTIVE') && (hasWarehouseStock(g) || g.id === itemForm.goodsId))
    .filter((g) => (itemKind.value === 'SERVICE') === isService(g))
    .filter((g) => itemKind.value !== 'PRODUCT' || !itemCategoryId.value || g.categoryId === itemCategoryId.value)
    .map((g) => ({
      value: g.id,
      label: isFinishedProduct(g)
        ? `${g.name} · ${t('goods.types.FINISHED_PRODUCT')}`
        : g.name,
    })),
)

watch(itemKind, () => {
  itemForm.goodsId = 0
  itemCategoryId.value = 0
  glassLayers.value = 0
  itemError.value = null
})

function setPackage(layers: 2 | 3) {
  const next = glassLayers.value === layers ? 0 : layers
  glassLayers.value = next
  if (next) {
    if (!(Number(spacerWidthMm.value) > 0)) spacerWidthMm.value = DEFAULT_SPACER_MM
    if (!(Number(sealantDepthMm.value) > 0)) sealantDepthMm.value = DEFAULT_SEALANT_MM
  }
  const g = selectedGoods.value
  if (g && !(itemForm.priceSelling > 0)) itemForm.priceSelling = goodsPriceIn(g)
  itemError.value = null
}

function toggleExpand(key: number) {
  expandedKeys.value = expandedKeys.value.includes(key)
    ? expandedKeys.value.filter((item) => item !== key)
    : [...expandedKeys.value, key]
}

function rowKind(row: DraftItem) {
  if (row.formulaId) return { cls: 'steklo', label: t('steklopaket.kind') }
  if (row.isService) return { cls: 'service', label: t('saleOrderCreate.kindService') }
  if (row.isWindow || row.cutCategoryId) return { cls: 'cut', label: t('saleOrderCreate.kindCut') }
  return { cls: 'product', label: t('saleOrderCreate.kindProduct') }
}

function rowTitle(row: DraftItem) {
  const name = row.formulaName || row.goodsName || ''
  const kind = t('steklopaket.kind')
  return name.startsWith(kind) ? name : `${kind} ${name}`.trim()
}

function glassLayerPricesOf(row: DraftItem): number[] {
  const formula = packageFormulas.value.find((item) => item.id === row.formulaId)
  const override = Number(row.glassKvmOverride || 0)
  const prices: number[] = []
  for (const layer of formula?.layers || []) {
    if (layer.type !== 'GLASS') continue
    const own = Number(row.glassLayerPrices?.[prices.length] || 0)
    if (own > 0) {
      prices.push(own)
      continue
    }
    if (override > 0) {
      prices.push(override)
      continue
    }
    const item = goods.value.find((entry) => entry.id === layer.productId)
    prices.push(item ? goodsPriceIn(item) : 0)
  }
  return prices
}

function formulaBreakdown(row: DraftItem) {
  const formula = packageFormulas.value.find((item) => item.id === row.formulaId)
  if (!formula) return []
  const area = rowArea(row)
  const pieces = packagePieceCount(row)
  const glassPrices = glassLayerPricesOf(row)
  let glassIndex = 0
  return formula.layers.map((layer) => {
    const item = goods.value.find((entry) => entry.id === layer.productId)
    const name = item?.categoryName || layer.productName || ''
    if (layer.type === 'CHITA') {
      return {
        kind: 'CHITA' as const,
        name,
        meters: Number(row.packageMeters || 0),
        price: Number(row.meterPrice || 0),
        sum: Number(row.assemblyAmount || 0),
      }
    }
    const price = glassPrices[glassIndex] || 0
    const line = {
      kind: 'GLASS' as const,
      glassIndex,
      name,
      pieces,
      area,
      price,
      sum: Math.round(area * price * 100) / 100,
    }
    glassIndex += 1
    return line
  })
}

function formulaCategoryLabel(row: DraftItem): string {
  const formula = packageFormulas.value.find((item) => item.id === row.formulaId)
  const parts = (formula?.layers || []).map((layer) => {
    const item = goods.value.find((entry) => entry.id === layer.productId)
    return item?.categoryName || layer.productName || ''
  }).filter(Boolean)
  return parts.join('\n') || row.formulaName || row.goodsName || ''
}

function rowFormula(row: DraftItem): string {
  if (!isGlassPackage(row.glassLayers)) return ''
  const g = goods.value.find((x) => x.id === row.goodsId)
  const thickness = Number(g?.thickness || 0)
  const spacer = Number(row.spacerWidthMm || DEFAULT_SPACER_MM)
  const formula = glassFormula(thickness, Number(row.glassLayers), spacer)
  const thick = packageThicknessMm(thickness, Number(row.glassLayers), spacer)
  return formula ? `${formula} · ${formatNum(thick)} mm` : ''
}

watch(itemCategoryId, (categoryId) => {
  itemError.value = null
  if (!categoryId) {
    const current = goods.value.find((g) => g.id === itemForm.goodsId)
    if (current && isWindow(current)) itemForm.goodsId = 0
    return
  }
  const current = goods.value.find((g) => g.id === itemForm.goodsId)
  if (current?.categoryId === categoryId && isWindow(current)) return
  const list = goods.value.filter(
    (g) =>
      g.categoryId === categoryId &&
      (!g.status || g.status === 'ACTIVE') &&
      !isService(g),
  )
  const windows = list.filter((g) => isWindow(g))
  const pool = windows.length ? windows : list
  const primary = pool.slice().sort((a, b) => remainingStock(b.id) - remainingStock(a.id))[0]
  itemForm.goodsId = primary?.id || 0
})

const headerReady = computed(
  () =>
    form.clientId > 0 &&
    form.warehouseId > 0 &&
    form.userId > 0 &&
    !!form.orderDate &&
    !!form.plannedReadyDate &&
    !!form.currency,
)

const canAddItem = computed(() => {
  if (!headerReady.value || itemForm.goodsId <= 0 || Number(itemForm.count) <= 0) return false
  if (isWindowGoods.value) {
    return Number(itemForm.width) > 0 && Number(itemForm.height) > 0 && Number(itemForm.priceSelling) > 0
  }
  return Number(itemForm.priceSelling) > 0
})

function rowMeters(row: { width: number | null; height: number | null; pieces: number | null; glassLayers?: number | null }) {
  return glassPackageMeters(Number(row.width || 0), Number(row.height || 0), Number(row.pieces || 0), Number(row.glassLayers || 0))
}

function rowAmount(row: DraftItem) {
  if (row.formulaId) return Number(row.glassAmount || 0) + Number(row.assemblyAmount || 0) + Number(row.shatlankaAmount || 0)
  return glassLineAmount(row.count, row.priceSelling)
}

function formulaGlassLayers(row: DraftItem): number {
  const formula = packageFormulas.value.find((item) => item.id === row.formulaId)
  const layers = formula?.layers.filter((layer) => layer.type === 'GLASS').length || 0
  return layers > 0 ? layers : 1
}

function packagePieceCount(row: DraftItem): number {
  return Math.max(0, Math.round(Number(row.pieces || row.count || 0)))
}

function glassPieceCount(row: DraftItem): number {
  return packagePieceCount(row) * formulaGlassLayers(row)
}

function glassArea(row: DraftItem): number {
  return (Number(row.width || 0) * Number(row.height || 0) * glassPieceCount(row)) / 10000
}

function glassKvmPrice(row: DraftItem): number {
  const area = glassArea(row)
  if (!(area > 0)) return 0
  return Math.round(Number(row.glassAmount || 0) / area)
}

function rowArea(row: DraftItem) {
  return (Number(row.width || 0) * Number(row.height || 0) * Number(row.pieces || row.count || 0)) / 10000
}

const displayItems = computed(() =>
  draftItems.value.map((d) => ({ ...d, sum: rowAmount(d) })),
)

const itemsTotalSum = computed(() => displayItems.value.reduce((acc, r) => acc + r.sum, 0))
const itemsTotalPieces = computed(() => displayItems.value.reduce((acc, r) => acc + rowPieceCount(r), 0))
const itemsTotalKvm = computed(() =>
  displayItems.value.reduce((acc, r) => acc + (r.formulaId ? glassArea(r) : r.isWindow ? Number(r.count) || 0 : 0), 0),
)
const itemsTotalGlass = computed(() =>
  displayItems.value.reduce((acc, r) => {
    if (r.formulaId) return acc + Number(r.glassAmount || 0)
    if (r.isWindow) return acc + r.sum
    return acc
  }, 0),
)
const itemsTotalPackageCount = computed(() =>
  displayItems.value.reduce((acc, r) => acc + (r.formulaId ? packagePieceCount(r) : 0), 0),
)
const itemsTotalPackageKvm = computed(() =>
  displayItems.value.reduce((acc, r) => acc + (r.formulaId ? rowArea(r) : 0), 0),
)
/** Footer: paket kv.m + oddiy oyna (count = kv.m). */
const itemsFooterKvm = computed(() =>
  displayItems.value.reduce((acc, r) => {
    if (r.formulaId) return acc + rowArea(r)
    if (r.isWindow) return acc + (Number(r.count) || 0)
    return acc
  }, 0),
)
const itemsTotalPackageMeters = computed(() =>
  displayItems.value.reduce((acc, r) => acc + (r.formulaId ? Number(r.packageMeters || 0) : 0), 0),
)
const itemsTotalPackageSum = computed(() =>
  displayItems.value.reduce((acc, r) => acc + (r.formulaId ? Number(r.assemblyAmount || 0) : 0), 0),
)

function formatInt(v: number) {
  return new Intl.NumberFormat('uz-UZ', { maximumFractionDigits: 0 }).format(Math.round(v || 0))
}

function rowPieceCount(row: { isWindow: boolean; pieces: number | null; count: number; formulaId?: number | null }) {
  if (row.formulaId) return glassPieceCount(row as DraftItem)
  if (row.isWindow) return Math.max(0, Math.round(Number(row.pieces) || 0))
  return Number(row.count) || 0
}

function rowCountInput(row: { isWindow: boolean; pieces: number | null; count: number }) {
  return row.isWindow ? rowPieceCount(row) : row.count
}

/** WINDOW: vazn (kg) = kv.m × 1 m² vazni. Steklo paket: kv.m × qavat × qalinlik × 2.5 */
function rowWeight(row: { isWindow?: boolean; goodsId: number; count: number; glassLayers?: number | null; formulaId?: number | null; weightKg?: number | null }): number | null {
  if (row.formulaId) return row.weightKg != null ? Number(row.weightKg) : null
  if (!row.isWindow || !(row.count > 0)) return null
  const g = goods.value.find((x) => x.id === row.goodsId)
  if (isGlassPackage(row.glassLayers)) {
    return glassPackageWeight(row.count, Number(row.glassLayers), g?.thickness, g?.weightPerSqm)
  }
  const per = Number(g?.weightPerSqm || 0)
  if (!(per > 0)) return null
  return Math.round(row.count * per * 100) / 100
}

function formatRowWeight(row: { isWindow?: boolean; goodsId: number; count: number }): string {
  const w = rowWeight(row)
  return w != null ? formatNum(w) : '—'
}

const itemsTotalWeight = computed(() =>
  displayItems.value.reduce((acc, r) => acc + (rowWeight(r) || 0), 0),
)

function pullItemsTotal() {
  const total = Math.round(itemsTotalSum.value * 100) / 100
  if (!(total > 0)) return
  form.totalSum = total
  totalSumText.value = amountToText(total)
}

const saveBlockReason = computed(() => {
  if (!form.saleType) return t('saleOrderCreate.chooseSaleTypeFirst')
  if (!form.currency) return t('saleOrderCreate.currencyRequired')
  if (!form.orderDate) return t('saleOrderCreate.orderDateRequired')
  if (!form.plannedReadyDate) return t('saleOrderCreate.dueDateRequired')
  if (!headerReady.value) return t('saleOrderCreate.selectHeader')
  if (!(form.totalSum > 0)) return t('saleOrderCreate.enterSum')
  if (isForeign.value && !(form.exchangeRate > 0)) return t('saleOrderCreate.rateMissing')
  return null
})

const discountText = computed(() => {
  const o = editOrder.value
  if (!o?.discountType || !(Number(o.discountValue) > 0)) return ''
  return o.discountType === 'PERCENTAGE' ? `${Number(o.discountValue)}%` : amt(Number(o.discountValue))
})

watch(
  () => form.saleType,
  (type, prev) => {
    if (type !== 'WHOLESALE' || !prev) return
    const g = selectedGoods.value
    if (g && isWindow(g)) {
      itemForm.width = Number(g.width || 0)
      itemForm.height = Number(g.height || 0)
    }
    for (const row of draftItems.value) {
      if (!row.isWindow) continue
      const goodsRow = goods.value.find((x) => x.id === row.goodsId)
      const width = Number(goodsRow?.width || 0)
      const height = Number(goodsRow?.height || 0)
      if (!(width > 0) || !(height > 0)) continue
      if (Number(row.width) === width && Number(row.height) === height) continue
      detachSaved(row)
      row.width = width
      row.height = height
      const pieces = Number(row.pieces || 0)
      if (pieces > 0) row.count = windowKvm(width, height, pieces)
    }
    refreshStockError()
  },
)

watch(
  () => itemForm.goodsId,
  (id) => {
    const g = goods.value.find((x) => x.id === id)
    if (!g) return
    itemForm.priceCost = Number(g.priceCost || 0)
    if (itemKind.value === 'CUT') {
      itemForm.priceSelling = goodsPriceIn(g)
      return
    }
    itemForm.priceSelling = goodsPriceIn(g)
    itemForm.count = 1
    if (isWindow(g)) {
      itemForm.width = Number(g.width || 0)
      itemForm.height = Number(g.height || 0)
    } else {
      itemForm.width = 0
      itemForm.height = 0
    }
  },
)

watch(
  () => [form.exchangeRate, form.currency] as const,
  ([, cur], [, prevCur]) => {
    const g = selectedGoods.value
    if (!g) return
    if (cur !== prevCur || goodsCurrency(g) !== cur) itemForm.priceSelling = goodsPriceIn(g)
  },
)

const clientDebtLine = computed(() => {
  if (balanceLoading.value && clientBalances.value.length === 0) return '...'
  return CURRENCIES.map((c) => {
    const debt = Number(balanceIn(clientBalances.value, c)?.totalDebt || 0)
    return moneyIn(debt, c, t('common.currency'))
  }).join(' · ')
})

async function loadClientBalance() {
  const clientId = form.clientId
  const current = ++balanceRequest
  balanceError.value = null
  if (!clientId) {
    clientBalances.value = []
    return
  }
  balanceLoading.value = true
  try {
    const res = await fetchClientBalance(clientId, { fromDate: '2000-01-01', toDate: '2100-12-31' })
    if (current === balanceRequest) clientBalances.value = res.data || []
  } catch (e) {
    if (current === balanceRequest) {
      clientBalances.value = []
      balanceError.value = formatApiError(e, t('saleOrderCreate.balanceError'))
    }
  } finally {
    if (current === balanceRequest) balanceLoading.value = false
  }
}

watch(
  () => form.clientId,
  (id, prev) => {
    clientBalances.value = []
    void loadClientBalance()
    if (!prev || prev === id || !id) return
    const rows = draftItems.value.filter((d) => d.formulaId)
    if (!rows.length) return
    itemError.value = t('steklopaket.clientReprice')
    const before = itemsTotalSum.value
    void (async () => {
      for (const row of rows) {
        row.priceNote = null
        await requoteFormula(row)
      }
      syncPackageTotal(before)
    })()
  },
)

watch(
  () => form.warehouseId,
  async (warehouseId) => {
    itemForm.goodsId = 0
    stocks.value = []
    if (!warehouseId) return
    try {
      const res = await fetchStocksByWarehouse(warehouseId)
      stocks.value = res.data || []
    } catch (e) {
      error.value = formatApiError(e)
    }
  },
)

async function load() {
  error.value = null
  try {
    const [w, c, u, g, cats] = await Promise.all([
      fetchWarehouses(),
      fetchClients(),
      fetchUserOptions(),
      fetchGoods(),
      fetchGoodsCategories(),
    ])
    warehouses.value = w.data || []
    clients.value = c.data || []
    users.value = u.data || []
    goods.value = g.data || []
    goodsCategories.value = (cats || []).slice().sort((a, b) => a.id - b.id)
    const steklo = (await fetchStekloCatalog().catch(() => ({ data: null }))).data
    packageFormulas.value = steklo?.formulas || []
    stekloChitas.value = steklo?.chitas || []
    if (isEdit) {
      await fillFromOrder()
    } else if (!form.warehouseId && activeWarehouses.value[0]) {
      form.warehouseId = activeWarehouses.value[0].id
    }
    if (form.warehouseId) {
      const stockRes = await fetchStocksByWarehouse(form.warehouseId)
      stocks.value = stockRes.data || []
    }
    if (isEdit) return
    const me = users.value.find((x) => x.username === auth.username)
    if (!form.userId || !sellerOptions.value.some((u) => u.id === form.userId)) {
      form.userId = me?.id || sellerOptions.value[0]?.id || 0
    }
    const qClientId = Number(route.query.clientId)
    if (qClientId > 0 && clients.value.some((c) => c.id === qClientId)) {
      form.clientId = qClientId
    }
  } catch (e) {
    error.value = formatApiError(e)
  }
}

function onItemFormEnter(event: KeyboardEvent) {
  if (event.defaultPrevented || event.isComposing) return
  const target = event.target as HTMLElement | null
  if (!target || !['INPUT', 'SELECT'].includes(target.tagName)) return
  if (target.closest('.dropdown')) return
  event.preventDefault()
  if (itemKind.value === 'PACKAGE') {
    addPackageItems()
    return
  }
  onAddItem()
}

function onAddItem() {
  if (itemKind.value === 'PACKAGE') return
  if (!canAddItem.value || !selectedGoods.value) return
  itemError.value = null
  const g = selectedGoods.value
  const cutMode = itemKind.value === 'CUT'
  const windowMode = isWindowGoods.value
  const selling = Number(itemForm.priceSelling)
  const layers = cutMode && isGlassPackage(glassLayers.value) ? glassLayers.value : null
  const pieces = isService(g) ? 1 : Number(itemForm.count)
  const count = windowMode ? computedKvm.value : pieces

  if (!isService(g) && !cutMode) {
    const left = remainingStock(g.id)
    if (count > left + 1e-9) {
      itemError.value = t('saleOrderCreate.notEnoughStock', {
        left: qtyWithUnit(Math.max(left, 0), windowMode),
        requested: qtyWithUnit(count, windowMode),
      })
      return
    }
  }

  const categoryId = cutMode ? itemCategoryId.value : null
  const categorySheetsList = categoryId ? sheetsOf(categoryId) : []
  draftItems.value.push({
    key: ++draftSeq,
    goodsId: g.id,
    goodsName: cutMode ? (selectedCategoryLabel.value || g.categoryName || g.name) : g.name,
    isWindow: windowMode,
    isService: isService(g),
    width: windowMode ? Number(itemForm.width) : null,
    height: windowMode ? Number(itemForm.height) : null,
    pieces: windowMode ? pieces : null,
    count,
    priceCost: Number(itemForm.priceCost),
    priceSelling: selling,
    cutKerfMm: cutMode && itemForm.cutKerfMm !== '' ? Number(itemForm.cutKerfMm) : null,
    cutAllowRotate: cutMode ? itemForm.cutAllowRotate : null,
    cutCategoryId: categoryId,
    glassLayers: isGlassPackage(layers) ? layers : null,
    spacerWidthMm: isGlassPackage(layers) ? Math.round(Number(spacerWidthMm.value) || DEFAULT_SPACER_MM) : null,
    sealantDepthMm: isGlassPackage(layers) ? Math.round(Number(sealantDepthMm.value) || DEFAULT_SEALANT_MM) : null,
    cutCandidateGoodsIds:
      categorySheetsList.length
        ? categorySheetsList.map((sheet) => sheet.id).join(',')
        : null,
  })
}

function quoteBody(formulaId: number, width: number, height: number, count: number, meterPrice?: number, priceNote?: string) {
  return {
    formulaId,
    clientId: form.clientId,
    warehouseId: form.warehouseId || undefined,
    width,
    height,
    count,
    currency: form.currency || undefined,
    exchangeRate: form.exchangeRate > 0 ? form.exchangeRate : undefined,
    meterPrice,
    priceNote,
  }
}

function applyGlassKvmOverride(row: DraftItem) {
  const layers = row.glassLayerPrices
  if (layers?.length) {
    const area = rowArea(row)
    if (!(area > 0)) return
    const glass = Math.round(layers.reduce((sum, price) => sum + area * Number(price || 0), 0) * 100) / 100
    row.glassAmount = glass
    const pieces = packagePieceCount(row)
    if (pieces > 0) row.priceSelling = (glass + Number(row.assemblyAmount || 0) + Number(row.shatlankaAmount || 0)) / pieces
    return
  }
  const price = Number(row.glassKvmOverride || 0)
  if (!(price > 0)) return
  const area = glassArea(row)
  if (!(area > 0)) return
  const glass = Math.round(area * price * 100) / 100
  row.glassAmount = glass
  const pieces = packagePieceCount(row)
  if (pieces > 0) row.priceSelling = (glass + Number(row.assemblyAmount || 0) + Number(row.shatlankaAmount || 0)) / pieces
}

function applyQuote(row: DraftItem, quote: StekloQuote) {
  row.formulaId = quote.formulaId
  row.formulaName = quote.formulaName
  row.goodsId = quote.goodsId
  row.goodsName = quote.formulaName || quote.goodsName
  row.isWindow = true
  row.isService = false
  row.width = Number(quote.width)
  row.height = Number(quote.height)
  row.pieces = Number(quote.pieces)
  row.count = Number(quote.pieces)
  row.packageMeters = Number(quote.packageMeters)
  row.meterPrice = Number(quote.meterPrice)
  row.glassAmount = Number(quote.glassAmount)
  row.assemblyAmount = Number(quote.assemblyAmount)
  row.weightKg = Number(quote.weightKg)
  row.priceSelling = Number(quote.unitPrice) + (row.pieces > 0 ? Number(row.shatlankaAmount || 0) / row.pieces : 0)
  row.priceCost = Number(quote.unitCost)
  row.priceNote = quote.priceNote || null
  row.glassLayers = null
  row.spacerWidthMm = null
  row.sealantDepthMm = null
  row.cutCategoryId = null
  row.cutCandidateGoodsIds = null
}

function syncPackageTotal(before: number) {
  const header = Math.round(Number(form.totalSum || 0) * 100) / 100
  const prev = Math.round(before * 100) / 100
  if (header === 0 || Math.abs(header - prev) < 0.01) pullItemsTotal()
}

async function requoteFormula(row: DraftItem, meterPrice?: number, priceNote?: string) {
  if (!row.formulaId || !(Number(row.width) > 0) || !(Number(row.height) > 0)) return
  const pieces = Number(row.pieces || row.count || 0)
  if (!(pieces > 0)) return
  const keepPrice = meterPrice ?? (row.priceNote ? Number(row.meterPrice) : undefined)
  const keepNote = priceNote ?? (row.priceNote || undefined)
  try {
    const res = await quoteSteklopaket(quoteBody(
      row.formulaId,
      Number(row.width),
      Number(row.height),
      pieces,
      keepPrice,
      keepNote,
    ))
    if (res.data) {
      applyQuote(row, res.data)
      applyGlassKvmOverride(row)
    }
  } catch (e) {
    itemError.value = formatApiError(e)
  }
}

function parsePackagePaste(text: string) {
  const categoryId = packageSizes.value[0]?.categoryId || 0
  const rows: PackageSize[] = []
  for (const line of text.split(/\r?\n/)) {
    const parts = line.trim().split(/[\t;,]+/).map((part) => Number(part.trim().replace(/\s/g, '').replace(',', '.')))
    if (parts.length < 3 || !(parts[0] > 0) || !(parts[1] > 0) || !(parts[2] > 0)) continue
    rows.push({ categoryId, width: parts[0], height: parts[1], count: Math.max(1, Math.round(parts[2])) })
  }
  return rows
}

function onPackagePaste(e: ClipboardEvent) {
  const text = e.clipboardData?.getData('text') || ''
  const rows = parsePackagePaste(text)
  if (!rows.length) return
  e.preventDefault()
  packageSizes.value = rows
  packagePaste.value = text
}

async function addPackageItems() {
  itemError.value = null
  if (!headerReady.value || packageFormulaId.value <= 0) return
  const sizes = packageSizes.value.filter((size) => size.width > 0 && size.height > 0 && size.count > 0)
  if (!sizes.length) {
    itemError.value = t('steklopaket.needSize')
    return
  }
  const before = itemsTotalSum.value
  const added: DraftItem[] = []
  try {
    for (const size of sizes) {
      const res = await quoteSteklopaket(quoteBody(packageFormulaId.value, size.width, size.height, size.count))
      if (!res.data?.goodsId) throw new Error(t('steklopaket.notSellable'))
      const row: DraftItem = {
        key: ++draftSeq,
        goodsId: res.data.goodsId,
        goodsName: res.data.formulaName,
        isWindow: true,
        isService: false,
        width: size.width,
        height: size.height,
        pieces: size.count,
        count: size.count,
        priceCost: 0,
        priceSelling: 0,
        cutKerfMm: null,
        cutAllowRotate: null,
      }
      applyQuote(row, res.data)
      added.push(row)
    }
  } catch (e) {
    itemError.value = formatApiError(e)
    return
  }
  draftItems.value.push(...added)
  packageSizes.value = [blankPackageSize()]
  packagePaste.value = ''
  syncPackageTotal(before)
  refreshStockError()
}

function packagePieces(row: DraftItem) {
  if (row.pieces != null && Number(row.pieces) > 0) return Math.round(Number(row.pieces))
  const width = Number(row.width || 0)
  const height = Number(row.height || 0)
  if (row.isWindow && width > 0 && height > 0 && Number(row.count) > 0) {
    return Math.max(1, Math.round((Number(row.count) * 10000) / (width * height)))
  }
  return Math.round(Number(row.count) || 0)
}

async function pickChitas(count: number) {
  const chitas = stekloChitas.value.filter((item) => item.id > 0)
  if (!chitas.length || count <= 0) return null
  if (chitas.length === 1) return Array.from({ length: count }, () => chitas[0].id)
  const fields = Array.from({ length: count }, (_, index) => {
    const options = chitas.map((item) => `<option value="${item.id}">${item.name.replace(/[&<>"]/g, (ch) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[ch] || ch))}</option>`).join('')
    return `<label style="display:block;margin:0.4rem 0;text-align:left">${index + 1}<select id="steklo-chita-${index}" class="swal2-select" style="width:100%;margin:0.2rem 0 0">${options}</select></label>`
  }).join('')
  const result = await Swal.fire({
    title: t('steklopaket.pickChita'),
    html: fields,
    focusConfirm: false,
    showCancelButton: true,
    confirmButtonText: t('common.save'),
    cancelButtonText: t('common.cancel'),
    confirmButtonColor: '#465fff',
    preConfirm: () => {
      const ids = Array.from({ length: count }, (_, index) => Number((document.getElementById(`steklo-chita-${index}`) as HTMLSelectElement | null)?.value || 0))
      if (ids.some((id) => !(id > 0))) {
        Swal.showValidationMessage(t('steklopaket.pickChita'))
        return false
      }
      return ids
    },
  })
  return result.isConfirmed && Array.isArray(result.value) ? result.value as number[] : null
}

async function makePackageFromSelected() {
  itemError.value = null
  const picked = draftItems.value.filter((row) => selectedItemKeys.value.includes(row.key))
  const glasses = picked.filter((row) => row.isWindow && !row.formulaId && !row.isService)
  if (glasses.length < 2 || glasses.length !== picked.length) {
    itemError.value = t('steklopaket.needGlass')
    return
  }
  const width = Number(glasses[0].width || 0)
  const height = Number(glasses[0].height || 0)
  const pieces = packagePieces(glasses[0])
  const same = glasses.every((row) => Number(row.width) === width && Number(row.height) === height && packagePieces(row) === pieces)
  if (!(width > 0) || !(height > 0) || !(pieces > 0) || !same) {
    itemError.value = t('steklopaket.sizeMismatch')
    return
  }
  const chitaIds = await pickChitas(glasses.length - 1)
  if (!chitaIds) {
    if (!stekloChitas.value.length) itemError.value = t('steklopaket.pickChita')
    return
  }
  const layers: { type: 'GLASS' | 'CHITA'; productId: number }[] = []
  glasses.forEach((row, index) => {
    if (index > 0) layers.push({ type: 'CHITA', productId: chitaIds[index - 1] })
    layers.push({ type: 'GLASS', productId: row.goodsId })
  })
  const before = itemsTotalSum.value
  try {
    const ensured = await ensureStekloFormula(layers)
    const formulaId = ensured.data?.id
    if (!formulaId) throw new Error(t('steklopaket.notSellable'))
    const quoted = await quoteSteklopaket(quoteBody(formulaId, width, height, pieces))
    if (!quoted.data?.goodsId) throw new Error(t('steklopaket.notSellable'))
    const row: DraftItem = {
      key: ++draftSeq,
      goodsId: quoted.data.goodsId,
      goodsName: quoted.data.formulaName,
      isWindow: true,
      isService: false,
      width,
      height,
      pieces,
      count: pieces,
      priceCost: 0,
      priceSelling: 0,
      cutKerfMm: null,
      cutAllowRotate: null,
    }
    applyQuote(row, quoted.data)
    if (ensured.data && !packageFormulas.value.some((formula) => formula.id === ensured.data!.id)) {
      packageFormulas.value = [...packageFormulas.value, ensured.data]
    }
    const glass = Math.round(glasses.reduce((acc, old) => acc + glassLineAmount(Number(old.count) || 0, Number(old.priceSelling) || 0), 0) * 100) / 100
    const sourceArea = glasses.reduce((acc, old) => acc + (Number(old.count) || 0), 0)
    row.glassKvmOverride = sourceArea > 0 ? glass / sourceArea : null
    applyGlassKvmOverride(row)
    for (const old of glasses) {
      if (old.itemId) removedItems.value.push(old)
    }
    const drop = new Set(glasses.map((old) => old.key))
    draftItems.value = draftItems.value.filter((old) => !drop.has(old.key))
    selectedItemKeys.value = []
    draftItems.value.push(row)
    syncPackageTotal(before)
    refreshStockError()
  } catch (e) {
    itemError.value = formatApiError(e)
  }
}

function sameKind(g: Goods, row: { isWindow: boolean; isService: boolean }) {
  if (row.isService) return isService(g)
  if (row.isWindow) return isWindow(g)
  return !isService(g) && !isWindow(g)
}

function usesCategory(row: DraftItem) {
  return row.isWindow && row.cutCategoryId != null
}

function categoryLabel(id?: number | null) {
  if (id == null) return ''
  return goodsCategories.value.find((c) => c.id === id)?.name
    || cutCategories.value.find((c) => c.id === id)?.label
    || goods.value.find((g) => g.categoryId === id)?.categoryName
    || `#${id}`
}

function categoryOptionsFor(row: DraftItem) {
  const options = productCategoryOptions.value.map((c) => ({ value: c.value, label: c.label }))
  const id = row.cutCategoryId
  if (id != null && !options.some((o) => o.value === id)) {
    options.unshift({ value: id, label: categoryLabel(id) })
  }
  return options
}

function onRowCategory(key: number, categoryId: number) {
  const row = draftItems.value.find((d) => d.key === key)
  if (!row || orderFinal.value || row.cutCategoryId === categoryId) return
  const list = sheetsOf(categoryId)
  if (!list.length) return
  const primary = list.slice().sort((a, b) => remainingStock(b.id) - remainingStock(a.id))[0]
  if (!primary) return
  detachSaved(row)
  row.cutCategoryId = categoryId
  row.goodsId = primary.id
  row.goodsName = primary.name
  row.cutCandidateGoodsIds = list.map((g) => g.id).join(',')
  refreshStockError()
}

function rowGoodsOptions(row: DraftItem) {
  return goods.value
    .filter((g) => (!g.status || g.status === 'ACTIVE') && sameKind(g, row))
    .filter((g) => hasWarehouseStock(g) || g.id === row.goodsId)
    .map((g) => ({ value: g.id, label: g.name }))
}

function stockIsShort(row: { goodsId: number; isService: boolean; itemId?: number; formulaId?: number | null }) {
  if (row.isService || row.itemId || row.formulaId) return false
  return remainingStock(row.goodsId) < -1e-9
}

function refreshStockError() {
  itemError.value = draftItems.value.some((d) => stockIsShort(d)) ? t('saleOrderCreate.copyStockShort') : null
}

function detachSaved(row: DraftItem) {
  if (!row.itemId) return
  removedItems.value.push({ ...row })
  row.itemId = undefined
}

function windowKvm(width: number, height: number, pieces: number) {
  return (width * height * pieces) / 10000
}

function onRowMeasure(key: number, field: 'width' | 'height', e: Event) {
  const row = draftItems.value.find((d) => d.key === key)
  const input = e.target as HTMLInputElement
  if (!row?.isWindow || orderFinal.value || form.saleType === 'WHOLESALE') return
  const value = Number(input.value)
  if (!(value > 0)) {
    input.value = String(row[field] ?? '')
    return
  }
  if (row.formulaId) {
    detachSaved(row)
    row[field] = value
    const pieces = Number(row.pieces || row.count || 0)
    row.pieces = pieces
    row.count = pieces
    const before = itemsTotalSum.value
    void requoteFormula(row).then(() => syncPackageTotal(before))
    return
  }
  if (Number(row[field]) === value) return
  detachSaved(row)
  row[field] = value
  const width = Number(row.width || 0)
  const height = Number(row.height || 0)
  const pieces = Number(row.pieces || 0)
  if (width > 0 && height > 0 && pieces > 0) row.count = windowKvm(width, height, pieces)
  refreshStockError()
}

function onRowGlassPrice(key: number, glassIndex: number, e: Event) {
  const row = draftItems.value.find((d) => d.key === key)
  const input = e.target as HTMLInputElement
  if (!row?.formulaId || orderFinal.value) return
  const { text, value } = formatAmountInput(input.value)
  const prices = glassLayerPricesOf(row)
  const current = prices[glassIndex] ?? 0
  const area = rowArea(row)
  if (!(value > 0) || !(area > 0) || glassIndex < 0 || glassIndex >= prices.length) {
    input.value = amountToText(current)
    return
  }
  input.value = text
  if (Math.abs(current - value) < 0.5) return
  detachSaved(row)
  const before = itemsTotalSum.value
  prices[glassIndex] = value
  row.glassLayerPrices = prices
  row.glassKvmOverride = null
  const glass = Math.round(prices.reduce((sum, price) => sum + area * price, 0) * 100) / 100
  const pieces = packagePieceCount(row)
  row.glassAmount = glass
  if (pieces > 0) row.priceSelling = (glass + Number(row.assemblyAmount || 0) + Number(row.shatlankaAmount || 0)) / pieces
  syncPackageTotal(before)
}

function onRowGlassCount(key: number, e: Event) {
  const row = draftItems.value.find((d) => d.key === key)
  const input = e.target as HTMLInputElement
  if (!row?.formulaId || orderFinal.value) return
  const layers = formulaGlassLayers(row)
  const glass = Math.round(Number(input.value))
  if (!(glass > 0)) {
    input.value = String(glassPieceCount(row))
    return
  }
  const packages = Math.max(1, Math.round(glass / layers))
  if (packages === packagePieceCount(row)) {
    input.value = String(packages * layers)
    return
  }
  detachSaved(row)
  row.pieces = packages
  row.count = packages
  const before = itemsTotalSum.value
  void requoteFormula(row).then(() => syncPackageTotal(before))
}

function onRowCount(key: number, e: Event) {
  const row = draftItems.value.find((d) => d.key === key)
  const input = e.target as HTMLInputElement
  if (!row || row.isService || orderFinal.value) return
  const value = Number(input.value)
  const current = row.pieces != null ? Number(row.pieces) : Number(row.count)
  if (!(value > 0)) {
    input.value = String(current)
    return
  }
  if (current === value) return
  detachSaved(row)
  if (row.formulaId) {
    row.pieces = Math.max(1, Math.round(value))
    row.count = row.pieces
    const before = itemsTotalSum.value
    void requoteFormula(row).then(() => syncPackageTotal(before))
    return
  }
  if (row.isWindow) {
    row.pieces = Math.max(1, Math.round(value))
    const width = Number(row.width || 0)
    const height = Number(row.height || 0)
    if (width > 0 && height > 0) row.count = windowKvm(width, height, value)
  } else {
    row.count = value
  }
  refreshStockError()
}

async function onRowPrice(key: number, e: Event) {
  const row = draftItems.value.find((d) => d.key === key)
  const input = e.target as HTMLInputElement
  if (!row || orderFinal.value) return
  const { text, value } = formatAmountInput(input.value)
  input.value = text
  if (!(value > 0)) {
    input.value = amountToText(row.formulaId ? Number(row.meterPrice || 0) : row.priceSelling)
    return
  }
  if (row.formulaId) {
    if (!auth.canOverridePackagePrice) {
      input.value = amountToText(Number(row.meterPrice || 0))
      return
    }
    const result = await Swal.fire({
      title: t('steklopaket.priceNote'),
      input: 'text',
      inputAttributes: { required: 'true' },
      showCancelButton: true,
      confirmButtonText: t('common.save'),
      cancelButtonText: t('common.cancel'),
      confirmButtonColor: '#465fff',
    })
    const note = String(result.value || '')
    if (!result.isConfirmed || !note.trim()) {
      input.value = amountToText(Number(row.meterPrice || 0))
      return
    }
    detachSaved(row)
    row.meterPrice = value
    row.priceNote = note.trim()
    const before = itemsTotalSum.value
    void requoteFormula(row, value, note.trim()).then(() => syncPackageTotal(before))
    return
  }
  if (Math.abs(Number(row.priceSelling) - value) < 1e-9) return
  detachSaved(row)
  row.priceSelling = value
}

function changeRowGoods(key: number, goodsId: number) {
  const row = draftItems.value.find((d) => d.key === key)
  const g = goods.value.find((x) => x.id === goodsId)
  if (!row || !g || row.formulaId || row.goodsId === goodsId || orderFinal.value) return
  if (row.itemId) {
    removedItems.value.push({ ...row })
    row.itemId = undefined
  }
  const windowMode = isWindow(g)
  row.goodsId = g.id
  row.goodsName = g.name
  row.isWindow = windowMode
  row.isService = isService(g)
  row.priceCost = Number(g.priceCost || 0)
  const nextPrice = goodsPriceIn(g)
  if (nextPrice > 0) row.priceSelling = nextPrice
  if (!windowMode) {
    row.width = null
    row.height = null
    row.pieces = null
    row.cutKerfMm = null
    row.cutAllowRotate = null
  }
  refreshStockError()
}

function toggleItemSelect(key: number) {
  selectedItemKeys.value = selectedItemKeys.value.includes(key)
    ? selectedItemKeys.value.filter((k) => k !== key)
    : [...selectedItemKeys.value, key]
}

function copySelectedItems() {
  if (orderFinal.value || saving.value || selectedItemKeys.value.length === 0) return
  const picked = draftItems.value.filter((d) => selectedItemKeys.value.includes(d.key))
  for (const row of picked) {
    draftItems.value.push({
      key: ++draftSeq,
      goodsId: row.goodsId,
      goodsName: row.goodsName,
      isWindow: row.isWindow,
      isService: row.isService,
      width: row.width,
      height: row.height,
      pieces: row.pieces,
      count: row.count,
      priceCost: row.priceCost,
      priceSelling: row.priceSelling,
      cutKerfMm: row.cutKerfMm,
      cutAllowRotate: row.cutAllowRotate,
      cutCandidateGoodsIds: row.cutCandidateGoodsIds,
      cutCategoryId: row.cutCategoryId,
      glassLayers: row.glassLayers ?? null,
      spacerWidthMm: row.spacerWidthMm ?? null,
      sealantDepthMm: row.sealantDepthMm ?? null,
      formulaId: row.formulaId ?? null,
      formulaName: row.formulaName ?? null,
      packageMeters: row.packageMeters ?? null,
      meterPrice: row.meterPrice ?? null,
      glassAmount: row.glassAmount ?? null,
      glassKvmOverride: row.glassKvmOverride ?? null,
      glassLayerPrices: row.glassLayerPrices ? [...row.glassLayerPrices] : null,
      assemblyAmount: row.assemblyAmount ?? null,
      shatlankaAmount: row.shatlankaAmount ?? null,
      weightKg: row.weightKg ?? null,
      priceNote: row.priceNote ?? null,
    })
  }
  refreshStockError()
}

function onRemoveItem(key: number) {
  const row = draftItems.value.find((d) => d.key === key)
  if (row?.itemId) removedItems.value.push(row)
  draftItems.value = draftItems.value.filter((d) => d.key !== key)
  if (selectedItemKeys.value.includes(key)) {
    selectedItemKeys.value = selectedItemKeys.value.filter((k) => k !== key)
  }
  refreshStockError()
}

/** Saqlangan buyurtma vaqtini saqlab qoladi: kun o'zgarmasa, server uchun asl sana-vaqt yuboriladi. */
let originalOrderDate = ''

function toDraft(it: SaleOrderItem): DraftItem {
  const g = goods.value.find((x) => x.id === it.goodsId)
  const formulaId = it.formulaId ?? null
  const windowMode = !!formulaId || isWindow(g)
  const width = Number(it.width || 0)
  const height = Number(it.height || 0)
  const count = Number(it.count || 0)
  const pieces = formulaId
    ? Math.max(1, Math.round(count))
    : windowMode && width > 0 && height > 0
      ? Math.max(1, Math.round((count * 10000) / (width * height)))
      : null
  return {
    key: ++draftSeq,
    itemId: it.id,
    goodsId: Number(it.goodsId),
    goodsName: formulaId ? (it.formulaName || it.goodsName || g?.name || `#${it.goodsId}`) : (it.goodsName || g?.name || `#${it.goodsId}`),
    isWindow: windowMode,
    isService: formulaId ? false : isService(g),
    width: windowMode ? width : null,
    height: windowMode ? height : null,
    pieces,
    count,
    priceCost: Number(it.priceCost || 0),
    priceSelling: Number(it.priceSelling || 0),
    cutKerfMm: it.cutKerfMm != null ? Number(it.cutKerfMm) : null,
    cutAllowRotate: it.cutAllowRotate ?? null,
    cutCandidateGoodsIds: it.cutCandidateGoodsIds || null,
    cutCategoryId: formulaId ? null : (it.cutCategoryId ?? null),
    glassLayers: formulaId || !isGlassPackage(it.glassLayers) ? null : Number(it.glassLayers),
    spacerWidthMm: formulaId || !isGlassPackage(it.glassLayers) ? null : Number(it.spacerWidthMm || DEFAULT_SPACER_MM),
    sealantDepthMm: formulaId || !isGlassPackage(it.glassLayers) ? null : Number(it.sealantDepthMm || DEFAULT_SEALANT_MM),
    formulaId,
    formulaName: it.formulaName ?? null,
    packageMeters: it.packageMeters ?? null,
    meterPrice: it.meterPrice ?? null,
    glassAmount: it.glassAmount ?? null,
    glassLayerPrices: it.glassLayerPrices?.length ? it.glassLayerPrices.map(Number) : null,
    assemblyAmount: it.assemblyAmount ?? null,
    shatlankaAmount: it.shatlankaAmount != null ? Number(it.shatlankaAmount) : null,
    weightKg: it.weightKg != null ? Number(it.weightKg) : null,
    priceNote: it.priceNote ?? null,
  }
}

async function fillFromOrder() {
  const [o, its] = await Promise.all([fetchSaleOrder(editId), fetchSaleOrderItems(editId)])
  const order = o.data
  if (!order) throw new Error(t('saleOrderCreate.notFound'))
  editOrder.value = order
  originalOrderDate = order.orderDate || ''
  form.clientId = order.clientId || 0
  form.warehouseId = order.warehouseId || 0
  form.userId = order.userId || 0
  form.orderDate = originalOrderDate.slice(0, 10) || todayLocal()
  form.plannedReadyDate = order.plannedReadyDate?.slice(0, 10) || ''
  form.comment = order.comment || ''
  form.totalSum = Number(order.originalTotalSum ?? order.totalSum ?? 0)
  totalSumText.value = form.totalSum > 0 ? amountToText(form.totalSum) : ''
  form.deliveryType = order.deliveryType || 'PICKUP'
  form.deliveryFee = Number(order.deliveryFee || 0)
  deliveryFeeText.value = form.deliveryFee > 0 ? amountToText(form.deliveryFee) : ''
  form.saleType = order.saleType || 'RETAIL'
  form.currency = order.currency || null
  const rate = Number(order.exchangeRate || 0)
  manualRate.value = !!form.currency && form.currency !== BASE_CURRENCY && rate > 0 ? rate : null
  draftItems.value = (its.data || []).filter((it) => it.status !== 'DELETED' && it.goodsId).map(toDraft)
  removedItems.value = []
}

watch(
  () => form.orderDate,
  (date) => {
    if (form.plannedReadyDate && date && form.plannedReadyDate < date) {
      form.plannedReadyDate = date
    }
    if (!isEdit || !editOrder.value || date === originalOrderDate.slice(0, 10)) return
    if (manualRate.value === Number(editOrder.value.exchangeRate)) manualRate.value = null
  },
)

function itemPayload(d: DraftItem): SaleOrderInitialItem {
  const pieces = Number(d.pieces || d.count || 0)
  return {
    goodsId: d.goodsId,
    priceCost: d.priceCost,
    priceSelling: d.priceSelling,
    count: d.formulaId ? pieces : d.isWindow ? Number(d.pieces) : d.count,
    width: d.width ?? undefined,
    height: d.height ?? undefined,
    cutKerfMm: d.formulaId ? undefined : d.cutKerfMm ?? undefined,
    cutAllowRotate: d.formulaId ? undefined : d.cutAllowRotate ?? undefined,
    cutCandidateGoodsIds: d.formulaId ? undefined : d.cutCandidateGoodsIds || undefined,
    cutCategoryId: d.formulaId ? undefined : d.cutCategoryId || undefined,
    glassLayers: d.formulaId || !isGlassPackage(d.glassLayers) ? undefined : Number(d.glassLayers),
    spacerWidthMm: d.formulaId || !isGlassPackage(d.glassLayers) ? undefined : Number(d.spacerWidthMm || DEFAULT_SPACER_MM),
    sealantDepthMm: d.formulaId || !isGlassPackage(d.glassLayers) ? undefined : Number(d.sealantDepthMm || DEFAULT_SEALANT_MM),
    formulaId: d.formulaId || undefined,
    glassAmount: d.formulaId ? Number(d.glassAmount || 0) : undefined,
    glassLayerPrices: d.formulaId && (d.glassLayerPrices?.length || Number(d.glassKvmOverride) > 0)
      ? glassLayerPricesOf(d)
      : undefined,
    meterPrice: d.formulaId && d.priceNote ? Number(d.meterPrice || 0) : undefined,
    priceNote: d.formulaId && d.priceNote ? d.priceNote : undefined,
  }
}

async function saveEdit() {
  if (!form.currency) {
    error.value = t('saleOrderCreate.currencyRequired')
    return
  }
  saving.value = true
  error.value = null
  try {
    const sameDay = !!originalOrderDate && form.orderDate === originalOrderDate.slice(0, 10)
    await updateSaleOrder(editId, {
      warehouseId: form.warehouseId,
      userId: form.userId,
      orderDate: sameDay ? originalOrderDate : dateToApi(form.orderDate),
      plannedReadyDate: form.plannedReadyDate ? `${form.plannedReadyDate}T00:00:00` : null,
      totalSum: form.totalSum,
      clientId: form.clientId,
      comment: form.comment.trim(),
      deliveryType: form.deliveryType,
      deliveryFee: deliveryFeeValue.value,
      currency: form.currency,
      exchangeRate: isForeign.value && manualRate.value != null ? form.exchangeRate : undefined,
      items: draftItems.value.filter((d) => !d.itemId).map(itemPayload),
      removedItemIds: removedItems.value.map((d) => Number(d.itemId)),
    })
    saved.value = true
    void router.push(backTo)
  } catch (e) {
    error.value = formatApiError(e)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  } finally {
    saving.value = false
  }
}

async function onSave() {
  if (saving.value || saveBlockReason.value) return
  if (isEdit) {
    await saveEdit()
    return
  }
  if (form.saleType === 'WHOLESALE') {
    const result = await Swal.fire({
      title: t('saleOrderCreate.wholesaleConfirmTitle'),
      text: t('saleOrderCreate.wholesaleConfirmText', { sum: amt(grandTotal.value) }),
      icon: 'question',
      showCancelButton: true,
      confirmButtonText: t('saleOrderCreate.saveWholesale'),
      cancelButtonText: t('common.cancel'),
      confirmButtonColor: '#12b76a',
      cancelButtonColor: '#98a2b3',
      reverseButtons: true,
    })
    if (!result.isConfirmed) return
  }
  if (!form.currency) {
    error.value = t('saleOrderCreate.currencyRequired')
    return
  }
  saving.value = true
  error.value = null
  try {
    const res = await createSaleOrder({
      warehouseId: form.warehouseId,
      userId: form.userId,
      orderDate: dateToApi(form.orderDate),
      plannedReadyDate: form.plannedReadyDate ? `${form.plannedReadyDate}T00:00:00` : null,
      totalSum: form.totalSum,
      clientId: form.clientId,
      comment: form.comment.trim() || undefined,
      deliveryType: form.deliveryType,
      deliveryFee: deliveryFeeValue.value,
      currency: form.currency,
      exchangeRate: isForeign.value && manualRate.value != null ? form.exchangeRate : undefined,
      saleType: form.saleType || 'RETAIL',
      items: draftItems.value.map(itemPayload),
    })
    const id = res.data?.id
    if (!id) throw new Error(t('saleOrderCreate.notCreated'))
    saved.value = true
    const hasWindow = draftItems.value.some((d) => d.isWindow)
    void router.push(hasWindow ? `/sales/${id}/optimize` : `/sales/${id}`)
  } catch (e) {
    error.value = formatApiError(e)
    window.scrollTo({ top: 0, behavior: 'smooth' })
    if (form.warehouseId) {
      fetchStocksByWarehouse(form.warehouseId)
        .then((r) => (stocks.value = r.data || []))
        .catch(() => {})
    }
  } finally {
    saving.value = false
  }
}

onBeforeRouteLeave(() => {
  const dirty = isEdit
    ? removedItems.value.length > 0 || draftItems.value.some((d) => !d.itemId)
    : draftItems.value.length > 0
  if (saved.value || !dirty) return true
  return confirm(t('saleOrderCreate.leaveConfirm'))
})

onMounted(load)

function openClientModal() {
  clientForm.fullName = ''
  clientForm.phone = '+998-'
  clientForm.address = ''
  clientForm.additionalPhone = ''
  clientError.value = null
  clientModal.value = true
}

function onClientPhoneInput(e: Event) {
  const el = e.target as HTMLInputElement
  clientForm.phone = formatUzPhone(el.value)
}

function onClientAdditionalPhoneInput(e: Event) {
  const el = e.target as HTMLInputElement
  clientForm.additionalPhone = formatUzPhone(el.value)
}

async function onCreateClient() {
  clientSaving.value = true
  clientError.value = null
  try {
    if (!clientForm.fullName.trim()) {
      clientError.value = t('saleOrderCreate.fullNameRequired')
      return
    }
    if (!isCompleteUzPhone(clientForm.phone)) {
      clientError.value = t('saleOrderCreate.phoneInvalid')
      return
    }
    if (!clientForm.address.trim()) {
      clientError.value = t('saleOrderCreate.addressRequired')
      return
    }
    const extra = clientForm.additionalPhone.trim()
    const res = await createClient({
      fullName: clientForm.fullName.trim(),
      phone: formatUzPhone(clientForm.phone),
      address: clientForm.address.trim(),
      additionalPhone: extra && isCompleteUzPhone(extra) ? formatUzPhone(extra) : undefined,
    })
    const created = res.data
    const list = await fetchClients()
    clients.value = list.data || []
    if (created?.id) {
      form.clientId = created.id
    }
    clientModal.value = false
  } catch (e) {
    clientError.value = formatApiError(e)
  } finally {
    clientSaving.value = false
  }
}
</script>

<style scoped>
.card { border-radius: 1rem; border: 1px solid #e5e7eb; background: #fff; }
.title { font-size: 1.125rem; font-weight: 600; color: #1f2937; }
.sub { margin-top: 0.25rem; font-size: 0.875rem; color: #6b7280; }
.head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; padding: 1.25rem 1.25rem 1rem; border-bottom: 1px solid #f3f4f6; }
.header-block { padding-top: 0.85rem; padding-bottom: 0.5rem; }
.item-form-block { padding: 0.5rem 1.25rem; }
.form-row {
  display: flex;
  flex-wrap: nowrap;
  align-items: flex-end;
  gap: 0.35rem 0.4rem;
  width: 100%;
  overflow-x: auto;
  padding-bottom: 0.1rem;
}
.lbl { display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.7rem; font-weight: 500; color: #6b7280; min-width: 0; }
.form-row > .lbl {
  flex: 1 1 0;
  white-space: nowrap;
  min-width: 0;
}
.cut-category { flex: 1.6 1 0; min-width: 8rem; max-width: none; width: auto; }
.product-pick { flex: 2 1 0; min-width: 10rem; }
.form-row > .kind-toggle {
  flex: 0 0 auto;
  align-self: flex-end;
  height: 2.5rem;
  box-sizing: border-box;
  margin: 0;
}
.form-row > .kind-toggle .kind-btn {
  height: 100%;
  padding: 0 0.55rem;
  font-size: 0.75rem;
}
.cut-block-hint { margin-top: 0.45rem; font-size: 0.75rem; color: #475467; }
.product-pick { flex: 1 1 auto; min-width: 12rem; }
.product-stack { display: flex; flex-direction: column; justify-content: flex-end; align-items: stretch; gap: 0.45rem; min-width: 0; }
.stack-top { display: flex; align-items: flex-end; gap: 0.45rem 0.5rem; width: 100%; min-width: 0; }
.stack-bottom { display: flex; align-items: flex-end; gap: 0.5rem; width: 100%; }
.stack-bottom .form-add { margin-left: auto; }
.category-name { width: 12rem; min-width: 9rem; flex: 0 1 12rem; }
.product-name { width: 12rem; min-width: 12rem; flex: 0 0 auto; }
.stack-top .field-xs { flex: 0 1 4.5rem; width: auto; min-width: 3.5rem; }
.stack-top .field-sm { flex: 1 1 5rem; width: auto; min-width: 4.25rem; }
.stack-top .field-md { flex: 1 1 6.5rem; width: auto; min-width: 5.5rem; }
.field-xs { flex: 0.7 1 0; min-width: 3.25rem; width: auto; }
.field-sm { flex: 0.9 1 0; min-width: 4rem; width: auto; }
.field-md { flex: 1.2 1 0; min-width: 5.25rem; width: auto; }
.form-add { flex: 0 0 auto; display: flex; align-items: flex-end; margin-left: 0; }
.btn-outline-success {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  height: 2.5rem;
  width: 2.75rem;
  padding: 0;
  border-radius: 6px;
  border: 1px solid #12b76a;
  background: transparent;
  color: #12b76a;
  transition: background-color 0.15s ease, color 0.15s ease, border-color 0.15s ease;
}
.btn-outline-success:hover:not(:disabled) {
  background: #12b76a;
  color: #fff;
}
.btn-outline-success:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}
.add-cart-icon {
  position: relative;
  display: inline-flex;
  width: 1.35rem;
  height: 1.2rem;
}
.add-cart {
  width: 1.2rem;
  height: 1.2rem;
  stroke-width: 2;
}
.add-cart-badge {
  position: absolute;
  top: -0.2rem;
  right: -0.28rem;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 0.7rem;
  height: 0.7rem;
  border-radius: 9999px;
  background: currentColor;
  color: inherit;
}
.add-cart-plus {
  width: 0.55rem;
  height: 0.55rem;
  stroke-width: 3;
  color: #fff;
}
.btn-outline-success:hover:not(:disabled) .add-cart-badge {
  background: #fff;
}
.btn-outline-success:hover:not(:disabled) .add-cart-plus {
  color: #12b76a;
}
.dark .btn-outline-success {
  border-color: #32d583;
  color: #32d583;
}
.dark .btn-outline-success:hover:not(:disabled) {
  background: #12b76a;
  border-color: #12b76a;
  color: #fff;
}
.field-xs .field,
.field-sm .field,
.field-md .field { padding: 0 0.45rem; font-size: 0.8125rem; }
/* SearchableSelect (2.75rem) → form .field (2.5rem) bilan teng */
.form-row :deep(.field-btn) { height: 2.5rem; }
.form-row .btn { height: 2.5rem; }
.form-row .field { height: 2.5rem; }
.client-row { display: flex; align-items: flex-end; gap: 0.5rem; }
.client-row > :first-child { flex: 1; min-width: 0; }
.client-inline {
  display: flex;
  align-items: center;
  flex: 1 1 14rem;
  min-width: 12rem;
  max-width: 22rem;
  height: 2.5rem;
}
.client-inline > :first-child {
  flex: 1 1 auto;
  min-width: 0;
  width: 100%;
  height: 100%;
}
.client-inline :deep(.field-btn) {
  width: 100%;
  height: 100%;
}
.product-add {
  display: inline-flex;
  height: 1.25rem;
  width: 1.25rem;
  align-items: center;
  justify-content: center;
  border-radius: 9999px;
  border: 0;
  background: #eff4ff;
  color: #465fff;
  cursor: pointer;
  user-select: none;
}
.product-add-icon { width: 0.85rem; height: 0.85rem; stroke-width: 2.5; }
.product-add:hover { background: #465fff; color: #fff; }
.dark .product-add { background: rgba(70, 95, 255, 0.18); color: #8098ff; }
.dark .product-add:hover { background: #465fff; color: #fff; }
.client-debt-line { margin-top: 0.5rem; }
.client-debt {
  margin: 0;
  font-size: 0.8125rem;
  font-weight: 600;
  color: #dc2626;
}
.dark .client-debt { color: #f87171; }
.field { height: 2.5rem; width: 100%; border-radius: 0.5rem; border: 1px solid #d1d5db; background: #fff; padding: 0 0.75rem; font-size: 0.875rem; }
.field:disabled, .field[readonly] { background: #f9fafb; color: #374151; }
.btn { display: inline-flex; height: 2.5rem; align-items: center; border-radius: 0.5rem; background: #465fff; padding: 0 1.25rem; font-size: 0.875rem; font-weight: 500; color: #fff; white-space: nowrap; }
.btn:disabled { opacity: 0.55; cursor: not-allowed; }
.cut-compose { margin-top: 0.75rem; border: 1px solid #e4e7ec; border-radius: 0.75rem; padding: 0.85rem 1rem; background: #f8fafc; }
.cut-note { display: flex; flex-wrap: wrap; align-items: center; gap: 0.6rem; margin: 0 0 0.75rem; font-size: 0.8rem; color: #475467; }
.cut-step { margin: 0.65rem 0 0.4rem; font-size: 0.8rem; font-weight: 600; color: #344054; }
.cut-picks { display: flex; flex-direction: column; gap: 0.35rem; max-height: 14rem; overflow: auto; }
.cut-pick { display: flex; align-items: center; gap: 0.5rem; font-size: 0.85rem; color: #344054; }
.cut-pick em { margin-inline-start: auto; font-style: normal; font-size: 0.75rem; color: #667085; }
.cut-empty { font-size: 0.8rem; color: #667085; }
.cut-part { display: flex; flex-wrap: wrap; align-items: flex-end; gap: 0.45rem; margin-bottom: 0.5rem; }
.cut-part-title { margin: 0.35rem 0 0.2rem; font-size: 0.75rem; font-weight: 600; color: #3538cd; }
.cut-actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-top: 0.35rem; }
.cut-plain { height: 2rem; font-size: 0.75rem; }
.ghost { display: inline-flex; height: 2.5rem; align-items: center; border-radius: 0.5rem; border: 1px solid #d1d5db; padding: 0 0.75rem; font-size: 0.875rem; color: #374151; background: #fff; }
.ghost:disabled { opacity: 0.55; cursor: not-allowed; }
.danger { font-size: 0.8125rem; font-weight: 500; color: #dc2626; }
.th { padding: 0.75rem 1rem; text-align: left; font-size: 0.75rem; font-weight: 500; color: #6b7280; white-space: nowrap; }
.td { padding: 0.65rem 0.75rem; font-size: 0.875rem; color: #4b5563; vertical-align: middle; white-space: nowrap; }
.empty { padding: 2rem 1.25rem; text-align: center; font-size: 0.875rem; color: #6b7280; }
.err { border-radius: 0.5rem; border: 1px solid #fecaca; background: #fef2f2; padding: 0.75rem 1rem; font-size: 0.875rem; color: #dc2626; }
.warn { border-radius: 0.5rem; border: 1px solid #fde68a; background: #fffbeb; padding: 0.75rem 1rem; font-size: 0.875rem; color: #b45309; }
.dark .warn { border-color: rgba(245, 158, 11, 0.35); background: rgba(245, 158, 11, 0.1); color: #fbbf24; }
.items-locked { border-bottom: 1px solid #f3f4f6; padding: 1rem 1.25rem; font-size: 0.875rem; color: #b45309; }
.dark .items-locked { border-color: #1f2937; color: #fbbf24; }
.new-badge { margin-inline-start: 0.375rem; border-radius: 9999px; background: #ecfdf3; padding: 0.0625rem 0.5rem; font-size: 0.6875rem; font-weight: 600; color: #027a48; }
.dark .new-badge { background: rgba(18, 183, 106, 0.15); color: #6ce9a6; }
.row-check { width: 1rem; height: 1rem; accent-color: #465fff; }
.product-cell { display: flex; align-items: center; gap: 0.375rem; min-width: 14rem; }
.product-cell-layers { min-width: 0; width: max-content; }
.product-cell :deep(.field-btn) { height: 2.25rem; padding: 0 0.5rem; font-size: 0.8125rem; }
.product-cell.short :deep(.field-btn) { border-color: #dc2626; }
.icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 2rem;
  height: 2rem;
  border-radius: 0.5rem;
  border: 1px solid #fecaca;
  background: #fff;
  color: #dc2626;
}
.icon-btn:hover:not(:disabled) { background: #fef2f2; }
.icon-btn:disabled { opacity: 0.45; cursor: not-allowed; }
.cell-input { height: 2.25rem; width: 4.75rem; border-radius: 0.5rem; border: 1px solid #d1d5db; background: #fff; padding: 0 0.45rem; font-size: 0.8125rem; color: #374151; }
.cell-input-sum { width: 6.5rem; }
.cell-input:disabled { background: #f3f4f6; color: #6b7280; }
.cell-input:disabled { background: #f9fafb; cursor: not-allowed; }
.dark .cell-input { border-color: #374151; background: #111827; color: #e5e7eb; }
:global(html.dark) .icon-btn { background: #111827; border-color: #7f1d1d; }
:global(html.dark) .product-cell.short :deep(.field-btn) { border-color: #f87171; }
.row-picked { background: #f5f8ff; }
.dark .row-picked { background: rgb(70 95 255 / 8%); }
.copy-bar { display: flex; flex-wrap: wrap; align-items: center; justify-content: flex-end; gap: 0.75rem; padding: 0.75rem 1.25rem; border-top: 1px solid #f3f4f6; }
.copy-note { margin: 0; font-size: 0.75rem; font-weight: 600; color: #dc2626; }
.total-field { font-size: 1rem; font-weight: 600; }
.kind-toggle { display: inline-flex; flex-wrap: nowrap; align-items: flex-start; height: auto; border-radius: 0.5rem; border: 1px solid #d1d5db; background: #f9fafb; padding: 0.2rem; gap: 0.2rem; }
.kind-btn { display: inline-flex; align-items: center; gap: 0.35rem; height: 2.1rem; border-radius: 0.375rem; padding: 0 0.75rem; font-size: 0.8125rem; font-weight: 500; color: #6b7280; white-space: nowrap; transition: background 0.15s ease, color 0.15s ease; }
.kind-btn:hover:not(.active) { color: #374151; }
.kind-btn.active { background: #fff; color: #465fff; box-shadow: 0 1px 2px rgba(16, 24, 40, 0.1); }
.kind-badge { display: inline-flex; border-radius: 9999px; padding: 0.125rem 0.6rem; font-size: 0.75rem; font-weight: 500; white-space: nowrap; }
.kind-badge.product { background: #eef2ff; color: #465fff; }
.kind-badge.cut { background: #f4f3ff; color: #5925dc; }
.kind-badge.service { background: #fff7ed; color: #c2410c; }
.kind-badge.paket { background: #ecfdf3; color: #027a48; }
.meter-note { margin-top: 0.15rem; font-size: 0.75rem; font-weight: 600; color: #027a48; }
.formula-layers { white-space: pre-line; line-height: 1.35; }
.kind-badge.steklo { background: #eef4ff; color: #3538cd; }
.kind-badge.cut { background: #f2f4f7; color: #475467; }
.items-head,
.item-main,
.items-foot {
  display: grid;
  grid-template-columns: 3.75rem 7.5rem minmax(0, 1.8fr) 7.75rem 6.5rem 9.5rem 7.25rem 4.25rem 2.5rem;
  column-gap: 0.65rem;
  align-items: center;
}
.c-kind {
  display: flex;
  align-items: center;
  min-width: 0;
}
.items-head { padding: 0.55rem 0.75rem; font-size: 0.75rem; font-weight: 500; color: #667085; }
.item-card { border-bottom: 1px solid #f2f4f7; }
.item-main,
.items-foot { padding: 0.6rem 0.75rem; }
.items-foot { background: #f9fafb; font-weight: 600; color: #344054; }
.item-card.row-picked { background: #f5f8ff; }
.c-idx { display: inline-flex; align-items: center; gap: 0.35rem; }
.product-name { display: flex; align-items: center; gap: 0.35rem; min-width: 0; overflow: hidden; }
.product-name > span { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.kind-badge { flex-shrink: 0; }
.expand-btn { display: inline-flex; flex-shrink: 0; border: 0; background: transparent; padding: 0; color: #667085; }
.expand-btn :deep(svg.open) { transform: rotate(90deg); }
.size-pair,
.qty-pair { display: inline-flex; align-items: center; gap: 0.3rem; white-space: nowrap; }
.cell-input-size { width: 3.35rem; }
.cell-label { display: none; }
.item-detail { padding: 0.15rem 0.75rem 0.7rem 2.6rem; background: #f8fafc; }
.layer-row { display: flex; flex-wrap: wrap; align-items: center; gap: 0.65rem 1rem; padding: 0.28rem 0; font-size: 0.8125rem; color: #344054; }
.layer-name { min-width: 6.5rem; font-weight: 600; }
.meter-rate { display: inline-flex; align-items: center; gap: 0.35rem; color: #667085; font-size: 0.75rem; font-weight: 600; }
.c-menu { position: relative; z-index: 40; justify-self: end; }
.row-menu-pop { position: fixed; z-index: 80; min-width: 9rem; border: 1px solid #eaecf0; border-radius: 0.5rem; background: #fff; box-shadow: 0 8px 24px rgb(16 24 40 / 12%); padding: 0.25rem; transform: translateX(-100%); }
.row-menu-pop button { display: block; width: 100%; border: 0; background: transparent; border-radius: 0.375rem; padding: 0.45rem 0.6rem; text-align: left; font-size: 0.8125rem; color: #344054; }
.row-menu-pop button:hover:not(:disabled) { background: #f2f4f7; }
.row-menu-pop button.danger { color: #b42318; }
.row-menu-pop button:disabled { opacity: 0.45; }
.menu-backdrop { position: fixed; inset: 0; z-index: 30; background: transparent; }
:global(html.dark) .items-foot { background: rgb(255 255 255 / 3%); color: #e5e7eb; }
:global(html.dark) .item-card { border-bottom-color: #1f2937; }
:global(html.dark) .item-detail { background: rgb(255 255 255 / 3%); }
:global(html.dark) .kind-badge.steklo { background: rgb(70 95 255 / 18%); color: #a5b4fc; }
:global(html.dark) .kind-badge.cut { background: rgb(255 255 255 / 8%); color: #d0d5dd; }
:global(html.dark) .row-menu-pop { border-color: #344054; background: #111827; }
:global(html.dark) .row-menu-pop button { color: #e5e7eb; }
:global(html.dark) .row-menu-pop button:hover:not(:disabled) { background: #1f2937; }
@media (max-width: 767px) {
  .items-head { display: none; }
  .items-board { display: flex; flex-direction: column; gap: 0.65rem; padding: 0.75rem; }
  .item-card { border: 1px solid #eaecf0; border-radius: 0.75rem; }
  .item-main {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 0.55rem 0.75rem;
  }
  .c-idx { order: 1; }
  .c-kind { order: 2; }
  .c-product { order: 3; flex: 1 1 8rem; }
  .c-menu { order: 4; }
  .c-size,
  .c-qty,
  .c-weight { order: 5; flex: 1 1 5.5rem; }
  .c-area { order: 6; flex: 1 1 9rem; }
  .c-sum { order: 7; flex: 1 1 7rem; }
  .cell-label { display: block; margin-bottom: 0.15rem; font-size: 0.6875rem; font-weight: 600; color: #667085; }
  .items-foot {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 0.45rem 0.75rem;
    border: 1px solid #eaecf0;
    border-radius: 0.75rem;
  }
  .items-foot .c-product { grid-column: 1 / -1; }
  .item-detail { padding-left: 0.75rem; }
}
.formula-bit { display: inline-flex; align-items: center; gap: 0.35rem; font-size: 0.75rem; font-weight: 600; color: #027a48; }
.package-size { display: flex; flex-wrap: wrap; align-items: center; gap: 0.4rem; margin-top: 0.35rem; }
.package-category { flex: 1 1 16rem; width: 16rem; min-width: 14rem; max-width: 18rem; }
.package-size .field { width: 6.5rem; }
.package-size-actions { display: flex; flex-wrap: wrap; gap: 0.5rem; margin-top: 0.45rem; }
.package-paste { min-height: 4.5rem; margin-top: 0.45rem; }
.cut-nest { display: flex; flex-direction: column; align-items: stretch; gap: 0.25rem; }
.paket-nest { display: flex; flex-direction: column; gap: 0.2rem; }
.paket-btn {
  height: 1.45rem;
  border-radius: 0.3rem;
  border: 1px solid #d1d5db;
  background: #fff;
  padding: 0 0.45rem;
  font-size: 0.68rem;
  font-weight: 600;
  line-height: 1;
  color: #475467;
  white-space: nowrap;
}
.paket-btn.active { border-color: #6ce9a6; background: #ecfdf3; color: #027a48; }
:global(html.dark .cut-compose) { border-color: #374151; background: rgb(255 255 255 / 3%); }
:global(html.dark .cut-note),
:global(html.dark .cut-pick),
:global(html.dark .cut-step) { color: #d0d5dd; }
:global(html.dark .cut-pick em),
:global(html.dark .cut-empty) { color: #98a2b3; }
:global(html.dark .kind-toggle) { border-color: #374151; background: #111827; }
:global(html.dark .kind-btn.active) { background: #1f2937; color: #a5b4fc; }
:global(html.dark .kind-badge.product) { background: rgba(70, 95, 255, 0.15); color: #a5b4fc; }
:global(html.dark .kind-badge.cut) { background: rgb(255 255 255 / 8%); color: #d0d5dd; }
:global(html.dark .kind-badge.service) { background: rgba(249, 115, 22, 0.15); color: #fdba74; }
:global(html.dark .kind-badge.paket) { background: rgba(18, 183, 106, 0.15); color: #6ce9a6; }
:global(html.dark .meter-note),
:global(html.dark .formula-bit) { color: #6ce9a6; }
:global(html.dark .paket-btn) { border-color: #374151; background: #111827; color: #d0d5dd; }
:global(html.dark .paket-btn.active) { border-color: #12b76a; background: rgba(18, 183, 106, 0.15); color: #6ce9a6; }
.total-row { display: flex; align-items: stretch; gap: 0.5rem; }
.total-row > .field { flex: 1; min-width: 0; }
.pull-total-btn { display: inline-flex; height: 2.5rem; width: 2.5rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 0.5rem; border: 1px solid #c7d2fe; background: #eef2ff; color: #465fff; transition: background 0.15s ease; }
.pull-total-btn:hover:not(:disabled) { background: #e0e7ff; }
.pull-total-btn:disabled { opacity: 0.45; cursor: not-allowed; }
:global(html.dark .pull-total-btn) { border-color: rgba(70, 95, 255, 0.4); background: rgba(70, 95, 255, 0.15); color: #a5b4fc; }
.total-hint { font-size: 0.75rem; color: #6b7280; }
.textarea-field { height: auto; min-height: 4rem; padding: 0.6rem 0.75rem; resize: vertical; line-height: 1.4; }
.delivery-toggle { width: 100%; min-width: 0; height: 2.5rem; box-sizing: border-box; padding: 0.2rem; align-items: stretch; }
.delivery-toggle .type-btn {
  height: 100%;
  min-height: 0;
  padding: 0 0.5rem;
  font-size: 0.75rem;
  line-height: 1.15;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  text-align: center;
}
.details-grid .total-field { height: 2.5rem; font-size: 0.875rem; }
.details-grid .pull-total-btn { height: 2.5rem; width: 2.5rem; }
.details-grid .total-row { align-items: center; }
.type-row { display: flex; flex-wrap: wrap; align-items: center; gap: 0.75rem 1rem; }
.type-row-main {
  flex-wrap: nowrap;
  justify-content: flex-start;
  align-items: center;
  gap: 0.5rem 0.65rem;
  height: 2.5rem;
}
.type-row-main > * {
  height: 2.5rem;
  margin: 0;
  align-self: center;
}
.type-row-main .type-toggle {
  flex: 0 1 auto;
  min-width: 0;
  width: auto;
  height: 2.5rem;
  box-sizing: border-box;
  padding: 0.15rem;
}
.type-row-main .cur-toggle { min-width: 0; }
.type-row-main .cur-icons {
  width: auto;
  min-width: 0;
  flex: 0 0 auto;
}
.type-row-main .type-btn {
  padding: 0 0.7rem;
  font-size: 0.8125rem;
  gap: 0.35rem;
  height: 100%;
  min-height: 0;
}
.type-row-main .cur-icon-btn {
  width: 2.2rem;
  min-width: 2.2rem;
  padding: 0;
}
.type-toggle { display: inline-grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0.25rem; border-radius: 0.75rem; background: #f2f4f7; padding: 0.25rem; min-width: min(100%, 16rem); }
.type-btn { display: inline-flex; height: 2.5rem; align-items: center; justify-content: center; gap: 0.5rem; border-radius: 0.5rem; padding: 0 1.25rem; font-size: 0.875rem; font-weight: 600; color: #667085; white-space: nowrap; transition: background-color 0.15s, color 0.15s, box-shadow 0.15s; }
.type-btn:hover:not(:disabled):not(.active) { color: #344054; background: rgb(255 255 255 / 60%); }
.type-btn.active { background: #fff; color: #465fff; box-shadow: 0 1px 3px rgba(16, 24, 40, 0.12); }
.type-btn.wholesale.active { background: #12b76a; color: #fff; }
.type-btn:disabled { cursor: not-allowed; }
.type-btn:disabled:not(.active) { opacity: 0.5; }
.cur-toggle { min-width: min(100%, 16rem); }
.seller-inline { display: flex; align-items: center; gap: 0.5rem; flex: 1 1 18rem; min-width: min(100%, 16rem); margin: 0; font-size: 0.8125rem; font-weight: 600; color: #344054; }
.seller-inline .field { flex: 1; min-width: 0; }
.seller-compact {
  flex: 0 0 14rem !important;
  width: 14rem;
  min-width: 14rem;
  max-width: 14rem;
  margin-left: auto;
}
.type-empty { margin-top: 1.25rem; display: flex; align-items: center; gap: 0.75rem; border-radius: 0.75rem; border: 1px dashed #d0d5dd; background: #f9fafb; padding: 1rem 1.25rem; font-size: 0.875rem; color: #667085; }
.type-empty-icon { display: flex; height: 2.25rem; width: 2.25rem; flex-shrink: 0; align-items: center; justify-content: center; border-radius: 9999px; background: #fff; color: #98a2b3; box-shadow: 0 1px 2px rgba(16, 24, 40, 0.06); }
.dark .type-toggle { background: rgb(255 255 255 / 5%); }
.dark .type-btn { color: #98a2b3; }
.dark .type-btn:hover:not(:disabled):not(.active) { color: #e4e7ec; background: rgb(255 255 255 / 5%); }
.dark .type-btn.active { background: #1d2939; color: #9cb0ff; }
.dark .type-btn.wholesale.active { background: #12b76a; color: #fff; }
.dark .seller-inline { color: #e4e7ec; }
.dark .type-empty { border-color: #344054; background: rgb(255 255 255 / 2%); color: #98a2b3; }
.dark .type-empty-icon { background: rgb(255 255 255 / 5%); color: #98a2b3; }
.details-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 1rem; }
.details-grid > * { min-width: 0; }
.details-grid .span-2 { grid-column: span 2 / span 2; }
.details-grid .field { height: 2.5rem; }
.details-grid :deep(.field-btn) { height: 2.5rem; }
.warehouse-compact {
  display: flex;
  align-items: center;
  flex: 0 0 auto;
  width: auto;
  max-width: min(100%, 28rem);
  margin: 0;
}
.warehouse-compact .field {
  max-width: 100%;
  min-width: 0;
  height: 2.5rem;
  padding-inline: 0.65rem 1.75rem;
}
.date-compact {
  display: flex;
  align-items: center;
  flex: 0 0 auto;
  width: 9.75rem;
  min-width: 9.75rem;
  margin: 0;
}
.type-row-main .warehouse-compact .field,
.type-row-main .date-compact :deep(.date-field),
.type-row-main .date-compact :deep(.field),
.type-row-main .seller-compact .field {
  height: 2.5rem;
  width: 100%;
  box-sizing: border-box;
}
.type-row-main .client-inline :deep(.field-btn) {
  height: 2.5rem;
  width: 100%;
  box-sizing: border-box;
}
.type-row-main .seller-compact {
  margin-left: 0;
  order: 0;
  display: flex;
  align-items: center;
}
.type-row-main .due-inline {
  flex-shrink: 0;
}
@media (max-width: 1280px) {
  .type-row-main { flex-wrap: wrap; height: auto; min-height: 2.5rem; }
}
@media (max-width: 1100px) {
  .type-row-main { flex-wrap: wrap; height: auto; min-height: 2.5rem; }
}
.details-notes { margin-top: 0.5rem; display: flex; flex-wrap: wrap; gap: 0.25rem 1.5rem; }
.reveal-enter-active { transition: opacity 0.2s ease, transform 0.2s ease; }
.reveal-enter-from { opacity: 0; transform: translateY(-0.375rem); }
@media (max-width: 1024px) {
  .details-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 640px) {
  .details-grid { grid-template-columns: 1fr; }
  .details-grid .span-2 { grid-column: auto; }
  .type-toggle, .warehouse-compact, .date-compact, .client-inline { width: 100%; max-width: none; min-width: 0; }
  .type-row-main .client-inline { max-width: none; }
  .type-row-main .seller-compact {
    width: 100%;
    min-width: 0;
    max-width: none;
    flex: 1 1 100% !important;
    margin-left: 0;
  }
}
.btn.wholesale-btn { background: #12b76a; }
.btn.wholesale-btn:hover:not(:disabled) { background: #039855; }
.save-part { font-weight: 600; color: #374151; }
.dark .save-part { color: rgba(255, 255, 255, 0.8); }
.stock-hint { margin-top: 0.5rem; font-size: 0.75rem; color: #6b7280; }
.stock-chip { margin-top: 0.75rem; display: inline-flex; align-items: center; gap: 0.5rem; border-radius: 0.5rem; border: 1px solid #a7f3d0; background: #ecfdf5; padding: 0.375rem 0.75rem; font-size: 0.875rem; font-weight: 500; color: #047857; }
.stock-chip.empty { border-color: #fecaca; background: #fef2f2; color: #dc2626; }
.dark .stock-chip { border-color: rgba(16, 185, 129, 0.3); background: rgba(16, 185, 129, 0.1); color: #34d399; }
.dark .stock-chip.empty { border-color: rgba(239, 68, 68, 0.3); background: rgba(239, 68, 68, 0.1); color: #f87171; }
.cur-hint { flex: 1 1 16rem; align-self: center; font-size: 0.75rem; color: #6b7280; }
.link-btn { font-weight: 500; color: #465fff; text-decoration: underline; }
.rate-manual { border-color: #f59e0b; }
.dark .cur-hint { color: #9ca3af; }
.save-bar { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.75rem; }
.save-info { display: flex; align-items: baseline; gap: 0.5rem; font-size: 0.875rem; }
.save-label { color: #6b7280; }
.save-total { font-size: 1.125rem; font-weight: 700; color: #1f2937; }
.save-warn { font-size: 0.8125rem; color: #b45309; }
.danger:disabled { opacity: 0.5; cursor: not-allowed; }
.dark .total-hint, .dark .stock-hint, .dark .save-label { color: #9ca3af; }
.dark .save-total { color: rgba(255, 255, 255, 0.92); }
.dark .save-warn { color: #fbbf24; }
.overlay { position: fixed; inset: 0; z-index: 100100; display: flex; align-items: center; justify-content: center; background: rgba(0,0,0,.4); padding: 1rem; }
.modal { width: 100%; max-width: 28rem; border-radius: 1rem; background: #fff; padding: 1.25rem; }
@media (max-width: 1024px) {
  .form-row {
    flex-wrap: nowrap;
    overflow-x: auto;
    -webkit-overflow-scrolling: touch;
  }
  .product-pick { flex: 1 1 10rem; min-width: 8rem; }
  .form-add { margin-left: auto; }
}
@media (max-width: 640px) {
  .form-row {
    flex-wrap: wrap;
  }
  .form-row > .kind-toggle { width: 100%; }
  .form-row > .lbl {
    flex: 1 1 calc(50% - 0.4rem);
    width: auto;
    min-width: 6rem;
    max-width: none;
  }
  .form-row > .form-add {
    flex: 0 0 auto;
    margin-left: auto;
  }
  .cut-category { flex: 1 1 100%; max-width: none; width: auto; }
  .client-row { flex-direction: column; }
}
</style>
