/** Steklo paket metri (TZ): 2 × (eni + bo‘yi) × dona / 100. O‘lchamlar sm. Qavatga bo‘linmaydi. */
export const GLASS_WORKER_METER_RATE = 2000
export const DEFAULT_SPACER_MM = 16
export const DEFAULT_SEALANT_MM = 5

export function isGlassPackage(layers?: number | null): boolean {
  return layers === 2 || layers === 3
}

export function glassPackageMeters(width: number, height: number, pieces: number, layers: number): number {
  if (!isGlassPackage(layers) || !(width > 0) || !(height > 0) || !(pieces > 0)) return 0
  return (2 * (width + height) * pieces) / 100
}

/** Summa = kv.m × kv.m narxi. */
export function glassLineAmount(count: number, price: number): number {
  return count * price
}

/** Vazn = kv.m × qavat × qalinlik(mm) × 2.5. Qalinlik bo‘lmasa, kv.m × qavat × 1 m² vazni. */
export function glassPackageWeight(
  kvm: number,
  layers: number,
  thicknessMm?: number | null,
  weightPerSqm?: number | null,
): number | null {
  if (!isGlassPackage(layers) || !(kvm > 0)) return null
  const thickness = Number(thicknessMm || 0)
  if (thickness > 0) return Math.round(kvm * layers * thickness * 2.5 * 100) / 100
  const per = Number(weightPerSqm || 0)
  if (!(per > 0)) return null
  return Math.round(kvm * layers * per * 100) / 100
}

function thicknessText(thickness: number): string {
  const rounded = Math.round(thickness * 10) / 10
  return Number.isInteger(rounded) ? String(rounded) : String(rounded)
}

/** Bir xil oyna, bir xil ramka: 4–16–4 yoki 4–10–4–10–4. */
export function glassFormula(thickness: number, layers: number, spacerMm: number): string {
  if (!isGlassPackage(layers) || !(thickness > 0) || !(spacerMm > 0)) return ''
  const pane = thicknessText(thickness)
  const gap = String(Math.round(spacerMm))
  const parts = [pane]
  for (let chamber = 1; chamber < layers; chamber += 1) parts.push(gap, pane)
  return parts.join('–')
}

/** Paket qalinligi = oyna qalinliklari + ramka kengliklari. */
export function packageThicknessMm(thickness: number, layers: number, spacerMm: number): number {
  if (!isGlassPackage(layers) || !(thickness > 0) || !(spacerMm > 0)) return 0
  return thickness * layers + spacerMm * (layers - 1)
}

/** Ramka uzunligi, m. k = 0. Har kamera: 2 × (eni + bo‘yi − 4a) / 1000 × dona. */
export function frameLengthMeters(
  widthCm: number,
  heightCm: number,
  pieces: number,
  layers: number,
  sealantMm: number,
): number {
  if (!isGlassPackage(layers) || !(widthCm > 0) || !(heightCm > 0) || !(pieces > 0) || !(sealantMm >= 0)) return 0
  const frameW = widthCm * 10 - 2 * sealantMm
  const frameH = heightCm * 10 - 2 * sealantMm
  if (frameW <= 0 || frameH <= 0) return 0
  return (2 * (frameW + frameH) / 1000) * (layers - 1) * pieces
}
