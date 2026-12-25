package com.yowyob.smartexpense.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SampleItemTest {
    @Test
    void createShouldTrimName() {
        SampleItem item = SampleItem.create(UUID.randomUUID(), " Demo ");
        assertThat(item.name()).isEqualTo("Demo");
    }

    /** La base garde la microseconde : une heure plus fine changerait à la relecture. */
    @Test
    void createShouldKeepMicrosecondsAtMost() {
        SampleItem item = SampleItem.create(UUID.randomUUID(), "Demo");
        assertThat(item.createdAt().getNano() % 1_000).isZero();
    }
}

