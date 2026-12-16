package uz.script.wincrm.cash;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.SQLRestriction;
import uz.script.wincrm.currency.Currency;
import uz.script.wincrm.filial.FilialScopedEntity;
import uz.script.wincrm.payment.PaymentType;
import uz.script.wincrm.users.User;
import uz.script.wincrm.utils.TableName;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Kassalar orasida konvertatsiya: bir kassadan chiqib, boshqa kassaga (kerak bo'lsa boshqa valyutada) kiradi. */
@Entity
@Table(name = TableName.CASH_CONVERSIONS)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@SQLRestriction("status <> 'DELETED'")
public class CashConversion extends FilialScopedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_payment_type_id", nullable = false)
    private PaymentType fromPaymentType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_payment_type_id", nullable = false)
    private PaymentType toPaymentType;

    @Column(name = "from_amount", nullable = false, precision = 38, scale = 2)
    private BigDecimal fromAmount;

    @Column(name = "to_amount", nullable = false, precision = 38, scale = 2)
    private BigDecimal toAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_currency", nullable = false, length = 3)
    @ColumnDefault("'UZS'")
    @Builder.Default
    private Currency fromCurrency = Currency.UZS;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_currency", nullable = false, length = 3)
    @ColumnDefault("'UZS'")
    @Builder.Default
    private Currency toCurrency = Currency.UZS;

    /** Valyutalar farq qilganda majburiy (1 USD = rate UZS). */
    @Column(name = "exchange_rate", precision = 19, scale = 4)
    private BigDecimal exchangeRate;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "conversion_date", nullable = false)
    private LocalDate conversionDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id")
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "cash_source", nullable = false, length = 20)
    @ColumnDefault("'OPERATIONAL'")
    @Builder.Default
    private CashSource cashSource = CashSource.OPERATIONAL;
}
