package uz.script.wincrm.cutting;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinearCutSolverTest {

    private static final List<LinearCutSolver.Stock> STOCKS = List.of(
            new LinearCutSolver.Stock(1L, "3 m", 3000),
            new LinearCutSolver.Stock(2L, "6 m", 6000),
            new LinearCutSolver.Stock(3L, "7 m", 7000));

    private static List<LinearCutSolver.Piece> frames(int widthMm, int heightMm, int count) {
        List<LinearCutSolver.Piece> pieces = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            pieces.add(new LinearCutSolver.Piece(widthMm, 1));
            pieces.add(new LinearCutSolver.Piece(widthMm, 1));
            pieces.add(new LinearCutSolver.Piece(heightMm, 1));
            pieces.add(new LinearCutSolver.Piece(heightMm, 1));
        }
        return pieces;
    }

    @Test
    void mixesLengthsToKeepWasteLow() {
        LinearCutSolver.Plan plan = LinearCutSolver.solve(frames(1720, 540, 2), STOCKS, 0);
        assertTrue(plan.unplaced().isEmpty());
        assertEquals(8, plan.bars().stream().mapToInt(bar -> bar.cuts().size()).sum());
        assertEquals(10000, plan.stockMm());
        plan.bars().forEach(bar -> assertTrue(bar.restMm() >= 0));
    }

    @Test
    void kerfIsCountedBetweenCuts() {
        LinearCutSolver.Plan plan = LinearCutSolver.solve(
                List.of(new LinearCutSolver.Piece(1500, 1), new LinearCutSolver.Piece(1500, 1)),
                List.of(new LinearCutSolver.Stock(1L, "3 m", 3000), new LinearCutSolver.Stock(2L, "6 m", 6000)), 3);
        assertEquals(1, plan.bars().size());
        assertEquals(6000, plan.stockMm());
        assertEquals(3003, plan.bars().get(0).usedMm());
    }

    @Test
    void tooLongPieceIsReported() {
        LinearCutSolver.Plan plan = LinearCutSolver.solve(
                List.of(new LinearCutSolver.Piece(8000, 1)), STOCKS, 0);
        assertEquals(1, plan.unplaced().size());
        assertTrue(plan.bars().isEmpty());
    }
}
