package com.yubi.bond.cashflow;

import com.yubi.bond.bond.BondSpecification;
import com.yubi.bond.bond.BondValidator;
import com.yubi.bond.common.MathConstants;
import com.yubi.bond.daycount.DayCountService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

@Service
public class CashFlowServiceImpl implements CashFlowService {

    private final DayCountService dayCountService;

    public CashFlowServiceImpl(DayCountService dayCountService) {
        this.dayCountService = dayCountService;
    }

    @Override
    public List<CashFlowItem> generateInternalSchedule(BondSpecification bond) {
        BondValidator.validateForDefinition(bond);

        if (bond.isZeroCoupon()) {
            return List.of(new CashFlowItem(
                    1,
                    bond.issueDate(),
                    bond.maturityDate(),
                    bond.maturityDate(),
                    BigDecimal.ZERO,
                    bond.redemptionValue(),
                    bond.redemptionValue(),
                    false
            ));
        }

        List<LocalDate> boundaries = buildScheduleBoundaries(bond);
        int periodMonths = bond.couponFrequency().getMonthsBetweenCoupons();
        int periodsPerYear = bond.couponFrequency().getPeriodsPerYear();

        LocalDate eomAnchor = bond.penultimateCouponDate() != null
                ? bond.penultimateCouponDate()
                : bond.maturityDate();
        boolean preserveEom = eomAnchor.getDayOfMonth() == eomAnchor.lengthOfMonth();

        BigDecimal regularCoupon = bond.faceValue()
                .multiply(bond.couponRate(), MathConstants.CALC_MC)
                .divide(BigDecimal.valueOf(periodsPerYear), MathConstants.CALC_MC);

        List<CashFlowItem> items = new ArrayList<>(boundaries.size() - 1);
        int totalPeriods = boundaries.size() - 1;

        for (int i = 1; i < boundaries.size(); i++) {
            LocalDate start = boundaries.get(i - 1);
            LocalDate end = boundaries.get(i);
            boolean isLast = (i == totalPeriods);

            boolean regular = isRegularPeriod(start, end, periodMonths, preserveEom);
            BigDecimal coupon;
            if (regular) {
                coupon = regularCoupon;
            } else {
                BigDecimal yearFraction = dayCountService.yearFraction(start, end, bond.dayCountConvention());
                coupon = bond.faceValue()
                        .multiply(bond.couponRate(), MathConstants.CALC_MC)
                        .multiply(yearFraction, MathConstants.CALC_MC);
            }

            BigDecimal principal = isLast ? bond.redemptionValue() : BigDecimal.ZERO;
            BigDecimal total = coupon.add(principal, MathConstants.CALC_MC);

            items.add(new CashFlowItem(
                    i,
                    start,
                    end,
                    end,
                    coupon,
                    principal,
                    total,
                    !regular
            ));
        }

        return Collections.unmodifiableList(items);
    }

    @Override
    public CashFlowScheduleResponse generateSchedule(BondSpecification bond) {
        List<CashFlowItem> internalItems = generateInternalSchedule(bond);

        BigDecimal totalCoupons = BigDecimal.ZERO;
        BigDecimal totalPrincipal = BigDecimal.ZERO;
        List<CashFlowItem> roundedItems = new ArrayList<>(internalItems.size());

        for (CashFlowItem item : internalItems) {
            totalCoupons = totalCoupons.add(item.couponAmount(), MathConstants.CALC_MC);
            totalPrincipal = totalPrincipal.add(item.principalAmount(), MathConstants.CALC_MC);

            roundedItems.add(new CashFlowItem(
                    item.periodNumber(),
                    item.accrualStartDate(),
                    item.accrualEndDate(),
                    item.paymentDate(),
                    MathConstants.roundPrice(item.couponAmount()),
                    MathConstants.roundPrice(item.principalAmount()),
                    MathConstants.roundPrice(item.totalAmount()),
                    item.irregularPeriod()
            ));
        }

        BigDecimal totalCashFlows = totalCoupons.add(totalPrincipal, MathConstants.CALC_MC);

        return new CashFlowScheduleResponse(
                bond.bondId(),
                bond.bondCode(),
                bond.currency(),
                bond.couponFrequency(),
                bond.dayCountConvention(),
                bond.issueDate(),
                bond.maturityDate(),
                roundedItems.size(),
                MathConstants.roundPrice(totalCoupons),
                MathConstants.roundPrice(totalPrincipal),
                MathConstants.roundPrice(totalCashFlows),
                Collections.unmodifiableList(roundedItems)
        );
    }

    private List<LocalDate> buildScheduleBoundaries(BondSpecification bond) {
        int periodMonths = bond.couponFrequency().getMonthsBetweenCoupons();
        LocalDate issueDate = bond.issueDate();
        LocalDate maturityDate = bond.maturityDate();
        LocalDate firstCouponDate = bond.firstCouponDate();
        LocalDate penultimateCouponDate = bond.penultimateCouponDate();

        LocalDate anchorEnd = penultimateCouponDate != null ? penultimateCouponDate : maturityDate;
        LocalDate lowerStop = firstCouponDate != null ? firstCouponDate : issueDate;
        boolean preserveEom = anchorEnd.getDayOfMonth() == anchorEnd.lengthOfMonth();

        // TreeSet guarantees strictly ascending, deduplicated dates within [issueDate, maturityDate].
        TreeSet<LocalDate> dates = new TreeSet<>();
        dates.add(issueDate);
        dates.add(maturityDate);
        if (firstCouponDate != null) {
            dates.add(firstCouponDate);
        }
        if (penultimateCouponDate != null) {
            dates.add(penultimateCouponDate);
        }

        int step = 0;
        while (true) {
            LocalDate candidate = stepBackward(anchorEnd, (long) step * periodMonths, preserveEom);
            if (!candidate.isAfter(lowerStop)) {
                break;
            }
            if (candidate.isAfter(issueDate) && !candidate.isAfter(maturityDate)) {
                dates.add(candidate);
            }
            step++;
        }

        return new ArrayList<>(dates);
    }

    private LocalDate stepBackward(LocalDate anchor, long totalMonthsBack, boolean preserveEom) {
        LocalDate shifted = anchor.minusMonths(totalMonthsBack);
        if (preserveEom) {
            return shifted.withDayOfMonth(shifted.lengthOfMonth());
        }
        return shifted;
    }

    private boolean isRegularPeriod(LocalDate start, LocalDate end, int periodMonths, boolean preserveEom) {
        LocalDate expectedEnd = start.plusMonths(periodMonths);
        if (preserveEom && start.getDayOfMonth() == start.lengthOfMonth()) {
            expectedEnd = expectedEnd.withDayOfMonth(expectedEnd.lengthOfMonth());
        }
        return expectedEnd.equals(end);
    }
}
