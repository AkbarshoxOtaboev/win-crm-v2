package uz.script.wincrm.cash.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import uz.script.wincrm.cash.InvestorIncome;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface InvestorIncomeRepository extends JpaRepository<InvestorIncome, Long> {

    List<InvestorIncome> findByIncomeDateBetweenOrderByIncomeDateDescIdDesc(LocalDate startDate, LocalDate endDate);

    /** paymentTypeId, currency, SUM(amount); [fromDate, toDate). */
    @Query("""
            SELECT i.paymentType.id, i.currency, COALESCE(SUM(i.amount), 0) FROM InvestorIncome i
            WHERE i.paymentType IS NOT NULL
            AND i.incomeDate >= :fromDate AND i.incomeDate < :toDate
            GROUP BY i.paymentType.id, i.currency
            """)
    List<Object[]> sumCashByType(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);
}
