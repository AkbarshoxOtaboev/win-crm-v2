package uz.script.wincrm.cash.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import uz.script.wincrm.cash.CashConversion;
import uz.script.wincrm.cash.CashSource;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface CashConversionRepository extends JpaRepository<CashConversion, Long> {

    List<CashConversion> findByConversionDateBetweenOrderByConversionDateDescIdDesc(LocalDate startDate, LocalDate endDate);

    /** Chiqim tomoni: fromPaymentTypeId, fromCurrency, SUM(fromAmount); [fromDate, toDate). */
    @Query("""
            SELECT c.fromPaymentType.id, c.fromCurrency, COALESCE(SUM(c.fromAmount), 0) FROM CashConversion c
            WHERE COALESCE(c.cashSource, uz.script.wincrm.cash.CashSource.OPERATIONAL) = :cashSource
            AND c.conversionDate >= :fromDate AND c.conversionDate < :toDate
            GROUP BY c.fromPaymentType.id, c.fromCurrency
            """)
    List<Object[]> sumFromByType(@Param("fromDate") LocalDate fromDate,
                                 @Param("toDate") LocalDate toDate,
                                 @Param("cashSource") CashSource cashSource);

    /** Kirim tomoni: toPaymentTypeId, toCurrency, SUM(toAmount); [fromDate, toDate). */
    @Query("""
            SELECT c.toPaymentType.id, c.toCurrency, COALESCE(SUM(c.toAmount), 0) FROM CashConversion c
            WHERE COALESCE(c.cashSource, uz.script.wincrm.cash.CashSource.OPERATIONAL) = :cashSource
            AND c.conversionDate >= :fromDate AND c.conversionDate < :toDate
            GROUP BY c.toPaymentType.id, c.toCurrency
            """)
    List<Object[]> sumToByType(@Param("fromDate") LocalDate fromDate,
                               @Param("toDate") LocalDate toDate,
                               @Param("cashSource") CashSource cashSource);
}
