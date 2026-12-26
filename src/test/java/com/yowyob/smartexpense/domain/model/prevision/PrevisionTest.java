package com.yowyob.smartexpense.domain.model.prevision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yowyob.smartexpense.domain.model.ConflitException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PrevisionTest {

  private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 23);

  private static Prevision creer(String montant, LocalDate date) {
    return Prevision.creer(UUID.randomUUID(), UUID.randomUUID(), "awa", " Marketing ", "Affiches",
        montant == null ? null : new BigDecimal(montant), date, AUJOURDHUI);
  }

  @Test
  void naitPrevueAvecDesTextesNettoyes() {
    Prevision prevision = creer("12500.5", AUJOURDHUI);

    assertThat(prevision.statut()).isEqualTo(StatutPrevision.PREVUE);
    assertThat(prevision.categorie()).isEqualTo("Marketing");
    assertThat(prevision.montant()).isEqualTo(new BigDecimal("12500.50"));
    assertThat(prevision.version()).isNull();
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "-1", "0.001", "10.999", "1000000000000"})
  void refuseUnMontantInvalide(String montant) {
    assertThatIllegalArgumentException().isThrownBy(() -> creer(montant, AUJOURDHUI));
  }

  @Test
  void accepteLesZerosInutilesEtLePlusGrandMontant() {
    assertThat(creer("10.5000", AUJOURDHUI).montant()).isEqualTo(new BigDecimal("10.50"));
    assertThat(creer("1E+3", AUJOURDHUI).montant()).isEqualTo(new BigDecimal("1000.00"));
    assertThat(creer("999999999999.99", AUJOURDHUI).montant()).isPositive();
  }

  @Test
  void refuseUneDatePasseeOuUnChampAbsent() {
    assertThatIllegalArgumentException().isThrownBy(() -> creer("10", AUJOURDHUI.minusDays(1)));
    assertThatIllegalArgumentException().isThrownBy(() -> creer("10", null));
    assertThatIllegalArgumentException().isThrownBy(() -> creer(null, AUJOURDHUI));
  }

  @Test
  void unePrevisionEnRetardResteCorrigeableSansChangerSaDate() {
    Prevision prevision = creer("10", AUJOURDHUI);
    LocalDate plusTard = AUJOURDHUI.plusDays(5);

    assertThat(prevision
        .modifier("IT", "Câbles", BigDecimal.TEN, AUJOURDHUI, plusTard).libelle())
        .isEqualTo("Câbles");
    assertThatIllegalArgumentException().isThrownBy(() -> prevision
        .modifier("IT", "Câbles", BigDecimal.TEN, AUJOURDHUI.plusDays(1), plusTard));
  }

  @Test
  void realiseeOuAnnuleeEllesNeChangentPlus() {
    UUID depense = UUID.randomUUID();
    Prevision realisee = creer("10", AUJOURDHUI).realiser(depense);
    Prevision annulee = creer("10", AUJOURDHUI).annuler();

    assertThat(realisee.depenseId()).isEqualTo(depense);
    assertThatThrownBy(realisee::annuler).isInstanceOf(ConflitException.class)
        .hasMessageContaining("déjà réalisée");
    assertThatThrownBy(() -> annulee.realiser(depense)).isInstanceOf(ConflitException.class);
    assertThatThrownBy(() -> annulee.modifier("IT", "x", BigDecimal.ONE, AUJOURDHUI, AUJOURDHUI))
        .isInstanceOf(ConflitException.class);
  }
}
