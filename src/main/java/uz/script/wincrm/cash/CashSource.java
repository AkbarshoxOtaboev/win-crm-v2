package uz.script.wincrm.cash;

/**
 * Pul qaysi kassadan chiqadi / qaysi qoldiqqa tegishli.
 * OPERATIONAL — kassir (mijoz to'lovlari) kassasi;
 * VAULT — rahbarga qabul qilingan (topshirilgan) pullar;
 * INVESTOR — investordan kirimlar kassasi.
 */
public enum CashSource {
    OPERATIONAL,
    VAULT,
    INVESTOR
}
