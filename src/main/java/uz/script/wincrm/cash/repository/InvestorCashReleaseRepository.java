package uz.script.wincrm.cash.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import uz.script.wincrm.cash.CashSource;
import uz.script.wincrm.cash.InvestorCashRelease;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
public interface InvestorCashReleaseRepository extends JpaRepository<InvestorCashRelease, Long> {

    List<InvestorCashRelease> findByReleaseDateBetweenOrderByReleaseDateDescIdDesc(LocalDate startDate, LocalDate endDate);

    @Query("""
            SELECT COALESCE(SUM(r.amount), 0) FROM InvestorCashRelease r
            WHERE r.investorIncome.id = :incomeId
            """)
    BigDecimal sumByInvestorIncomeId(@Param("incomeId") Long incomeId);

    /** Investor kassasidan chiqim: paymentTypeId, currency, SUM(amount); [fromDate, toDate). */
    @Query("""
            SELECT r.paymentType.id, r.currency, COALESCE(SUM(r.amount), 0) FROM InvestorCashRelease r
            WHERE r.releaseDate >= :fromDate AND r.releaseDate < :toDate
            GROUP BY r.paymentType.id, r.currency
            """)
    List<Object[]> sumFromInvestorByType(@Param("fromDate") LocalDate fromDate,
                                         @Param("toDate") LocalDate toDate);

    /** Maqsad kassaga kirim: paymentTypeId, currency, SUM(amount); [fromDate, toDate). */
    @Query("""
            SELECT r.paymentType.id, r.currency, COALESCE(SUM(r.amount), 0) FROM InvestorCashRelease r
            WHERE r.targetCashSource = :targetCashSource
            AND r.releaseDate >= :fromDate AND r.releaseDate < :toDate
            GROUP BY r.paymentType.id, r.currency
            """)
    List<Object[]> sumToByType(@Param("fromDate") LocalDate fromDate,
                               @Param("toDate") LocalDate toDate,
                               @Param("targetCashSource") CashSource targetCashSource);
}
