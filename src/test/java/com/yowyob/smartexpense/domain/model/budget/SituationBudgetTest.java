package com.yowyob.smartexpense.domain.model.budget;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class SituationBudgetTest {

  private static SituationBudget situation(String prevu) {
    return new SituationBudget(
        new BudgetEnCours("IT", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
            new BigDecimal("10000"), new BigDecimal("3000"), new BigDecimal("2000")),
        new BigDecimal(prevu));
  }

  @Test
  void separeLeResteDisponibleDuResteAEngager() {
    assertThat(situation("1500").resteDisponible()).isEqualByComparingTo("7000");
    assertThat(situation("1500").resteAEngager()).isEqualByComparingTo("3500");
  }

  @Test
  void unMontantEgalAuResteNeDepassePas() {
    assertThat(situation("1500").seraitDepassePar(new BigDecimal("3500.00"))).isFalse();
    assertThat(situation("1500").seraitDepassePar(new BigDecimal("3500.01"))).isTrue();
  }

  @Test
  void unDepassementDonneUnResteNegatif() {
    assertThat(situation("6000").resteAEngager()).isEqualByComparingTo("-1000");
  }
}
