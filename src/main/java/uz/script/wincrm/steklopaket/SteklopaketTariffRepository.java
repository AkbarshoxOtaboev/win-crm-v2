package uz.script.wincrm.steklopaket;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SteklopaketTariffRepository extends JpaRepository<SteklopaketTariff, Long> {

    @Query("SELECT t FROM SteklopaketTariff t JOIN FETCH t.chita LEFT JOIN FETCH t.clientGroup")
    List<SteklopaketTariff> findAllFetched();

    Optional<SteklopaketTariff> findByChita_IdAndClientGroupIsNull(Long chitaId);

    Optional<SteklopaketTariff> findByChita_IdAndClientGroup_Id(Long chitaId, Long groupId);
}
