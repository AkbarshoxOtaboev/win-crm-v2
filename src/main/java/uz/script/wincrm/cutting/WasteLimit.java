package uz.script.wincrm.cutting;

import uz.script.wincrm.cutting.response.CuttingResultResponse.Remnant;

import java.math.BigDecimal;
import java.util.List;

/**
 * Chiqindi foizi va qo'lda kiritilgan chiqindi chegarasi (en × bo'y).
 * En=10: listdagi chiqindi tasmasining eni (qalinligi) 10 sm dan oshmasin.
 * Bo'y=15: gorizontal chiqindi tasmasining bo'yi 15 sm dan oshmasin.
 * Bitta tomon berilsa — har qanday chiqindi tasmasining ingichka tomoni shu chegaradan oshmasin.
 */
final class WasteLimit {

    private WasteLimit() {
    }

    static boolean active(BigDecimal maxScrapPercent, BigDecimal wasteWidthCm, BigDecimal wasteHeightCm) {
        return maxScrapPercent != null || positive(wasteWidthCm) || positive(wasteHeightCm);
    }

    static boolean accepts(
            BigDecimal scrapPercent,
            List<Remnant> remnants,
            BigDecimal maxScrapPercent,
            BigDecimal wasteWidthCm,
            BigDecimal wasteHeightCm
    ) {
        if (maxScrapPercent != null && scrapPercent != null && scrapPercent.compareTo(maxScrapPercent) > 0) {
            return false;
        }
        if (!positive(wasteWidthCm) && !positive(wasteHeightCm)) {
            return true;
        }
        if (remnants == null) {
            return true;
        }
        for (Remnant remnant : remnants) {
            if (remnant.isUseful() || remnant.getWidth() == null || remnant.getHeight() == null) {
                continue;
            }
            if (forbidden(remnant.getWidth(), remnant.getHeight(), wasteWidthCm, wasteHeightCm)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Chiqindi tasmasi qalinligi belgilangan en/bo'ydan katta bo'lsa — yaroqsiz (reja rad).
     */
    static boolean forbidden(BigDecimal width, BigDecimal height, BigDecimal wasteWidthCm, BigDecimal wasteHeightCm) {
        boolean hasW = positive(wasteWidthCm);
        boolean hasH = positive(wasteHeightCm);
        if (!hasW && !hasH) {
            return false;
        }

        if (hasW && hasH) {
            // Vertikal tasma (en ≤ bo'y): qalinlik = en → en chegarasi
            // Gorizontal tasma (bo'y < en): qalinlik = bo'y → bo'y chegarasi
            if (width.compareTo(height) <= 0) {
                return width.compareTo(wasteWidthCm) > 0;
            }
            return height.compareTo(wasteHeightCm) > 0;
        }

        BigDecimal thin = width.min(height);
        BigDecimal limit = hasW ? wasteWidthCm : wasteHeightCm;
        return thin.compareTo(limit) > 0;
    }

    private static boolean positive(BigDecimal value) {
        return value != null && value.signum() > 0;
    }
}
