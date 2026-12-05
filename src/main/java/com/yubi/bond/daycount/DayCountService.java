package com.yubi.bond.daycount;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface DayCountService {

    BigDecimal yearFraction(LocalDate startDate, LocalDate endDate, DayCountConvention convention);

    long dayCount(LocalDate startDate, LocalDate endDate, DayCountConvention convention);

    DayCountCalculator getCalculator(DayCountConvention convention);
}
