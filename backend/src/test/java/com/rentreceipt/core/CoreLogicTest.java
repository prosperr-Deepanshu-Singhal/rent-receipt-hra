package com.rentreceipt.core;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Covers the brief's demo checks for the pure business rules. */
class CoreLogicTest {

    private final RuleSet rules = RuleSet.defaults();

    private RentInput rent(String pan, PaymentMode mode, ReceiptFrequency f, List<RentInput.PeriodPayment> pays) {
        return new RentInput("Rahul Sharma", "Suresh Kumar", "12 MG Road, Bengaluru", new BigDecimal("25000"),
                YearMonth.of(2026, 4), YearMonth.of(2027, 3), "Bengaluru", pan, false, "NONE", mode, f,
                false, null, pays);
    }

    @Test
    void bangaloreTenantWithoutPanIsAskedForPan() {
        var result = RentValidator.validate(rent(null, PaymentMode.UPI, ReceiptFrequency.MONTHLY, List.of()), rules);
        assertTrue(result.panRequired());
        assertTrue(result.panReason().contains("Rs. 3,00,000"));
        assertTrue(result.errors().stream().anyMatch(e -> e.field().equals("landlordPan")));
    }

    @Test
    void withPanTwelveMonthlyReceiptsAreGenerated() {
        var in = rent("ABCPK1234F", PaymentMode.UPI, ReceiptFrequency.MONTHLY, List.of());
        assertTrue(RentValidator.validate(in, rules).ok());
        assertEquals(12, ReceiptPlanner.plan(in, rules).size());
    }

    @Test
    void quarterlyReceiptsCoverThreeMonthsEach() {
        var planned = ReceiptPlanner.plan(rent("ABCPK1234F", PaymentMode.UPI, ReceiptFrequency.QUARTERLY, List.of()), rules);
        assertEquals(4, planned.size());
        assertEquals(new BigDecimal("75000"), planned.get(0).amount());
    }

    @Test
    void invalidInputsAreRejected() {
        var bad = new RentInput("T", "L", "A", new BigDecimal("-5"), YearMonth.of(2026, 6), YearMonth.of(2026, 4),
                "Pune", "ABC123", false, "NONE", PaymentMode.UPI, ReceiptFrequency.MONTHLY, false, null, List.of());
        var errors = RentValidator.validate(bad, rules).errors();
        assertTrue(errors.stream().anyMatch(e -> e.field().equals("monthlyRent")));
        assertTrue(errors.stream().anyMatch(e -> e.field().equals("endMonth")));
        assertTrue(errors.stream().anyMatch(e -> e.field().equals("landlordPan")));
    }

    @Test
    void utrIsOptionalButValidatedWhenGiven() {
        var pays = List.of(
                new RentInput.PeriodPayment(YearMonth.of(2026, 4), LocalDate.of(2026, 4, 5), "409812341234"),
                new RentInput.PeriodPayment(YearMonth.of(2026, 5), null, "409812341234"),
                new RentInput.PeriodPayment(YearMonth.of(2026, 6), null, "12AB"));
        var errors = RentValidator.validate(rent("ABCPK1234F", PaymentMode.UPI, ReceiptFrequency.MONTHLY, pays), rules).errors();
        assertTrue(errors.stream().anyMatch(e -> e.message().contains("more than one month")));
        assertTrue(errors.stream().anyMatch(e -> e.message().contains("12 digits")));

        var planned = ReceiptPlanner.plan(rent("ABCPK1234F", PaymentMode.UPI, ReceiptFrequency.MONTHLY, pays.subList(0, 1)), rules);
        assertEquals("409812341234", planned.get(0).reference());
        assertNull(planned.get(1).reference(), "blank UTR prints a pen line");
    }

    @Test
    void revenueStampOnlyForCashAboveThreshold() {
        assertTrue(ReceiptPlanner.plan(rent("ABCPK1234F", PaymentMode.CASH, ReceiptFrequency.MONTHLY, List.of()), rules)
                .get(0).stampRequired());
        assertFalse(ReceiptPlanner.plan(rent("ABCPK1234F", PaymentMode.UPI, ReceiptFrequency.MONTHLY, List.of()), rules)
                .get(0).stampRequired());
    }

    @Test
    void hraDemoCase() {
        var h = HraCalculator.calculate(new BigDecimal("60000"), new BigDecimal("24000"), new BigDecimal("25000"), false, rules);
        assertEquals(new BigDecimal("288000"), h.hraReceived());
        assertEquals(new BigDecimal("228000"), h.rentMinus10PctBasic());
        assertEquals(new BigDecimal("288000"), h.pctOfBasic());
        assertEquals(new BigDecimal("228000"), h.exemption());
        assertEquals(HraCalculator.Limit.RENT_MINUS_10_PCT_BASIC, h.limitingFactor());
    }

    @Test
    void demoLeadScoreAndReasons() {
        var s = LeadScorer.score(new LeadScorer.Facts(false, new BigDecimal("25000"), PaymentMode.UPI,
                new BigDecimal("228000"), true, false), rules);
        assertEquals(55, s.score());
        assertEquals("No rental agreement", s.reasons().get(0).text());
        assertEquals("HRA exemption ₹2.28L/yr", s.reasons().get(1).text());
    }

    @Test
    void masking() {
        assertEquals("ABCPK****F", Masking.pan("ABCPK1234F"));
        assertEquals("98******10", Masking.phone("9876543210"));
        assertEquals("4098****1234", Masking.reference("409812341234"));
        assertEquals("pan=ABCPK****F phone=98******10", Masking.scrub("pan=ABCPK1234F phone=9876543210"));
    }

    @Test
    void money() {
        assertEquals("Rs. 3,00,000", Money.rupees(new BigDecimal("300000")));
        assertEquals("Twenty Five Thousand Rupees Only", Money.inWords(new BigDecimal("25000")));
    }
}
