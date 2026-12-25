package io.github.saniya513.fraudalert.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DecisionTest {

    @Test
    void reject_beats_hold_beats_allow() {
        assertThat(Decision.ALLOW.strictest(Decision.HOLD)).isEqualTo(Decision.HOLD);
        assertThat(Decision.HOLD.strictest(Decision.ALLOW)).isEqualTo(Decision.HOLD);
        assertThat(Decision.HOLD.strictest(Decision.REJECT)).isEqualTo(Decision.REJECT);
        assertThat(Decision.REJECT.strictest(Decision.ALLOW)).isEqualTo(Decision.REJECT);
    }

    @Test
    void labels_match_the_contract_words() {
        assertThat(Decision.fromLabel("Hold")).isEqualTo(Decision.HOLD);
        assertThat(Decision.REJECT.label()).isEqualTo("Reject");
        assertThatThrownBy(() -> Decision.fromLabel("HOLD")).isInstanceOf(IllegalArgumentException.class);
    }
}
