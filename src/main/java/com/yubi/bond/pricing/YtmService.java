package com.yubi.bond.pricing;

public interface YtmService {

    YieldToMaturityResponse solveYieldToMaturity(YieldToMaturityRequest request);
}
