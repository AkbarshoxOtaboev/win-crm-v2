package uz.script.wincrm.steklopaket;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Shatlanka chizmasi hisobi. Chiziq joyi va uchlari 0..1 ulushda (eni yoki bo'yiga nisbatan),
 * shuning uchun paket o'lchami o'zgarsa chizma o'zi moslashadi.
 * Kesishuv — krestovina, chiziq boshqasiga tegib to'xtasa — T-ulagich, ramkaga tegsa — ramka uchi.
 * Ulagich bor joyda ikkala tayoq ham kesiladi.
 */
public final class ShatlankaMath {

    private static final double EPS = 1e-6;

    private ShatlankaMath() {
    }

    public enum Ends { CONNECTOR, SCREW }

    public record Line(boolean vertical, double at, double from, double to) {
    }

    public record Variant(int count, Ends ends, List<Line> lines) {
    }

    /** parts — qo'lda o'zgartirilgan ulagich soni: CROSS, TEE, END, SCREW. */
    public record Drawing(Long profileId, List<Variant> variants, Map<String, BigDecimal> parts) {
    }

    public record Result(BigDecimal meters, int cross, int tee, int connectorEnds, int screwEnds, List<Integer> piecesMm) {
    }

    public static int pieces(Drawing drawing) {
        return drawing.variants().stream().mapToInt(Variant::count).sum();
    }

    public static Result calculate(Drawing drawing, int widthMm, int heightMm, int deductMm) {
        double totalMm = 0;
        int cross = 0;
        int tee = 0;
        int connectorEnds = 0;
        int screwEnds = 0;
        List<Integer> pieces = new ArrayList<>();
        for (Variant variant : drawing.variants()) {
            List<Line> lines = variant.lines();
            List<List<Double>> splits = new ArrayList<>();
            lines.forEach(line -> splits.add(new ArrayList<>()));
            int variantCross = 0;
            int variantTee = 0;
            int frameEnds = 0;
            for (int i = 0; i < lines.size(); i++) {
                Line v = lines.get(i);
                if (!v.vertical()) {
                    continue;
                }
                for (int j = 0; j < lines.size(); j++) {
                    Line h = lines.get(j);
                    if (h.vertical()) {
                        continue;
                    }
                    double x = v.at();
                    double y = h.at();
                    if (y < v.from() - EPS || y > v.to() + EPS || x < h.from() - EPS || x > h.to() + EPS) {
                        continue;
                    }
                    boolean vInside = y > v.from() + EPS && y < v.to() - EPS;
                    boolean hInside = x > h.from() + EPS && x < h.to() - EPS;
                    if (vInside && hInside) {
                        variantCross++;
                    } else {
                        variantTee++;
                    }
                    if (vInside) {
                        splits.get(i).add(y);
                    }
                    if (hInside) {
                        splits.get(j).add(x);
                    }
                }
            }
            List<Integer> variantPieces = new ArrayList<>();
            double variantMm = 0;
            for (int i = 0; i < lines.size(); i++) {
                Line line = lines.get(i);
                int span = line.vertical() ? heightMm : widthMm;
                variantMm += (line.to() - line.from()) * span;
                if (line.from() <= EPS) {
                    frameEnds++;
                }
                if (line.to() >= 1 - EPS) {
                    frameEnds++;
                }
                List<Double> points = new ArrayList<>(splits.get(i));
                points.add(line.from());
                points.add(line.to());
                points.sort(Double::compare);
                for (int k = 0; k + 1 < points.size(); k++) {
                    long mm = Math.round((points.get(k + 1) - points.get(k)) * span) - 2L * deductMm;
                    if (mm > 0) {
                        variantPieces.add((int) mm);
                    }
                }
            }
            int count = variant.count();
            totalMm += variantMm * count;
            cross += variantCross * count;
            tee += variantTee * count;
            if (variant.ends() == Ends.SCREW) {
                screwEnds += frameEnds * count;
            } else {
                connectorEnds += frameEnds * count;
            }
            for (int c = 0; c < count; c++) {
                pieces.addAll(variantPieces);
            }
        }
        BigDecimal meters = BigDecimal.valueOf(totalMm).divide(BigDecimal.valueOf(1000), 4, RoundingMode.HALF_UP);
        return new Result(meters, cross, tee, connectorEnds, screwEnds, pieces);
    }

    /** Chiziqlarni 0..1 oralig'iga keltiradi, noto'g'ri chizmani rad etadi. */
    public static Drawing normalize(Drawing drawing) {
        if (drawing == null || drawing.profileId() == null) {
            throw new IllegalArgumentException("Shatlanka profili tanlanmagan");
        }
        if (drawing.variants() == null || drawing.variants().isEmpty()) {
            throw new IllegalArgumentException("Kamida bitta variant kerak");
        }
        List<Variant> variants = new ArrayList<>();
        for (Variant variant : drawing.variants()) {
            if (variant.count() < 1) {
                throw new IllegalArgumentException("Variant soni kamida 1 bo'lishi kerak");
            }
            List<Line> lines = new ArrayList<>();
            for (Line line : variant.lines() != null ? variant.lines() : List.<Line>of()) {
                double at = line.at();
                double from = clamp(Math.min(line.from(), line.to()));
                double to = clamp(Math.max(line.from(), line.to()));
                if (at <= EPS || at >= 1 - EPS || to - from <= EPS) {
                    continue;
                }
                lines.add(new Line(line.vertical(), at, from, to));
            }
            variants.add(new Variant(variant.count(), variant.ends() != null ? variant.ends() : Ends.CONNECTOR, lines));
        }
        return new Drawing(drawing.profileId(), variants, drawing.parts() != null ? drawing.parts() : Map.of());
    }

    private static double clamp(double value) {
        return Math.max(0, Math.min(1, value));
    }
}
