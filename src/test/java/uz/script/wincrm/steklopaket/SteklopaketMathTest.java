package uz.script.wincrm.steklopaket;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SteklopaketMathTest {

    private static SteklopaketMath.Layer glass(String mm, String kvmPrice) {
        return new SteklopaketMath.Layer(
                SteklopaketLayerType.GLASS, new BigDecimal(mm), new BigDecimal(kvmPrice),
                null, null, null, null, BigDecimal.ZERO);
    }

    private static SteklopaketMath.Layer chita(String tariff) {
        return new SteklopaketMath.Layer(
                SteklopaketLayerType.CHITA, null, null, new BigDecimal(tariff),
                new BigDecimal("5"), new BigDecimal("100"), new BigDecimal("30"), BigDecimal.ZERO);
    }

    @Test
    void ordinaryClientTwoPaneUsesChita12Tariff() {
        SteklopaketMath.Result result = SteklopaketMath.price(
                new BigDecimal("120"), new BigDecimal("40"), new BigDecimal("10"),
                List.of(glass("4", "0"), chita("14000"), glass("6", "0")),
                true);
        assertEquals(new BigDecimal("4.8000"), result.areaTotal());
        assertEquals(new BigDecimal("32.0000"), result.packageMeters());
        assertEquals(new BigDecimal("448000.00"), result.assemblyAmount());
        assertEquals(2, result.glassLayers());
        assertEquals(new BigDecimal("33.6000"), result.chitaMeters());
        assertEquals(new BigDecimal("3.2000"), result.sealantKg());
        assertEquals(new BigDecimal("0.9600"), result.desiccantKg());
    }

    @Test
    void vipClientUsesLowerTariff() {
        SteklopaketMath.Result result = SteklopaketMath.price(
                new BigDecimal("120"), new BigDecimal("40"), new BigDecimal("10"),
                List.of(glass("4", "0"), chita("12000"), glass("6", "0")),
                true);
        assertEquals(new BigDecimal("384000.00"), result.assemblyAmount());
    }

    @Test
    void thinChitaAndThreeChambersAddTariffs() {
        SteklopaketMath.Result thin = SteklopaketMath.price(
                new BigDecimal("120"), new BigDecimal("40"), new BigDecimal("10"),
                List.of(glass("4", "0"), chita("10000"), glass("4", "0")),
                true);
        assertEquals(new BigDecimal("320000.00"), thin.assemblyAmount());

        SteklopaketMath.Result triple = SteklopaketMath.price(
                new BigDecimal("100"), new BigDecimal("100"), BigDecimal.ONE,
                List.of(glass("4", "0"), chita("14000"), glass("4", "0"), chita("14000"), glass("4", "0")),
                true);
        assertEquals(new BigDecimal("4.0000"), triple.packageMeters());
        assertEquals(new BigDecimal("28000.0000"), triple.meterPrice());
        assertEquals(new BigDecimal("112000.00"), triple.assemblyAmount());
        assertEquals(3, triple.glassLayers());
    }

    @Test
    void glassIsChargedPerSquareMeterWhenEnabled() {
        SteklopaketMath.Result result = SteklopaketMath.price(
                new BigDecimal("120"), new BigDecimal("40"), new BigDecimal("10"),
                List.of(glass("4", "20000"), chita("14000"), glass("6", "30000")),
                true);
        assertEquals(new BigDecimal("240000.00"), result.glassAmount());
        assertEquals(new BigDecimal("688000.00"), result.total());
    }

    @Test
    void eachGlassLayerKeepsItsOwnPrice() {
        List<BigDecimal> prices = List.of(new BigDecimal("73000"), new BigDecimal("77000"));
        assertEquals(new BigDecimal("2507760.00"), SteklopaketMath.glassAmount(new BigDecimal("16.7184"), prices));
        assertEquals("73000,77000", SteklopaketMath.joinPrices(prices));
        assertEquals(prices, SteklopaketMath.parsePrices("73000,77000"));
        assertEquals(null, SteklopaketMath.parsePrices(null));
    }
}
