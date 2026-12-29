package com.fruitmachine.service;

import com.fruitmachine.domain.SecureRandomSlotSpinner;
import com.fruitmachine.domain.SlotSpinner;
import com.fruitmachine.domain.rule.PrizeEvaluator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DomainConfiguration {

    @Bean
    SlotSpinner slotSpinner() {
        return new SecureRandomSlotSpinner();
    }

    @Bean
    PrizeEvaluator prizeEvaluator() {
        return PrizeEvaluator.defaultEvaluator();
    }
}
