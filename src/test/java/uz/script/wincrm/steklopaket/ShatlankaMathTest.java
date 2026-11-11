package uz.script.wincrm.steklopaket;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShatlankaMathTest {

    private static ShatlankaMath.Line v(double at) {
        return new ShatlankaMath.Line(true, at, 0, 1);
    }

    private static ShatlankaMath.Line h(double at) {
        return new ShatlankaMath.Line(false, at, 0, 1);
    }

    @Test
    void crossGivesOneCrossAndFourFrameEnds() {
        ShatlankaMath.Drawing drawing = new ShatlankaMath.Drawing(1L, List.of(
                new ShatlankaMath.Variant(10, ShatlankaMath.Ends.CONNECTOR, List.of(v(0.5), h(0.5)))), Map.of());
        ShatlankaMath.Result result = ShatlankaMath.calculate(drawing, 1000, 500, 0);
        assertEquals(new BigDecimal("15.0000"), result.meters());
        assertEquals(10, result.cross());
        assertEquals(0, result.tee());
        assertEquals(40, result.connectorEnds());
        assertEquals(40, result.piecesMm().size());
        assertEquals(List.of(250, 250, 500, 500), result.piecesMm().subList(0, 4));
    }

    @Test
    void lineStoppingOnAnotherIsTeeAndScrewEndsAreSeparate() {
        ShatlankaMath.Drawing drawing = new ShatlankaMath.Drawing(1L, List.of(
                new ShatlankaMath.Variant(2, ShatlankaMath.Ends.SCREW, List.of(
                        h(0.5),
                        new ShatlankaMath.Line(true, 0.5, 0, 0.5)))), Map.of());
        ShatlankaMath.Result result = ShatlankaMath.calculate(drawing, 1000, 1000, 5);
        assertEquals(0, result.cross());
        assertEquals(2, result.tee());
        assertEquals(6, result.screwEnds());
        assertEquals(0, result.connectorEnds());
        assertEquals(List.of(490, 490, 490), result.piecesMm().subList(0, 3));
    }

    @Test
    void normalizeDropsLinesOnTheFrame() {
        ShatlankaMath.Drawing drawing = ShatlankaMath.normalize(new ShatlankaMath.Drawing(1L, List.of(
                new ShatlankaMath.Variant(1, null, List.of(v(0), v(0.3), new ShatlankaMath.Line(false, 0.4, 1.2, -0.1)))), null));
        ShatlankaMath.Variant variant = drawing.variants().get(0);
        assertEquals(2, variant.lines().size());
        assertEquals(ShatlankaMath.Ends.CONNECTOR, variant.ends());
        assertEquals(0.0, variant.lines().get(1).from());
        assertEquals(1.0, variant.lines().get(1).to());
    }
}
