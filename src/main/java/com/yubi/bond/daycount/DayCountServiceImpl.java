package com.yubi.bond.daycount;

import com.yubi.bond.common.InvalidFinancialInputException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class DayCountServiceImpl implements DayCountService {

    private final Map<DayCountConvention, DayCountCalculator> calculators;

    public DayCountServiceImpl(List<DayCountCalculator> calculatorList) {
        Map<DayCountConvention, DayCountCalculator> map = new EnumMap<>(DayCountConvention.class);
        for (DayCountCalculator calculator : calculatorList) {
            map.put(calculator.convention(), calculator);
        }
        this.calculators = Map.copyOf(map);
    }

    /**
     * Convenience factory for pure unit tests without a Spring container.
     */
    public static DayCountServiceImpl defaultInstance() {
        return new DayCountServiceImpl(List.of(
                new ActActIsdaDayCountCalculator(),
                new Act360DayCountCalculator(),
                new Act365FixedDayCountCalculator(),
                new Thirty360UsDayCountCalculator(),
                new ThirtyE360DayCountCalculator()
        ));
    }

    @Override
    public BigDecimal yearFraction(LocalDate startDate, LocalDate endDate, DayCountConvention convention) {
        return getCalculator(convention).yearFraction(startDate, endDate);
    }

    @Override
    public long dayCount(LocalDate startDate, LocalDate endDate, DayCountConvention convention) {
        return getCalculator(convention).dayCount(startDate, endDate);
    }

    @Override
    public DayCountCalculator getCalculator(DayCountConvention convention) {
        if (convention == null) {
            throw new InvalidFinancialInputException("Day-count convention must not be null");
        }
        DayCountCalculator calculator = calculators.get(convention);
        if (calculator == null) {
            throw new InvalidFinancialInputException("Unsupported day-count convention: " + convention);
        }
        return calculator;
    }
}
