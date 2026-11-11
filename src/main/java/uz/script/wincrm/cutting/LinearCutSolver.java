package uz.script.wincrm.cutting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Chiziqli (1D) kesish: kesmalarni har xil uzunlikdagi tayoqlarga (3 / 6 / 7 / 12 m) joylash.
 * Har bir tayoq uzunligi uchun best-fit-decreasing qilinadi, so'ng har tayoq sig'adigan eng qisqa
 * uzunlikka tushiriladi. Jami tayoq uzunligi eng kam bo'lgan reja tanlanadi.
 */
public final class LinearCutSolver {

    private LinearCutSolver() {
    }

    public record Piece(int lengthMm, int itemNo) {
    }

    public record Stock(Long goodsId, String name, int lengthMm) {
    }

    /** usedMm — kesmalar va ular orasidagi arra izi. */
    public record Bar(Stock stock, List<Piece> cuts, int usedMm) {
        public int restMm() {
            return stock.lengthMm() - usedMm;
        }
    }

    public record Plan(List<Bar> bars, List<Piece> unplaced) {
        public long stockMm() {
            return bars.stream().mapToLong(bar -> bar.stock().lengthMm()).sum();
        }
    }

    public static Plan solve(List<Piece> pieces, List<Stock> stocks, int kerfMm) {
        List<Stock> sorted = stocks.stream()
                .filter(stock -> stock.lengthMm() > 0)
                .sorted(Comparator.comparingInt(Stock::lengthMm))
                .toList();
        if (sorted.isEmpty()) {
            return new Plan(List.of(), List.copyOf(pieces));
        }
        int longest = sorted.get(sorted.size() - 1).lengthMm();
        List<Piece> fit = new ArrayList<>();
        List<Piece> unplaced = new ArrayList<>();
        for (Piece piece : pieces) {
            (piece.lengthMm() > 0 && piece.lengthMm() <= longest ? fit : unplaced).add(piece);
        }
        fit.sort(Comparator.comparingInt(Piece::lengthMm).reversed());
        Plan best = null;
        for (Stock capacity : sorted) {
            if (!fit.isEmpty() && capacity.lengthMm() < fit.get(0).lengthMm()) {
                continue;
            }
            List<Bar> bars = pack(fit, capacity.lengthMm(), Math.max(kerfMm, 0)).stream()
                    .map(bar -> new Bar(shortestFitting(sorted, bar.usedMm()), bar.cuts(), bar.usedMm()))
                    .toList();
            Plan plan = new Plan(bars, unplaced);
            if (best == null || plan.stockMm() < best.stockMm()
                    || (plan.stockMm() == best.stockMm() && plan.bars().size() < best.bars().size())) {
                best = plan;
            }
        }
        return best;
    }

    private static List<Bar> pack(List<Piece> pieces, int capacity, int kerfMm) {
        List<List<Piece>> cuts = new ArrayList<>();
        List<Integer> used = new ArrayList<>();
        for (Piece piece : pieces) {
            int target = -1;
            int targetRest = Integer.MAX_VALUE;
            for (int i = 0; i < cuts.size(); i++) {
                int rest = capacity - used.get(i) - kerfMm - piece.lengthMm();
                if (rest >= 0 && rest < targetRest) {
                    target = i;
                    targetRest = rest;
                }
            }
            if (target < 0) {
                cuts.add(new ArrayList<>(List.of(piece)));
                used.add(piece.lengthMm());
            } else {
                cuts.get(target).add(piece);
                used.set(target, used.get(target) + kerfMm + piece.lengthMm());
            }
        }
        List<Bar> bars = new ArrayList<>();
        for (int i = 0; i < cuts.size(); i++) {
            bars.add(new Bar(null, cuts.get(i), used.get(i)));
        }
        return bars;
    }

    private static Stock shortestFitting(List<Stock> sorted, int usedMm) {
        for (Stock stock : sorted) {
            if (stock.lengthMm() >= usedMm) {
                return stock;
            }
        }
        return sorted.get(sorted.size() - 1);
    }
}
