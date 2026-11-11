import { calculateCutting, suggestCuttingOptimize, type SheetUse } from '@/api/cutting'
import { buildBoards, freeRects, totalUsage, type PlanSource } from './manualCut'

export interface PlanRequest {
  kerfMm: number
  minRemnantWidthCm: number
  minRemnantHeightCm: number
  source: 'REMNANT' | 'SHEET' | 'SHEET_FIRST' | 'MIXED'
  allowRotate: boolean
  maxScrapPercent: number
  wasteWidthCm: number | null
  wasteHeightCm: number | null
}

export interface PlanSummary {
  sheets: number
  remnants: number
  /** m² */
  area: number
  /** m² */
  scrap: number
  scrapPct: number
  usage: number
  unplaced: number
}

/** Rejani saqlamasdan hisoblaydi: sahifadagi kesish kartasi bilan bir xil yo‘l. */
export async function summarizePlan(orderId: number, req: PlanRequest): Promise<PlanSummary> {
  const res = await suggestCuttingOptimize(orderId, {
    kerfMm: req.kerfMm,
    minRemnantCm: req.minRemnantWidthCm,
    minRemnantWidthCm: req.minRemnantWidthCm,
    minRemnantHeightCm: req.minRemnantHeightCm,
    source: req.source,
    allowRotate: req.allowRotate,
    maxScrapPercent: req.maxScrapPercent,
    wasteWidthCm: req.wasteWidthCm ?? undefined,
    wasteHeightCm: req.wasteHeightCm ?? undefined,
  })
  const plan = res.data
  const jobs: Promise<PlanSource>[] = []
  let missing = 0
  for (const line of plan?.lines || []) {
    const rotatable = line.allowRotate !== false
    const known = (goodsId: number) => line.candidates?.find((c) => c.goodsId === goodsId)
    const uses: SheetUse[] = line.sheetUses?.length
      ? line.sheetUses
      : [{ goodsId: line.goodsId, goodsName: line.goodsName, quantity: line.sheetQuantity ?? line.count }]
    const sources = [
      ...uses.map((use) => ({
        kind: 'sheet' as const,
        goodsId: use.goodsId,
        w: Number(use.width ?? known(use.goodsId)?.width),
        h: Number(use.height ?? known(use.goodsId)?.height),
        qty: Number(use.quantity) || 0,
      })),
      ...(line.picks || []).map((pick) => {
        const planned = Boolean(pick.planned) || !pick.remnantId
        const live = planned ? undefined : plan?.remnants?.find((r) => r.id === pick.remnantId)
        return {
          kind: planned ? ('planned' as const) : ('stock' as const),
          goodsId: Number(pick.goodsId || line.goodsId),
          w: Number(live?.width ?? pick.width),
          h: Number(live?.height ?? pick.height),
          qty: Number(pick.quantity) || 0,
        }
      }),
    ]
    let covered = 0
    for (const src of sources) {
      if (src.qty < 1 || !src.w || !src.h) continue
      covered += src.qty
      jobs.push(
        calculateCutting({
          goodsId: src.goodsId,
          sheetWidth: src.w,
          sheetHeight: src.h,
          pieceWidth: Number(line.width),
          pieceHeight: Number(line.height),
          quantity: src.qty,
          kerfMm: req.kerfMm,
          allowRotate: rotatable,
          minRemnantWidthCm: req.minRemnantWidthCm,
          minRemnantHeightCm: req.minRemnantHeightCm,
          maxScrapPercent: req.maxScrapPercent,
          wasteWidthCm: req.wasteWidthCm ?? undefined,
          wasteHeightCm: req.wasteHeightCm ?? undefined,
        }).then((r) => ({ itemId: line.itemId, kind: src.kind, goodsId: src.goodsId, name: '', rotatable, result: r.data })),
      )
    }
    missing += Math.max(0, (Number(line.count) || 0) - covered)
  }
  const layout = buildBoards(await Promise.all(jobs), req.kerfMm / 10)
  const out: PlanSummary = { sheets: 0, remnants: 0, area: 0, scrap: 0, scrapPct: 0, usage: 0, unplaced: missing + layout.unplaced.length }
  for (const board of layout.boards) {
    if (!board.parts.length) continue
    if (board.kind === 'sheet') out.sheets += 1
    else out.remnants += 1
    out.area += (board.w * board.h) / 10_000
    for (const free of freeRects(board, req.minRemnantWidthCm, req.minRemnantHeightCm)) {
      if (!free.useful) out.scrap += (free.w * free.h) / 10_000
    }
  }
  out.usage = totalUsage(layout.boards)
  out.scrapPct = out.area > 0 ? (out.scrap / out.area) * 100 : 0
  return out
}
