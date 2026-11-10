package uz.script.wincrm.steklopaket;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SteklopaketFormulaRepository extends JpaRepository<SteklopaketFormula, Long> {

    @Query("SELECT DISTINCT f FROM SteklopaketFormula f LEFT JOIN FETCH f.layers l LEFT JOIN FETCH l.product ORDER BY f.id ASC")
    List<SteklopaketFormula> findAllWithLayers();
}
